package es.geex.plazos.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;

/**
 * Días inhábiles para el cómputo: sábados, domingos y los festivos del despacho (nacionales, de su
 * comunidad y locales; art. 30.2, 30.6 y 30.7 Ley 39/2015).
 *
 * @param aniosConfirmados años con el calendario nacional oficial (BOE) cargado; en los demás solo se
 *                         conocen los fines de semana y los festivos fijos, y un plazo que acabe en ellos
 *                         puede moverse cuando se publique el calendario
 */
public record CalendarioPlazos(Set<LocalDate> festivos, Set<Integer> aniosConfirmados) {

    public CalendarioPlazos {
        festivos = Set.copyOf(festivos);
        aniosConfirmados = Set.copyOf(aniosConfirmados);
    }

    public static CalendarioPlazos de(Collection<LocalDate> festivos, Collection<Integer> aniosConfirmados) {
        return new CalendarioPlazos(Set.copyOf(festivos), Set.copyOf(aniosConfirmados));
    }

    public boolean esHabil(LocalDate fecha) {
        DayOfWeek dia = fecha.getDayOfWeek();
        return dia != DayOfWeek.SATURDAY && dia != DayOfWeek.SUNDAY && !festivos.contains(fecha);
    }

    public boolean confirmado(LocalDate fecha) {
        return aniosConfirmados.contains(fecha.getYear());
    }
}
