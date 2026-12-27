package es.geex.contactos.adapter.in.web;

import es.geex.configuracion.application.port.in.CamposPersonalizadosUseCase;
import es.geex.configuracion.application.port.in.CamposPersonalizadosUseCase.CampoVista;
import es.geex.configuracion.application.port.in.CatalogosUseCase;
import es.geex.configuracion.application.port.in.CatalogosUseCase.ValorVista;
import es.geex.configuracion.domain.EntidadPersonalizable;
import es.geex.configuracion.domain.TipoCatalogo;
import es.geex.contactos.application.port.in.ContactosUseCase;
import es.geex.contactos.application.port.in.ContactosUseCase.Colaborador;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.FilaContacto;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.FormatoExportacion;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

/**
 * Genera el Excel o el PDF del listado de contactos ("se deben poder exportar a Excel o PDF", pág. 11),
 * con las columnas que el usuario ve en pantalla y los nombres de las listas del despacho (no sus códigos).
 */
@Component
class ExportadorContactos {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> COLUMNAS_POR_DEFECTO = List.of("codigo", "fechaAlta", "nombre", "apellido1",
            "apellido2", "telefono1", "telefono2", "email", "nacionalidad", "regimen", "residente");
    private static final String PREFIJO_CAMPO = "campo:";

    private final CatalogosUseCase catalogos;
    private final CamposPersonalizadosUseCase campos;
    private final ContactosUseCase contactos;
    private final Clock reloj;

    ExportadorContactos(CatalogosUseCase catalogos, CamposPersonalizadosUseCase campos, ContactosUseCase contactos,
                        Clock reloj) {
        this.catalogos = catalogos;
        this.campos = campos;
        this.contactos = contactos;
        this.reloj = reloj;
    }

    record Archivo(String nombre, String tipo, byte[] contenido) {
    }

    private record Columna(String titulo, Function<FilaContacto, Object> valor, int ancho) {
    }

    Archivo generar(List<FilaContacto> filas, List<String> pedidas, FormatoExportacion formato) {
        List<Columna> columnas = columnas(pedidas == null || pedidas.isEmpty() ? COLUMNAS_POR_DEFECTO : pedidas);
        LocalDate hoy = LocalDate.now(reloj.withZone(ZONA));
        String base = "contactos-" + hoy;
        return formato == FormatoExportacion.PDF
                ? new Archivo(base + ".pdf", "application/pdf", pdf(filas, columnas, hoy))
                : new Archivo(base + ".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excel(filas, columnas));
    }

    /** Solo columnas conocidas: lo que no se reconoce se ignora. */
    private List<Columna> columnas(List<String> claves) {
        Map<String, String> tiposCliente = etiquetas(TipoCatalogo.TIPO_CLIENTE);
        Map<String, String> tiposPersona = etiquetas(TipoCatalogo.TIPO_PERSONA);
        Map<String, String> nacionalidades = etiquetas(TipoCatalogo.NACIONALIDAD);
        Map<String, String> regimenes = etiquetas(TipoCatalogo.REGIMEN);
        Map<String, String> documentos = etiquetas(TipoCatalogo.TIPO_DOCUMENTO_IDENTIDAD);
        Map<String, String> residencias = etiquetas(TipoCatalogo.TIPO_RESIDENCIA);
        Map<UUID, String> colaboradores = contactos.listarColaboradores().stream()
                .collect(Collectors.toMap(Colaborador::id, Colaborador::nombre));
        Map<String, CampoVista> personalizados = campos.listarCampos(EntidadPersonalizable.CONTACTO, true).stream()
                .collect(Collectors.toMap(CampoVista::clave, Function.identity()));

        List<Columna> columnas = new ArrayList<>();
        for (String clave : claves) {
            Columna columna = switch (clave) {
                case "codigo" -> new Columna("Código", FilaContacto::codigo, 9);
                case "fechaAlta" -> new Columna("Fecha alta", FilaContacto::fechaAlta, 11);
                case "nombre" -> new Columna("Nombre", FilaContacto::nombre, 20);
                case "apellido1" -> new Columna("Apellido 1", FilaContacto::apellido1, 16);
                case "apellido2" -> new Columna("Apellido 2", FilaContacto::apellido2, 16);
                case "nombreCompleto" -> new Columna("Nombre completo", FilaContacto::nombreCompleto, 30);
                case "tipoCliente" -> new Columna("Tipo de cliente", f -> tiposCliente.get(f.tipoCliente()), 14);
                case "tipoPersona" -> new Columna("Tipo de persona", f -> tiposPersona.get(f.tipoPersona()), 12);
                case "documento" -> new Columna("Documento", f -> f.numeroDocumento() == null ? null
                        : documentos.getOrDefault(f.tipoDocumento(), f.tipoDocumento()) + " " + f.numeroDocumento(), 18);
                case "telefono1" -> new Columna("Teléfono 1", FilaContacto::telefono1, 15);
                case "telefono2" -> new Columna("Teléfono 2", FilaContacto::telefono2, 15);
                case "email" -> new Columna("Correo", FilaContacto::email, 28);
                case "nacionalidad" -> new Columna("Nacionalidad", f -> nacionalidades.get(f.nacionalidad()), 16);
                case "regimen" -> new Columna("Régimen", f -> regimenes.get(f.regimen()), 18);
                case "residente" -> new Columna("Residente", f -> f.residente() ? "Sí" : "No", 9);
                case "tipoResidencia" -> new Columna("Residencia actual", f -> residencias.get(f.tipoResidencia()), 24);
                case "caducidadTarjeta" -> new Columna("Caducidad tarjeta", FilaContacto::caducidadTarjeta, 12);
                case "siguienteTipoResidencia" -> new Columna("Siguiente residencia",
                        f -> residencias.get(f.siguienteTipoResidencia()), 24);
                case "estadoRenovacion" -> new Columna("Renovación", FilaContacto::estadoRenovacionEtiqueta, 18);
                case "nacionalidadDesde" -> new Columna("Nacionalidad desde", FilaContacto::nacionalidadDesde, 12);
                case "procedencia" -> new Columna("Procedencia", f -> f.colaboradorId() == null ? "Cliente directo"
                        : colaboradores.getOrDefault(f.colaboradorId(), ""), 20);
                default -> {
                    CampoVista campo = clave.startsWith(PREFIJO_CAMPO)
                            ? personalizados.get(clave.substring(PREFIJO_CAMPO.length())) : null;
                    yield campo == null ? null : new Columna(campo.etiqueta(), f -> valorCampo(f, campo), 18);
                }
            };
            if (columna != null) {
                columnas.add(columna);
            }
        }
        if (columnas.isEmpty()) {
            return columnas(COLUMNAS_POR_DEFECTO);
        }
        return columnas;
    }

    private static Object valorCampo(FilaContacto fila, CampoVista campo) {
        Object valor = fila.campos().get(campo.clave());
        if (valor == null) {
            return null;
        }
        return switch (campo.tipo()) {
            case SI_NO -> Boolean.TRUE.equals(valor) ? "Sí" : "No";
            case FECHA -> LocalDate.parse(valor.toString());
            default -> valor;
        };
    }

    private Map<String, String> etiquetas(TipoCatalogo tipo) {
        Map<String, String> mapa = new LinkedHashMap<>();
        for (ValorVista v : catalogos.listarValores(tipo, true)) {
            mapa.put(v.codigo(), v.etiqueta());
        }
        return mapa;
    }

    // ── Excel ────────────────────────────────────────────────────────────────

    private static byte[] excel(List<FilaContacto> filas, List<Columna> columnas) {
        // Escritura en streaming: solo 200 filas en memoria aunque se exporten decenas de miles
        try (SXSSFWorkbook libro = new SXSSFWorkbook(200); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            SXSSFSheet hoja = libro.createSheet("Contactos");
            CellStyle cabecera = libro.createCellStyle();
            var negrita = libro.createFont();
            negrita.setBold(true);
            cabecera.setFont(negrita);
            cabecera.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            cabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle fecha = libro.createCellStyle();
            fecha.setDataFormat(libro.getCreationHelper().createDataFormat().getFormat("dd/mm/yyyy"));

            Row titulos = hoja.createRow(0);
            for (int c = 0; c < columnas.size(); c++) {
                Cell celda = titulos.createCell(c);
                celda.setCellValue(columnas.get(c).titulo());
                celda.setCellStyle(cabecera);
                hoja.setColumnWidth(c, columnas.get(c).ancho() * 256);
            }
            for (int f = 0; f < filas.size(); f++) {
                Row fila = hoja.createRow(f + 1);
                for (int c = 0; c < columnas.size(); c++) {
                    Object valor = columnas.get(c).valor().apply(filas.get(f));
                    Cell celda = fila.createCell(c);
                    switch (valor) {
                        case null -> celda.setBlank();
                        case LocalDate d -> {
                            celda.setCellValue(d);
                            celda.setCellStyle(fecha);
                        }
                        case Number n -> celda.setCellValue(n.doubleValue());
                        default -> celda.setCellValue(valor.toString());
                    }
                }
            }
            hoja.createFreezePane(0, 1);
            hoja.setAutoFilter(new CellRangeAddress(0, Math.max(filas.size(), 1), 0, columnas.size() - 1));
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ── PDF ──────────────────────────────────────────────────────────────────

    private static byte[] pdf(List<FilaContacto> filas, List<Columna> columnas, LocalDate hoy) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4.rotate(), 24, 24, 28, 28);
        PdfWriter.getInstance(documento, salida);
        documento.open();
        // Fuente con caracteres latinos ampliados, griegos y cirílicos (ș, ł, ğ…): las de serie del PDF no los tienen
        BaseFont normal = fuente("NotoSans-Regular.ttf");
        BaseFont negrita = fuente("NotoSans-Bold.ttf");
        documento.add(new Paragraph("Contactos · " + FECHA.format(hoy) + " · " + filas.size()
                + (filas.size() == 1 ? " contacto" : " contactos"), new Font(negrita, 12)));
        documento.add(new Paragraph(" ", new Font(normal, 4)));

        PdfPTable tabla = new PdfPTable(anchos(columnas));
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);
        Font cabecera = new Font(negrita, 7.5f);
        Font celda = new Font(normal, 7.5f);
        for (Columna columna : columnas) {
            PdfPCell c = new PdfPCell(new Phrase(columna.titulo(), cabecera));
            c.setBackgroundColor(new Color(0xEE, 0xF1, 0xF6));
            c.setPadding(4);
            tabla.addCell(c);
        }
        for (FilaContacto fila : filas) {
            for (Columna columna : columnas) {
                Object valor = columna.valor().apply(fila);
                String texto = valor == null ? "" : valor instanceof LocalDate d ? FECHA.format(d) : valor.toString();
                PdfPCell c = new PdfPCell(new Phrase(texto, celda));
                c.setPadding(3);
                c.setVerticalAlignment(Element.ALIGN_MIDDLE);
                tabla.addCell(c);
            }
        }
        documento.add(tabla);
        documento.close();
        return salida.toByteArray();
    }

    private static float[] anchos(List<Columna> columnas) {
        float[] anchos = new float[columnas.size()];
        for (int i = 0; i < anchos.length; i++) {
            anchos[i] = columnas.get(i).ancho();
        }
        return anchos;
    }

    private static BaseFont fuente(String archivo) {
        try (InputStream entrada = ExportadorContactos.class.getResourceAsStream("/fuentes/" + archivo)) {
            if (entrada == null) {
                throw new IllegalStateException("Falta la fuente " + archivo);
            }
            byte[] datos = entrada.readAllBytes();
            return BaseFont.createFont(archivo, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, datos, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
