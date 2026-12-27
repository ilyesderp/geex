package es.geex.configuracion.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.configuracion.domain.CampoPersonalizado;
import es.geex.configuracion.domain.EntidadPersonalizable;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampoPersonalizadoRepository {

    List<CampoPersonalizado> listar(DespachoId despacho, EntidadPersonalizable entidad);

    Optional<CampoPersonalizado> buscar(DespachoId despacho, UUID id);

    /** Inserta o actualiza; falla con un conflicto de edición si la versión no coincide. */
    void guardar(CampoPersonalizado campo);

    void guardarTodos(Collection<CampoPersonalizado> campos);
}
