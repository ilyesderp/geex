package es.geex.plazos.application.port.in;

import es.geex.compartido.domain.DespachoId;

/** Recalcular las fechas cuando cambia algo de lo que dependen (festivos del calendario laboral). */
public interface RecalcularPlazosUseCase {

    /** Los plazos de un despacho (cambió un festivo local). */
    void recalcular(DespachoId despacho);

    /** Los de todos los despachos con plazos (cambió un festivo nacional o autonómico). */
    void recalcularTodos();
}
