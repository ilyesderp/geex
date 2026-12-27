package es.geex.plazos.domain;

import java.time.LocalDate;

/**
 * Cómputo de plazos administrativos (art. 30 Ley 39/2015, texto consolidado del BOE):
 * <ul>
 *   <li>30.2: en días hábiles se excluyen sábados, domingos y festivos; los días son naturales solo si la
 *       norma lo dice expresamente (si dice «días» sin más, son hábiles).</li>
 *   <li>30.3: se cuenta desde el día siguiente al de la fecha de partida.</li>
 *   <li>30.4: en meses o años, de fecha a fecha; si en el mes de vencimiento no hay día equivalente, acaba
 *       el último día del mes (es lo que hace {@link LocalDate#plusMonths(long)}). El Código Civil (art. 5.1)
 *       dice lo mismo para los años de residencia de la nacionalidad.</li>
 *   <li>30.5: si el último día es inhábil, el plazo se prorroga al primer día hábil siguiente.</li>
 * </ul>
 */
public final class Computo {

    private Computo() {
    }

    /** Último día de un plazo contado desde {@code desde}, prorrogado si cae en inhábil (art. 30.5). */
    public static Vencimiento limite(LocalDate desde, Duracion duracion, CalendarioPlazos calendario) {
        LocalDate natural = sumar(desde, duracion, calendario);
        LocalDate fecha = primerHabilDesde(natural, calendario);
        return new Vencimiento(natural, fecha, calendario.confirmado(fecha));
    }

    /** {@code desde} más la duración, sin prórroga. */
    public static LocalDate sumar(LocalDate desde, Duracion duracion, CalendarioPlazos calendario) {
        return switch (duracion.unidad()) {
            case DIAS_NATURALES -> desde.plusDays(duracion.cantidad());
            case MESES -> desde.plusMonths(duracion.cantidad());
            case ANIOS -> desde.plusYears(duracion.cantidad());
            case DIAS_HABILES -> moverHabiles(desde, duracion.cantidad(), 1, calendario);
        };
    }

    /**
     * {@code fecha} menos la duración: cuándo avisar o desde cuándo se puede presentar. Son fechas de
     * referencia, no plazos que venzan, y no se mueven aunque caigan en inhábil.
     */
    public static LocalDate restar(LocalDate fecha, Duracion duracion, CalendarioPlazos calendario) {
        return switch (duracion.unidad()) {
            case DIAS_NATURALES -> fecha.minusDays(duracion.cantidad());
            case MESES -> fecha.minusMonths(duracion.cantidad());
            case ANIOS -> fecha.minusYears(duracion.cantidad());
            case DIAS_HABILES -> moverHabiles(fecha, duracion.cantidad(), -1, calendario);
        };
    }

    public static LocalDate primerHabilDesde(LocalDate fecha, CalendarioPlazos calendario) {
        LocalDate dia = fecha;
        while (!calendario.esHabil(dia)) {
            dia = dia.plusDays(1);
        }
        return dia;
    }

    private static LocalDate moverHabiles(LocalDate desde, int cantidad, int sentido, CalendarioPlazos calendario) {
        LocalDate dia = desde;
        int contados = 0;
        while (contados < cantidad) {
            dia = dia.plusDays(sentido);
            if (calendario.esHabil(dia)) {
                contados++;
            }
        }
        return dia;
    }

    /**
     * @param sinProrroga          el día en que acabaría sin aplicar el art. 30.5
     * @param fecha                el último día para presentar
     * @param calendarioConfirmado {@code false} si ese año aún no tiene su calendario oficial cargado
     */
    public record Vencimiento(LocalDate sinProrroga, LocalDate fecha, boolean calendarioConfirmado) {

        public boolean prorrogado() {
            return !fecha.equals(sinProrroga);
        }
    }
}
