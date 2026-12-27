package es.geex.plazos.domain;

import es.geex.compartido.domain.ReglaNegocioException;
import java.util.Objects;

/** Una cantidad de días, meses o años. */
public record Duracion(int cantidad, UnidadPlazo unidad) {

    public Duracion {
        Objects.requireNonNull(unidad);
        int maximo = switch (unidad) {
            case DIAS_HABILES, DIAS_NATURALES -> 3650;
            case MESES -> 120;
            case ANIOS -> 20;
        };
        if (cantidad < 0 || cantidad > maximo) {
            throw new ReglaNegocioException("DURACION_NO_VALIDA",
                    "La duración debe estar entre 0 y " + maximo + " " + unidad.nombre(maximo));
        }
    }

    public static Duracion dias(int cantidad) {
        return new Duracion(cantidad, UnidadPlazo.DIAS_NATURALES);
    }

    public static Duracion habiles(int cantidad) {
        return new Duracion(cantidad, UnidadPlazo.DIAS_HABILES);
    }

    public static Duracion meses(int cantidad) {
        return new Duracion(cantidad, UnidadPlazo.MESES);
    }

    public static Duracion anios(int cantidad) {
        return new Duracion(cantidad, UnidadPlazo.ANIOS);
    }

    /** «3 meses», «90 días naturales». */
    public String descripcion() {
        return cantidad + " " + unidad.nombre(cantidad);
    }
}
