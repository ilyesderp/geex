package es.geex.contactos;

import static org.assertj.core.api.Assertions.assertThat;

import es.geex.soporte.PruebaIntegracion;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Contactos a través de la API: reglas de la ficha, listado, permisos, concurrencia, aislamiento y archivos. */
class ContactosIntegracionTest extends PruebaIntegracion {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F',
            0, 1, 1, 0, 0, 1};

    private Sesion titular;

    @BeforeEach
    void preparar() {
        reiniciarBaseDeDatos();
        titular = iniciarSesion(instalar("Despacho de pruebas"));
    }

    /** Ficha mínima válida de un cliente principal; {@code extra} añade o sustituye campos JSON. */
    private static String ficha(String nombre, String apellido, String extra) {
        return """
                {"tipoPersona":"FISICA","tipoCliente":"PRINCIPAL","residente":true,"nombre":"%s","apellido1":"%s",
                 "nacionalidad":"MAR","regimen":"GENERAL",
                 "telefonos":[{"numero":"600 11 22 33"}],"emails":[{"direccion":"%s@correo.test"}],
                 "direcciones":[{"tipo":"EMPADRONAMIENTO","via":"C/ Mayor 1","codigoPostal":"03001","municipio":"Alicante"}],
                 "campos":{}%s}""".formatted(nombre, apellido, correo(nombre), extra == null || extra.isBlank() ? "" : "," + extra);
    }

    /** Parte local de un correo válida a partir del nombre (sin tildes ni espacios). */
    private static String correo(String nombre) {
        return java.text.Normalizer.normalize(nombre, java.text.Normalizer.Form.NFD).replaceAll("[^A-Za-z0-9]", "")
                .toLowerCase();
    }

    private String crear(Sesion sesion, String json) {
        var respuesta = post("/api/contactos", sesion.token(), json);
        assertThat(respuesta.estado()).as(respuesta.cuerpo()).isEqualTo(201);
        return respuesta.json().get("id").asString();
    }

    // ── Ficha ────────────────────────────────────────────────────────────────

    @Test
    void alta_con_codigo_automatico_y_reglas_de_la_ficha() {
        var alta = post("/api/contactos", titular.token(), ficha("Íñigo", "García", "\"apellido2\":\"Núñez\","
                + "\"tipoDocumento\":\"NIE\",\"numeroDocumento\":\"x-1234567-l\""));
        assertThat(alta.estado()).as(alta.cuerpo()).isEqualTo(201);
        assertThat(alta.json().get("codigo").asString()).isEqualTo("00001");
        assertThat(alta.json().get("numeroDocumento").asString()).isEqualTo("X1234567L");
        assertThat(alta.json().get("lopd").get("pendiente").asBoolean()).isTrue();
        assertThat(alta.json().get("fechaAlta").asString()).isNotBlank();

        var segundo = post("/api/contactos", titular.token(), ficha("Ana", "López", null));
        assertThat(segundo.json().get("codigo").asString()).isEqualTo("00002");

        // Sin correo no se puede guardar un cliente principal
        var sinCorreo = post("/api/contactos", titular.token(),
                ficha("Luis", "Ruiz", null).replace("\"emails\":[{\"direccion\":\"luis@correo.test\"}]", "\"emails\":[]"));
        assertThat(sinCorreo.estado()).isEqualTo(422);
        assertThat(sinCorreo.codigoError()).isEqualTo("MEDIO_CONTACTO_OBLIGATORIO");

        // Un valor que no está en las listas del despacho
        var nacionalidadInventada = post("/api/contactos", titular.token(),
                ficha("Eva", "Sanz", null).replace("\"MAR\"", "\"XXX\""));
        assertThat(nacionalidadInventada.codigoError()).isEqualTo("VALOR_NO_VALIDO");

        // El mismo NIE no puede estar dos veces
        var duplicado = post("/api/contactos", titular.token(), ficha("Otro", "Más",
                "\"tipoDocumento\":\"NIE\",\"numeroDocumento\":\"X1234567L\""));
        assertThat(duplicado.codigoError()).isEqualTo("DOCUMENTO_DUPLICADO");
    }

    @Test
    void altas_simultaneas_reciben_codigos_distintos() throws Exception {
        List<Callable<String>> altas = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            int n = i;
            altas.add(() -> post("/api/contactos", titular.token(), ficha("Cliente" + n, "Simultaneo", null))
                    .json().get("codigo").asString());
        }
        Set<String> codigos = new HashSet<>();
        try (var hilos = Executors.newFixedThreadPool(6)) {
            for (Future<String> codigo : hilos.invokeAll(altas)) {
                codigos.add(codigo.get());
            }
        }
        assertThat(codigos).hasSize(12);
    }

    @Test
    void dos_ediciones_sobre_la_misma_version_dan_conflicto() {
        String id = crear(titular, ficha("Ana", "López", null));
        String cambio = ficha("Ana María", "López", "\"version\":0");
        assertThat(put("/api/contactos/" + id, titular.token(), cambio).estado()).isEqualTo(200);
        var segundo = put("/api/contactos/" + id, titular.token(), cambio);
        assertThat(segundo.estado()).isEqualTo(409);
        assertThat(segundo.codigoError()).isEqualTo("CONFLICTO_EDICION");
    }

    @Test
    void los_campos_personalizados_se_validan_y_se_guardan() {
        post("/api/campos-personalizados/CONTACTO", titular.token(),
                "{\"etiqueta\":\"Idioma\",\"tipo\":\"LISTA\",\"opciones\":[\"Árabe\",\"Inglés\"]}");
        var malo = post("/api/contactos", titular.token(), ficha("Ana", "López", "").replace("\"campos\":{}",
                "\"campos\":{\"idioma\":\"Ruso\"}"));
        assertThat(malo.codigoError()).isEqualTo("VALOR_CAMPO_NO_VALIDO");
        var bueno = post("/api/contactos", titular.token(), ficha("Ana", "López", "").replace("\"campos\":{}",
                "\"campos\":{\"idioma\":\"Árabe\"}"));
        assertThat(bueno.json().get("campos").get("idioma").asString()).isEqualTo("Árabe");
    }

    // ── Listado ──────────────────────────────────────────────────────────────

    @Test
    void el_buscador_ignora_tildes_y_encuentra_por_telefono_o_documento() {
        crear(titular, ficha("Íñigo", "García", "\"tipoDocumento\":\"DNI\",\"numeroDocumento\":\"12345678Z\""));
        crear(titular, ficha("Ana", "López", null).replace("600 11 22 33", "611 99 88 77"));

        assertThat(listar("busqueda=garcia").get("total").asLong()).isEqualTo(1);
        assertThat(listar("busqueda=INIGO%20garc").get("total").asLong()).isEqualTo(1);
        assertThat(listar("busqueda=611998877").get("filas").get(0).get("nombre").asString()).isEqualTo("Ana");
        assertThat(listar("busqueda=12345678z").get("total").asLong()).isEqualTo(1);
        assertThat(listar("busqueda=%25").get("total").asLong()).as("los comodines se buscan literalmente").isZero();
    }

    @Test
    void ordena_en_espanol_filtra_y_entrega_por_tramos() {
        for (String apellido : List.of("Zapata", "Álvarez", "Ñúñez", "Navarro", "Abad")) {
            crear(titular, ficha("Persona", apellido, null));
        }
        crear(titular, ficha("Persona", "Ortega", null).replace("\"MAR\"", "\"COL\""));

        var todos = listar("orden=NOMBRE");
        List<String> apellidos = new ArrayList<>();
        todos.get("filas").forEach(f -> apellidos.add(f.get("apellido1").asString()));
        assertThat(apellidos).containsExactly("Abad", "Álvarez", "Navarro", "Ñúñez", "Ortega", "Zapata");

        assertThat(listar("nacionalidad=COL").get("total").asLong()).isEqualTo(1);
        var tramo = listar("orden=NOMBRE&desde=2&limite=2");
        assertThat(tramo.get("total").asLong()).isEqualTo(6);
        assertThat(tramo.get("filas").get(0).get("apellido1").asString()).isEqualTo("Navarro");
        assertThat(get("/api/contactos?limite=501", titular.token()).codigoError()).isEqualTo("TRAMO_NO_VALIDO");
    }

    private tools.jackson.databind.JsonNode listar(String parametros) {
        var r = get("/api/contactos?" + parametros, titular.token());
        assertThat(r.estado()).as(r.cuerpo()).isEqualTo(200);
        return r.json();
    }

    // ── Papelera y permisos ──────────────────────────────────────────────────

    @Test
    void la_papelera_se_restaura_y_solo_el_titular_elimina_definitivamente() {
        String id = crear(titular, ficha("Ana", "López", null));
        Sesion gestor = altaUsuario(titular, "GESTOR");
        assertThat(delete("/api/contactos/" + id, gestor.token()).estado()).as("el gestor no borra").isEqualTo(403);

        Sesion abogado = altaUsuario(titular, "ABOGADO");
        assertThat(delete("/api/contactos/" + id, titular.token()).estado()).isEqualTo(204);
        assertThat(get("/api/contactos/" + id, titular.token()).json().get("enPapelera").asBoolean()).isTrue();
        assertThat(listar("").get("total").asLong()).isZero();
        assertThat(get("/api/contactos/papelera", titular.token()).json().size()).isEqualTo(1);

        assertThat(post("/api/contactos/" + id + "/restaurar", titular.token(), null).estado()).isEqualTo(200);
        assertThat(listar("").get("total").asLong()).isEqualTo(1);

        delete("/api/contactos/" + id, titular.token());
        assertThat(delete("/api/contactos/" + id + "/definitivo", abogado.token()).estado())
                .as("solo el titular").isIn(403);
        assertThat(delete("/api/contactos/" + id + "/definitivo", titular.token()).estado()).isEqualTo(204);
        assertThat(get("/api/contactos/" + id, titular.token()).estado()).isEqualTo(404);
        esperarA(() -> get("/api/auditoria?pagina=0&tamano=50", titular.token()).cuerpo()
                .contains("Eliminado definitivamente"));
    }

    @Test
    void un_colaborador_externo_solo_ve_los_clientes_que_aporto() {
        Sesion colaborador = altaUsuario(titular, "COLABORADOR");
        String colaboradorId = usuarioId(colaborador);
        assertThat(get("/api/contactos/colaboradores", titular.token()).cuerpo()).contains(colaboradorId);

        String suyo = crear(titular, ficha("Cliente", "DelColaborador", "\"colaboradorId\":\"" + colaboradorId + "\""));
        String ajeno = crear(titular, ficha("Cliente", "Directo", null));

        var lista = get("/api/contactos", colaborador.token()).json();
        assertThat(lista.get("total").asLong()).isEqualTo(1);
        assertThat(lista.get("filas").get(0).get("id").asString()).isEqualTo(suyo);
        assertThat(get("/api/contactos/" + ajeno, colaborador.token()).estado()).isEqualTo(404);
        assertThat(get("/api/contactos/" + suyo, colaborador.token()).estado()).isEqualTo(200);

        // Filtro por procedencia en el listado del despacho
        assertThat(listar("procedencia=DIRECTO").get("total").asLong()).isEqualTo(1);
        assertThat(listar("procedencia=" + colaboradorId).get("total").asLong()).isEqualTo(1);

        // Solo puede figurar como procedencia un colaborador externo
        var noColaborador = post("/api/contactos", titular.token(), ficha("Otro", "Cliente",
                "\"colaboradorId\":\"" + usuarioId(titular) + "\""));
        assertThat(noColaborador.codigoError()).isEqualTo("COLABORADOR_NO_VALIDO");
    }

    @Test
    void exportar_exige_su_permiso_y_queda_en_la_auditoria() {
        crear(titular, ficha("Ștefan", "Popescu", null));
        Sesion gestor = altaUsuario(titular, "GESTOR");
        assertThat(getBinario("/api/contactos/exportacion?formato=EXCEL", gestor.token()).estado()).isEqualTo(403);

        var excel = getBinario("/api/contactos/exportacion?formato=EXCEL&columna=codigo&columna=nombre"
                + "&columna=nacionalidad", titular.token());
        assertThat(excel.estado()).isEqualTo(200);
        assertThat(new String(excel.cuerpo(), 0, 2, StandardCharsets.ISO_8859_1)).as("un .xlsx es un ZIP").isEqualTo("PK");
        assertThat(excel.cabeceras().firstValue("Content-Disposition").orElse("")).contains(".xlsx");

        // El contenido: títulos, el nombre de la lista (no su código) y las fechas como fechas de Excel
        var conFecha = getBinario("/api/contactos/exportacion?formato=EXCEL&columna=codigo&columna=nombre"
                + "&columna=nacionalidad&columna=fechaAlta", titular.token());
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(conFecha.cuerpo()))) {
            var hoja = libro.getSheetAt(0);
            assertThat(hoja.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Código");
            assertThat(hoja.getRow(0).getCell(3).getStringCellValue()).isEqualTo("Fecha alta");
            assertThat(hoja.getRow(1).getCell(0).getStringCellValue()).isEqualTo("00001");
            assertThat(hoja.getRow(1).getCell(1).getStringCellValue()).isEqualTo("Ștefan");
            assertThat(hoja.getRow(1).getCell(2).getStringCellValue()).isEqualTo("Marruecos");
            assertThat(org.apache.poi.ss.usermodel.DateUtil.isCellDateFormatted(hoja.getRow(1).getCell(3)))
                    .as("la fecha de alta es una fecha de Excel, no un texto").isTrue();
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }

        var pdf = getBinario("/api/contactos/exportacion?formato=PDF", titular.token());
        assertThat(pdf.estado()).isEqualTo(200);
        assertThat(new String(pdf.cuerpo(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        try {
            String texto = new org.openpdf.text.pdf.parser.PdfTextExtractor(new org.openpdf.text.pdf.PdfReader(pdf.cuerpo()))
                    .getTextFromPage(1);
            assertThat(texto).as("la fuente incrustada dibuja caracteres que las de serie del PDF no tienen")
                    .contains("Ștefan").contains("Popescu").contains("Marruecos").contains("1 contacto");
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        esperarA(() -> get("/api/auditoria?pagina=0&tamano=50", titular.token()).cuerpo().contains("Exportados 1 contactos a PDF"));
    }

    // ── Apartados de la ficha ────────────────────────────────────────────────

    @Test
    void notas_con_autor_y_solo_las_borra_quien_las_escribio_o_el_titular() {
        String id = crear(titular, ficha("Ana", "López", null));
        Sesion gestor = altaUsuario(titular, "GESTOR");
        String notaTitular = post("/api/contactos/" + id + "/notas", titular.token(), "{\"texto\":\"Llamó por la tarde\"}")
                .json().get("id").asString();
        var notaGestor = post("/api/contactos/" + id + "/notas", gestor.token(), "{\"texto\":\"Trae el padrón\"}");
        assertThat(notaGestor.json().get("autor").asString()).contains("Prueba");

        var notas = get("/api/contactos/" + id + "/notas", gestor.token()).json();
        assertThat(notas.size()).isEqualTo(2);
        assertThat(notas.get(0).get("texto").asString()).as("la más reciente primero").isEqualTo("Trae el padrón");

        assertThat(delete("/api/contactos/" + id + "/notas/" + notaTitular, gestor.token()).estado()).isEqualTo(403);
        assertThat(delete("/api/contactos/" + id + "/notas/" + notaGestor.json().get("id").asString(), titular.token())
                .estado()).isEqualTo(204);
    }

    @Test
    void los_vinculos_se_ven_desde_las_dos_fichas() {
        String principal = crear(titular, ficha("Ahmed", "Benali", null));
        String familiar = crear(titular, ficha("Fatima", "Benali", null)
                .replace("\"PRINCIPAL\"", "\"VINCULADO\"")
                .replace(",\"emails\":[{\"direccion\":\"fatima@correo.test\"}]", ",\"emails\":[]"));

        var sinParentesco = post("/api/contactos/" + principal + "/vinculos", titular.token(),
                "{\"vinculadoId\":\"" + familiar + "\",\"parentesco\":\"\"}");
        assertThat(sinParentesco.estado()).isEqualTo(400);

        var vinculo = post("/api/contactos/" + principal + "/vinculos", titular.token(),
                "{\"vinculadoId\":\"" + familiar + "\",\"parentesco\":\"CONYUGE\"}");
        assertThat(vinculo.estado()).as(vinculo.cuerpo()).isEqualTo(201);
        var otraVez = post("/api/contactos/" + familiar + "/vinculos", titular.token(),
                "{\"vinculadoId\":\"" + principal + "\",\"parentesco\":\"CONYUGE\"}");
        assertThat(otraVez.codigoError()).isEqualTo("YA_VINCULADOS");

        var desdeFamiliar = get("/api/contactos/" + familiar + "/vinculos", titular.token()).json().get(0);
        assertThat(desdeFamiliar.get("nombreCompleto").asString()).isEqualTo("Ahmed Benali");
        assertThat(desdeFamiliar.get("esPrincipal").asBoolean()).isFalse();

        // Un familiar en la papelera deja de aparecer
        delete("/api/contactos/" + familiar, titular.token());
        assertThat(get("/api/contactos/" + principal + "/vinculos", titular.token()).json().size()).isZero();
    }

    @Test
    void lopd_historial_de_consentimientos_con_impreso_firmado() {
        String id = crear(titular, ficha("Ana", "López", null));
        var otorgado = multipart("POST", "/api/contactos/" + id + "/consentimientos", titular.token(),
                Map.of("tipo", "TRATAMIENTO_DATOS", "otorgado", "true", "fecha", "2026-10-01"),
                "documento", "lopd-firmada.pdf", "%PDF-1.7\nfirmado".getBytes(StandardCharsets.ISO_8859_1));
        assertThat(otorgado.estado()).as(otorgado.cuerpo()).isEqualTo(201);
        assertThat(get("/api/contactos/" + id, titular.token()).json().get("lopd").get("pendiente").asBoolean()).isFalse();

        multipart("POST", "/api/contactos/" + id + "/consentimientos", titular.token(),
                Map.of("tipo", "COMUNICACIONES_COMERCIALES", "otorgado", "false", "fecha", "2026-10-02"), null, null, null);
        var historial = get("/api/contactos/" + id + "/consentimientos", titular.token()).json();
        assertThat(historial.size()).isEqualTo(2);

        String consentimiento = otorgado.json().get("id").asString();
        var documento = getBinario("/api/contactos/" + id + "/consentimientos/" + consentimiento + "/documento",
                titular.token());
        assertThat(documento.estado()).isEqualTo(200);
        assertThat(documento.cabeceras().firstValue("Content-Type").orElse("")).startsWith("application/pdf");

        var futuro = multipart("POST", "/api/contactos/" + id + "/consentimientos", titular.token(),
                Map.of("tipo", "TRATAMIENTO_DATOS", "otorgado", "true", "fecha", "2099-01-01"), null, null, null);
        assertThat(futuro.codigoError()).isEqualTo("FECHA_FUTURA");
    }

    @Test
    void documento_de_identidad_se_sube_se_ve_y_se_aisla_por_despacho() {
        String id = crear(titular, ficha("Ana", "López", null));
        var exe = multipart("PUT", "/api/contactos/" + id + "/documento-identidad/ANVERSO", titular.token(), Map.of(),
                "archivo", "tarjeta.jpg", new byte[]{'M', 'Z', 0, 0, 0, 0});
        assertThat(exe.codigoError()).as("el tipo real manda, no la extensión").isEqualTo("TIPO_ARCHIVO_NO_ADMITIDO");

        var subida = multipart("PUT", "/api/contactos/" + id + "/documento-identidad/ANVERSO", titular.token(), Map.of(),
                "archivo", "tarjeta anverso.jpg", JPEG);
        assertThat(subida.estado()).as(subida.cuerpo()).isEqualTo(200);
        assertThat(get("/api/contactos/" + id, titular.token()).json().get("documentoAnverso").get("nombre").asString())
                .isEqualTo("tarjeta anverso.jpg");

        String comoElCliente = "application/pdf, image/jpeg, image/png, image/webp";
        var imagen = getBinario("/api/contactos/" + id + "/documento-identidad/ANVERSO", titular.token(), comoElCliente);
        assertThat(imagen.estado()).isEqualTo(200);
        assertThat(imagen.cuerpo()).isEqualTo(JPEG);
        assertThat(imagen.cabeceras().firstValue("Cache-Control").orElse("")).contains("no-store");

        // Otro despacho no lo ve (ni sabe que existe)
        Sesion otroDespacho = sesionEnNuevoDespacho(titular, "Otro despacho");
        assertThat(getBinario("/api/contactos/" + id + "/documento-identidad/ANVERSO", otroDespacho.token()).estado())
                .isEqualTo(404);

        // Borrar la cara exige el permiso de borrar documentos
        Sesion gestor = altaUsuario(titular, "GESTOR");
        assertThat(delete("/api/contactos/" + id + "/documento-identidad/ANVERSO", gestor.token()).estado()).isEqualTo(403);
        assertThat(delete("/api/contactos/" + id + "/documento-identidad/ANVERSO", titular.token()).estado()).isEqualTo(204);
        var noHay = getBinario("/api/contactos/" + id + "/documento-identidad/ANVERSO", titular.token(), comoElCliente);
        assertThat(noHay.estado()).isEqualTo(404);
        assertThat(new String(noHay.cuerpo(), StandardCharsets.UTF_8)).as("el error llega explicado")
                .contains("DOCUMENTO_NO_ENCONTRADO");
    }
}
