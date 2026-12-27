package es.geex.contactos.application.port.out;

import es.geex.contactos.domain.Vinculo;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VinculoRepository {

    /** Vínculos en los que participa el contacto, en cualquiera de los dos extremos. */
    List<Vinculo> listar(UUID contacto);

    Optional<Vinculo> buscar(UUID id);

    /** ¿Ya están vinculados (en cualquier sentido)? */
    boolean existe(UUID unContacto, UUID otroContacto);

    void guardar(Vinculo vinculo);

    void eliminar(UUID id);
}
