package es.geex.configuracion.domain.evento;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.EventoAuditable;
import es.geex.compartido.domain.UsuarioId;
import es.geex.configuracion.domain.EntidadPersonalizable;
import java.time.Instant;
import java.util.UUID;

public record CampoPersonalizadoModificado(DespachoId despachoId, UsuarioId actorId, EntidadPersonalizable entidad,
                                          UUID campoId, String cambio, Instant ocurridoEn) implements EventoAuditable {

    @Override
    public String accion() {
        return "CAMPO_PERSONALIZADO_MODIFICADO";
    }

    @Override
    public String descripcion() {
        return "Campos personalizados de " + entidad.nombre() + ": " + cambio;
    }

    @Override
    public String entidadTipo() {
        return "CAMPO_PERSONALIZADO";
    }

    @Override
    public String entidadId() {
        return campoId == null ? entidad.name() : campoId.toString();
    }
}
