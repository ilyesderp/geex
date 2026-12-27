package es.geex.plazos.domain.evento;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.EventoAuditable;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;

/** Cambio de una regla de plazos (renovación por régimen o nacionalidad por supuesto), para la auditoría. */
public record ReglaPlazoModificada(DespachoId despachoId, UsuarioId actorId, String descripcion, String entidadId,
                                  Instant ocurridoEn) implements EventoAuditable {

    @Override
    public String accion() {
        return "REGLA_PLAZO_MODIFICADA";
    }

    @Override
    public String entidadTipo() {
        return "REGLA_PLAZO";
    }
}
