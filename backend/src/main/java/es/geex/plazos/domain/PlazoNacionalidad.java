package es.geex.plazos.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * @param aviso   cuándo avisar al cliente para preparar el expediente
 * @param posible primer día en que puede pedir la nacionalidad por residencia
 */
public record PlazoNacionalidad(LocalDate aviso, LocalDate posible) {

    public EstadoNacionalidad estado(LocalDate hoy) {
        if (hoy.isBefore(aviso)) {
            return EstadoNacionalidad.PROXIMA;
        }
        return hoy.isBefore(posible) ? EstadoNacionalidad.AVISAR : EstadoNacionalidad.PUEDE_SOLICITARLA;
    }

    /** Días hasta el siguiente hito, o {@code null} si ya puede solicitarla. */
    public Long diasHastaSiguienteHito(LocalDate hoy) {
        return switch (estado(hoy)) {
            case PROXIMA -> ChronoUnit.DAYS.between(hoy, aviso);
            case AVISAR -> ChronoUnit.DAYS.between(hoy, posible);
            case PUEDE_SOLICITARLA -> null;
        };
    }
}
