package es.geex.calendario.domain.evento;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.EventoAuditable;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;

/**
 * @param afectaATodos {@code true} si cambió un festivo nacional o autonómico (común a varios despachos);
 *                     {@code false} si fue un festivo local del despacho
 */
public record CalendarioModificado(DespachoId despachoId, UsuarioId actorId, String descripcion, String entidadId,
                                   Instant ocurridoEn, boolean afectaATodos) implements EventoAuditable {

    @Override
    public String accion() {
        return "CALENDARIO_MODIFICADO";
    }

    @Override
    public String entidadTipo() {
        return "DIA_INHABIL";
    }
}
