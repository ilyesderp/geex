package es.geex.contactos.application.port.out;

import es.geex.contactos.domain.Nota;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotaRepository {

    /** Las notas de un contacto, de la más reciente a la más antigua. */
    List<Nota> listar(UUID contacto);

    Optional<Nota> buscar(UUID id);

    void guardar(Nota nota);

    void eliminar(UUID id);
}
