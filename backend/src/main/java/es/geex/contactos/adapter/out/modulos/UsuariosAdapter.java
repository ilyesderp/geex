package es.geex.contactos.adapter.out.modulos;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.Rol;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.out.UsuariosPort;
import es.geex.identidad.application.port.in.ConsultaUsuarios;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Nombres de usuarios y colaboradores externos, a través de la interfaz pública del módulo Identidad. */
@Component
class UsuariosAdapter implements UsuariosPort {

    private final ConsultaUsuarios usuarios;

    UsuariosAdapter(ConsultaUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Map<UsuarioId, String> nombres(Collection<UsuarioId> ids) {
        return ids.isEmpty() ? Map.of() : usuarios.obtenerNombres(ids);
    }

    @Override
    public List<ColaboradorExterno> colaboradores(DespachoId despacho) {
        return usuarios.obtenerMiembrosConRol(despacho, Rol.COLABORADOR).stream()
                .map(m -> new ColaboradorExterno(m.id(), m.nombre(), m.activo()))
                .toList();
    }
}
