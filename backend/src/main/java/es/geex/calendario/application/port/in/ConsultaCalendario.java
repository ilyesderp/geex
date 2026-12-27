package es.geex.calendario.application.port.in;

import es.geex.compartido.domain.DespachoId;
import java.time.LocalDate;
import java.util.Set;

/** Días inhábiles de un despacho para el cómputo de plazos (lo usa el módulo Plazos). */
public interface ConsultaCalendario {

    /** Festivos nacionales, de la comunidad del despacho y locales entre dos fechas (incluidas). */
    DiasInhabiles consultarDiasInhabiles(DespachoId despacho, LocalDate desde, LocalDate hasta);

    /**
     * @param festivos         días inhábiles distintos de sábados y domingos
     * @param aniosConfirmados años con el calendario nacional oficial (no provisional) cargado
     */
    record DiasInhabiles(Set<LocalDate> festivos, Set<Integer> aniosConfirmados) {
    }
}
