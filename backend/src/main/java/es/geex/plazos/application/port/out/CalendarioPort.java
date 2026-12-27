package es.geex.plazos.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.plazos.domain.CalendarioPlazos;
import java.time.LocalDate;

/** Días inhábiles del despacho (módulo Calendario laboral). */
public interface CalendarioPort {

    CalendarioPlazos calendario(DespachoId despacho, LocalDate desde, LocalDate hasta);
}
