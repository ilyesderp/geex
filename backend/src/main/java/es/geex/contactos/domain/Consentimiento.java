package es.geex.contactos.domain;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Constancia de un consentimiento del cliente (LOPD/RGPD): "quiero que conste la firma del cliente de
 * consentimiento de tratamiento de sus datos y del envío de comunicaciones comerciales" (pág. 16).
 *
 * <p>Nunca se modifica: cada cambio (otorgar, retirar) es un registro nuevo, así queda el historial que
 * exige el principio de responsabilidad proactiva (art. 5.2 y 7.1 RGPD). El vigente es el último.
 *
 * @param fecha     día en que el cliente lo otorgó o lo retiró
 * @param documento el impreso firmado, si se ha subido
 */
public record Consentimiento(UUID id, DespachoId despachoId, UUID contactoId, TipoConsentimiento tipo,
                             boolean otorgado, LocalDate fecha, ArchivoAdjunto documento, UsuarioId registradoPor,
                             Instant registradoEn) {

    public Consentimiento {
        Objects.requireNonNull(id);
        Objects.requireNonNull(despachoId);
        Objects.requireNonNull(contactoId);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(fecha);
        Objects.requireNonNull(registradoPor);
        Objects.requireNonNull(registradoEn);
    }

    public static Consentimiento registrar(DespachoId despacho, UUID contacto, TipoConsentimiento tipo,
                                           boolean otorgado, LocalDate fecha, ArchivoAdjunto documento,
                                           UsuarioId autor, Instant ahora, LocalDate hoy) {
        if (fecha == null) {
            throw new ReglaNegocioException("FECHA_OBLIGATORIA", "Indica la fecha");
        }
        if (fecha.isAfter(hoy)) {
            throw new ReglaNegocioException("FECHA_FUTURA", "La fecha no puede ser posterior a hoy");
        }
        return new Consentimiento(UUID.randomUUID(), despacho, contacto, tipo, otorgado, fecha, documento, autor,
                ahora);
    }

    public enum TipoConsentimiento {
        /** Obligatorio para tratar los datos del cliente. */
        TRATAMIENTO_DATOS("Tratamiento de datos personales"),
        /** Voluntario: avisos comerciales y campañas de difusión. */
        COMUNICACIONES_COMERCIALES("Comunicaciones comerciales y campañas");

        private final String etiqueta;

        TipoConsentimiento(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }
}
