package es.geex.contactos.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Lo que la ficha necesita del módulo Identidad: nombres de usuarios y los colaboradores externos. */
public interface UsuariosPort {

    Map<UsuarioId, String> nombres(Collection<UsuarioId> usuarios);

    List<ColaboradorExterno> colaboradores(DespachoId despacho);

    record ColaboradorExterno(UsuarioId id, String nombre, boolean activo) {
    }
}
