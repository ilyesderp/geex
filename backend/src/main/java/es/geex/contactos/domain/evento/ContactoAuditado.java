package es.geex.contactos.domain.evento;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.EventoAuditable;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.util.UUID;

/**
 * Cambio en un contacto que queda en el registro de auditoría (alta, modificación, papelera, notas,
 * vínculos, consentimientos, documentos, exportaciones). La descripción identifica al contacto por su
 * código y nombre, nunca con datos sensibles como el número de documento.
 */
public record ContactoAuditado(DespachoId despachoId, UsuarioId actorId, String accion, UUID contactoId,
                               String descripcion, Instant ocurridoEn) implements EventoAuditable {

    @Override
    public String entidadTipo() {
        return "CONTACTO";
    }

    @Override
    public String entidadId() {
        return contactoId == null ? "" : contactoId.toString();
    }
}
