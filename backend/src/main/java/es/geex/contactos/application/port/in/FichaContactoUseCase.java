package es.geex.contactos.application.port.in;

import es.geex.contactos.application.port.in.ContactosUseCase.ArchivoVista;
import es.geex.contactos.domain.CaraDocumento;
import es.geex.contactos.domain.Consentimiento.TipoConsentimiento;
import es.geex.compartido.domain.TipoArchivo;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Apartados de la ficha con datos propios: notas, contactos vinculados, LOPD y documento de identidad. */
public interface FichaContactoUseCase {

    // ── Notas ────────────────────────────────────────────────────────────────

    List<NotaVista> listarNotas(UUID contacto);

    NotaVista anadirNota(UUID contacto, String texto);

    /** Quien la escribió, o el titular. */
    void eliminarNota(UUID contacto, UUID nota);

    // ── Contactos vinculados ─────────────────────────────────────────────────

    List<VinculoVista> listarVinculos(UUID contacto);

    VinculoVista vincular(UUID contacto, UUID vinculado, String parentesco, String detalle);

    void desvincular(UUID contacto, UUID vinculo);

    // ── LOPD ─────────────────────────────────────────────────────────────────

    List<ConsentimientoVista> listarConsentimientos(UUID contacto);

    /** @param documento el impreso firmado (opcional) */
    ConsentimientoVista registrarConsentimiento(UUID contacto, TipoConsentimiento tipo, boolean otorgado,
                                                LocalDate fecha, Archivo documento);

    Descarga descargarDocumentoConsentimiento(UUID contacto, UUID consentimiento);

    // ── Documento de identidad (anverso y reverso) ───────────────────────────

    ArchivoVista subirDocumentoIdentidad(UUID contacto, CaraDocumento cara, Archivo archivo);

    Descarga descargarDocumentoIdentidad(UUID contacto, CaraDocumento cara);

    void eliminarDocumentoIdentidad(UUID contacto, CaraDocumento cara);

    /** Archivo recibido (aún sin validar: lo valida el caso de uso por su contenido). */
    record Archivo(String nombre, byte[] contenido) {
    }

    /** Contenido para descargar. Quien lo recibe debe cerrar el flujo. */
    record Descarga(String nombre, TipoArchivo tipo, long tamano, InputStream datos) {
    }

    record NotaVista(UUID id, String texto, UUID autorId, String autor, Instant creadaEn, boolean puedeBorrar) {
    }

    /**
     * Vínculo visto desde una ficha.
     *
     * @param esPrincipal el contacto de la ficha es quien aporta el familiar (el vínculo se creó desde su ficha)
     */
    record VinculoVista(UUID id, UUID contactoId, String codigo, String nombreCompleto, String tipoCliente,
                        String parentesco, String detalle, boolean esPrincipal, Instant creadoEn) {
    }

    record ConsentimientoVista(UUID id, TipoConsentimiento tipo, String tipoEtiqueta, boolean otorgado,
                               LocalDate fecha, ArchivoVista documento, String registradoPor, Instant registradoEn) {
    }
}
