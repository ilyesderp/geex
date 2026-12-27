package es.geex.contactos.application.port.out;

import es.geex.contactos.domain.Consentimiento;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsentimientoRepository {

    /** Historial de un contacto, del más reciente al más antiguo. */
    List<Consentimiento> listar(UUID contacto);

    Optional<Consentimiento> buscar(UUID id);

    void guardar(Consentimiento consentimiento);
}
