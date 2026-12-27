package es.geex.contactos.application.service;

import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.domain.NoEncontradoException;
import es.geex.compartido.domain.Rol;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.out.ContactoRepository;
import es.geex.contactos.domain.Contacto;
import java.util.UUID;

/**
 * Carga contactos aplicando quién puede verlos: el despacho (además de Row Level Security) y la regla del
 * colaborador externo, que "solo ve los clientes que ha aportado al despacho". Un contacto que no se
 * puede ver responde igual que uno que no existe (404), para no revelar su existencia.
 */
class AccesoContactos {

    private final ContactoRepository contactos;
    private final ContextoUsuario contexto;

    AccesoContactos(ContactoRepository contactos, ContextoUsuario contexto) {
        this.contactos = contactos;
        this.contexto = contexto;
    }

    /** El colaborador al que se limita la visibilidad, o {@code null} si se ve todo el despacho. */
    UsuarioId soloColaborador() {
        return contexto.rol() == Rol.COLABORADOR ? contexto.usuarioId() : null;
    }

    /** Contacto visible y fuera de la papelera. */
    Contacto cargarActivo(UUID id) {
        Contacto contacto = cargar(id);
        if (contacto.estaEnPapelera()) {
            throw noEncontrado();
        }
        return contacto;
    }

    /** Contacto visible, esté o no en la papelera. */
    Contacto cargar(UUID id) {
        Contacto contacto = contactos.buscar(contexto.despachoId(), id).orElseThrow(AccesoContactos::noEncontrado);
        UsuarioId colaborador = soloColaborador();
        if (colaborador != null && !colaborador.equals(contacto.datos().colaboradorId())) {
            throw noEncontrado();
        }
        return contacto;
    }

    static NoEncontradoException noEncontrado() {
        return new NoEncontradoException("CONTACTO_NO_ENCONTRADO", "Contacto no encontrado");
    }
}
