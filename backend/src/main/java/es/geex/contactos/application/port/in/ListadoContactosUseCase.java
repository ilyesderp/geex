package es.geex.contactos.application.port.in;

import es.geex.compartido.domain.ReglaNegocioException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Listado de contactos: "no quiero que el listado esté por páginas, quiero todos los clientes listados
 * seguidos" (pág. 5). El navegador pide tramos según se desplaza, así que se ve como una sola lista
 * aunque haya decenas de miles. También la exportación a Excel o PDF (pág. 11).
 */
public interface ListadoContactosUseCase {

    int LIMITE_TRAMO = 500;
    int MAXIMO_EXCEL = 100_000;
    int MAXIMO_PDF = 2_000;

    PaginaContactos listarContactos(ConsultaContactos consulta, int desde, int limite);

    /** Todas las filas que cumplen la consulta, para exportarlas; queda en la auditoría. */
    List<FilaContacto> exportarContactos(ConsultaContactos consulta, FormatoExportacion formato);

    /**
     * @param procedencias identificadores de colaborador, o {@link #PROCEDENCIA_DIRECTA} para los clientes
     *                     directos del despacho
     */
    record ConsultaContactos(String busqueda, Set<String> tiposCliente, Set<String> tiposPersona,
                             Set<String> nacionalidades, Set<String> regimenes, Boolean residente,
                             Set<String> procedencias, Set<Integer> aniosCaducidad, Set<Integer> mesesCaducidad,
                             CampoOrden orden, boolean descendente) {

        public static final String PROCEDENCIA_DIRECTA = "DIRECTO";

        public ConsultaContactos {
            tiposCliente = tiposCliente == null ? Set.of() : Set.copyOf(tiposCliente);
            tiposPersona = tiposPersona == null ? Set.of() : Set.copyOf(tiposPersona);
            nacionalidades = nacionalidades == null ? Set.of() : Set.copyOf(nacionalidades);
            regimenes = regimenes == null ? Set.of() : Set.copyOf(regimenes);
            procedencias = procedencias == null ? Set.of() : Set.copyOf(procedencias);
            orden = orden == null ? CampoOrden.NOMBRE : orden;
            aniosCaducidad = aniosCaducidad == null ? Set.of() : Set.copyOf(aniosCaducidad);
            mesesCaducidad = mesesCaducidad == null ? Set.of() : Set.copyOf(mesesCaducidad);
            if (mesesCaducidad.stream().anyMatch(m -> m < 1 || m > 12)) {
                throw new ReglaNegocioException("MES_NO_VALIDO", "El mes debe estar entre 1 y 12");
            }
        }
    }

    enum CampoOrden { NOMBRE, CODIGO, FECHA_ALTA, NACIONALIDAD, REGIMEN, TIPO_CLIENTE, CADUCIDAD }

    enum FormatoExportacion { EXCEL, PDF }

    record PaginaContactos(List<FilaContacto> filas, long total) {
    }

    /**
     * Una fila del listado. El estado de la renovación y la fecha de la nacionalidad los calcula el módulo
     * Plazos.
     *
     * @param tipoResidencia    tipo de la tarjeta vigente
     * @param caducidadTarjeta  caducidad de la tarjeta vigente
     * @param estadoRenovacion  estado de hoy de su renovación (PROXIMA, AVISAR…)
     * @param nacionalidadDesde primer día en que puede pedir la nacionalidad por residencia
     */
    record FilaContacto(UUID id, String codigo, LocalDate fechaAlta, String tipoPersona, String tipoCliente,
                        String nombre, String apellido1, String apellido2, String nombreCompleto,
                        String tipoDocumento, String numeroDocumento, String telefono1, String telefono2,
                        String email, String nacionalidad, String regimen, boolean residente, UUID colaboradorId,
                        Map<String, Object> campos, String tipoResidencia, LocalDate caducidadTarjeta,
                        String siguienteTipoResidencia, String estadoRenovacion, String estadoRenovacionEtiqueta,
                        LocalDate nacionalidadDesde) {

        public FilaContacto conPlazos(String estado, String etiqueta, LocalDate desde) {
            return new FilaContacto(id, codigo, fechaAlta, tipoPersona, tipoCliente, nombre, apellido1, apellido2,
                    nombreCompleto, tipoDocumento, numeroDocumento, telefono1, telefono2, email, nacionalidad,
                    regimen, residente, colaboradorId, campos, tipoResidencia, caducidadTarjeta,
                    siguienteTipoResidencia, estado, etiqueta, desde);
        }
    }
}
