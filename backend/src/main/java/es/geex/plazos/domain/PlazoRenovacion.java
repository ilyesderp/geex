package es.geex.plazos.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Fechas de la renovación de una tarjeta.
 *
 * @param aviso                cuándo contactar al cliente
 * @param apertura             desde cuándo se puede presentar ({@code null}: mientras esté vigente)
 * @param caducidad            fin de la vigencia de la tarjeta
 * @param limiteSinProrroga    fin del plazo posterior antes de aplicar el art. 30.5 Ley 39/2015
 * @param limite               último día para presentar (con posible sanción si es posterior a la caducidad)
 * @param calendarioConfirmado {@code false} si el límite cae en un año sin calendario oficial cargado
 */
public record PlazoRenovacion(LocalDate aviso, LocalDate apertura, LocalDate caducidad, LocalDate limiteSinProrroga,
                              LocalDate limite, boolean calendarioConfirmado) {

    public EstadoRenovacion estado(LocalDate hoy, LocalDate presentadaEl) {
        if (presentadaEl != null) {
            return EstadoRenovacion.PRESENTADA;
        }
        if (hoy.isBefore(aviso) && (apertura == null || hoy.isBefore(apertura))) {
            return EstadoRenovacion.PROXIMA;
        }
        if (apertura != null && hoy.isBefore(apertura)) {
            return EstadoRenovacion.AVISAR;
        }
        if (!hoy.isAfter(caducidad)) {
            return EstadoRenovacion.EN_PLAZO;
        }
        if (!hoy.isAfter(limite)) {
            return EstadoRenovacion.CADUCADA_CON_SANCION;
        }
        return EstadoRenovacion.FUERA_DE_PLAZO;
    }

    /** La fecha del siguiente hito según el estado, o {@code null} si ya está presentada. */
    public LocalDate siguienteHito(EstadoRenovacion estado) {
        return switch (estado) {
            case PROXIMA -> apertura != null && apertura.isBefore(aviso) ? apertura : aviso;
            case AVISAR -> apertura;
            case EN_PLAZO -> caducidad;
            case CADUCADA_CON_SANCION, FUERA_DE_PLAZO -> limite;
            case PRESENTADA -> null;
        };
    }

    /** Días hasta el siguiente hito (negativos si ya pasó: fuera de plazo). */
    public Long diasHastaSiguienteHito(LocalDate hoy, EstadoRenovacion estado) {
        LocalDate hito = siguienteHito(estado);
        return hito == null ? null : ChronoUnit.DAYS.between(hoy, hito);
    }
}
