package es.geex.contactos.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.ConsultaContactos;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.PaginaContactos;
import es.geex.contactos.domain.Contacto;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Fichas de contacto. {@code soloColaborador}: si no es {@code null}, solo los contactos que aportó ese
 * colaborador externo (es lo único que puede ver).
 */
public interface ContactoRepository {

    Optional<Contacto> buscar(DespachoId despacho, UUID id);

    /** Inserta o actualiza; falla con un conflicto de edición si la versión no coincide. */
    void guardar(Contacto contacto);

    void eliminar(UUID id);

    /** ¿Hay otro contacto (fuera de la papelera) con ese documento? */
    boolean existeDocumento(DespachoId despacho, String tipo, String numero, UUID excepto);

    PaginaContactos listar(DespachoId despacho, ConsultaContactos consulta, UsuarioId soloColaborador, int desde,
                           int limite);

    List<Contacto> listarPapelera(DespachoId despacho, UsuarioId soloColaborador);

    List<Contacto> buscarVarios(DespachoId despacho, Collection<UUID> ids);
}
