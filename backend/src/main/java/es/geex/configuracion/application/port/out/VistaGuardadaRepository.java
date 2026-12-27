package es.geex.configuracion.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.configuracion.domain.ListaConVistas;
import es.geex.configuracion.domain.VistaGuardada;
import java.util.List;
import java.util.UUID;

public interface VistaGuardadaRepository {

    List<VistaGuardada> listar(DespachoId despacho, UsuarioId usuario, ListaConVistas lista);

    void guardar(VistaGuardada vista);

    void eliminar(UUID id);
}
