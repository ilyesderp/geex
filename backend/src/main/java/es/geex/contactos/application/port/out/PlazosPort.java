package es.geex.contactos.application.port.out;

import es.geex.contactos.application.port.in.FichaResidenciaUseCase.PlazoVista;
import es.geex.contactos.domain.Contacto;
import es.geex.contactos.domain.SituacionResidencia;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Módulo Plazos: renovación y nacionalidad de cada contacto, calculadas en la misma transacción. */
public interface PlazosPort {

    void sincronizar(Contacto contacto, SituacionResidencia situacion);

    Map<UUID, PlazosContacto> plazosDe(Collection<UUID> contactos);

    record PlazosContacto(PlazoVista renovacion, PlazoVista nacionalidad) {
    }
}
