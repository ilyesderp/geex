package es.geex.plazos.application.port.in;

import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.FilaPlazo;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Lo que el módulo Contactos comunica a Plazos. Se llama dentro de la misma transacción que el cambio de la
 * ficha: si la ficha se guarda, sus plazos también; nunca queda un plazo sin calcular.
 */
public interface RegistroPlazos {

    /** Recalcula (o quita) la renovación y la nacionalidad de un contacto con su situación actual. */
    void sincronizar(SituacionContacto situacion);

    /** Plazos de varios contactos (para columnas del listado y la ficha), por contacto. */
    Map<UUID, PlazosContacto> consultarPlazosDeContactos(Collection<UUID> contactos);

    /**
     * Todo lo que influye en los plazos de un contacto.
     *
     * @param nombre           «Apellidos, Nombre» o la razón social
     * @param caducidad        caducidad de la tarjeta vigente
     * @param presentadaEl     fecha en que se presentó su renovación
     * @param inicioResidencia inicio de la residencia legal (concesión de la residencia inicial)
     */
    record SituacionContacto(
            UUID contactoId,
            int codigo,
            String nombre,
            String documento,
            UUID colaboradorId,
            boolean enPapelera,
            boolean personaJuridica,
            boolean residente,
            String regimen,
            String tipoResidencia,
            LocalDate caducidad,
            LocalDate presentadaEl,
            String siguienteTipo,
            LocalDate inicioResidencia,
            String supuestoNacionalidad) {
    }

    /** Los plazos de un contacto; cualquiera de los dos puede faltar. */
    record PlazosContacto(FilaPlazo renovacion, FilaPlazo nacionalidad) {
    }
}
