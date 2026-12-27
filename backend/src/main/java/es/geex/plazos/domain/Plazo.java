package es.geex.plazos.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Una fila del modelo de lectura de plazos: las fechas ya calculadas de un contacto y una copia de los
 * datos del contacto necesarios para listar y filtrar.
 *
 * @param claveRegla      régimen (renovación) o supuesto (nacionalidad) cuya regla se aplicó
 * @param fechaBase       caducidad de la tarjeta, o inicio de la residencia legal
 * @param vencimiento     caducidad de la tarjeta, o primer día en que puede pedir la nacionalidad
 * @param limite          último día para presentar la renovación ({@code null} en nacionalidad)
 */
public record Plazo(
        UUID id,
        UUID contactoId,
        TipoPlazo tipo,
        DatosContactoPlazo contacto,
        String claveRegla,
        String tipoResidencia,
        String siguienteTipo,
        LocalDate fechaBase,
        LocalDate aviso,
        LocalDate apertura,
        LocalDate vencimiento,
        LocalDate limiteSinProrroga,
        LocalDate limite,
        LocalDate presentadaEl,
        boolean calendarioConfirmado) {

    public Plazo {
        Objects.requireNonNull(id);
        Objects.requireNonNull(contactoId);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(contacto);
        Objects.requireNonNull(claveRegla);
        Objects.requireNonNull(fechaBase);
        Objects.requireNonNull(aviso);
        Objects.requireNonNull(vencimiento);
    }

    public static Plazo renovacion(UUID id, UUID contactoId, DatosContactoPlazo contacto, String regimen,
                                   String tipoResidencia, String siguienteTipo, PlazoRenovacion fechas,
                                   LocalDate presentadaEl) {
        return new Plazo(id, contactoId, TipoPlazo.RENOVACION_RESIDENCIA, contacto, regimen, tipoResidencia,
                siguienteTipo, fechas.caducidad(), fechas.aviso(), fechas.apertura(), fechas.caducidad(),
                fechas.limiteSinProrroga(), fechas.limite(), presentadaEl, fechas.calendarioConfirmado());
    }

    public static Plazo nacionalidad(UUID id, UUID contactoId, DatosContactoPlazo contacto, String supuesto,
                                     LocalDate inicioResidencia, PlazoNacionalidad fechas) {
        return new Plazo(id, contactoId, TipoPlazo.NACIONALIDAD, contacto, supuesto, null, null, inicioResidencia,
                fechas.aviso(), null, fechas.posible(), null, null, null, true);
    }

    public PlazoRenovacion fechasRenovacion() {
        return new PlazoRenovacion(aviso, apertura, vencimiento, limiteSinProrroga, limite, calendarioConfirmado);
    }

    public PlazoNacionalidad fechasNacionalidad() {
        return new PlazoNacionalidad(aviso, vencimiento);
    }

    /** Estado en la fecha indicada, como texto del enum correspondiente al tipo. */
    public String estado(LocalDate hoy) {
        return tipo == TipoPlazo.RENOVACION_RESIDENCIA
                ? fechasRenovacion().estado(hoy, presentadaEl).name()
                : fechasNacionalidad().estado(hoy).name();
    }

    /** Días hasta el siguiente hito ({@code null} si no queda ninguno). */
    public Long diasHastaSiguienteHito(LocalDate hoy) {
        if (tipo == TipoPlazo.NACIONALIDAD) {
            return fechasNacionalidad().diasHastaSiguienteHito(hoy);
        }
        PlazoRenovacion fechas = fechasRenovacion();
        return fechas.diasHastaSiguienteHito(hoy, fechas.estado(hoy, presentadaEl));
    }

    public LocalDate siguienteHito(LocalDate hoy) {
        if (tipo == TipoPlazo.NACIONALIDAD) {
            return fechasNacionalidad().estado(hoy) == EstadoNacionalidad.PROXIMA ? aviso
                    : fechasNacionalidad().estado(hoy) == EstadoNacionalidad.AVISAR ? vencimiento : null;
        }
        PlazoRenovacion fechas = fechasRenovacion();
        return fechas.siguienteHito(fechas.estado(hoy, presentadaEl));
    }

    /**
     * Datos del contacto copiados en el plazo.
     *
     * @param nombre «Apellidos, Nombre» (o la razón social), como se ordena
     */
    public record DatosContactoPlazo(int codigo, String nombre, String documento, UUID colaboradorId,
                                     boolean enPapelera) {

        public DatosContactoPlazo {
            Objects.requireNonNull(nombre);
        }
    }
}
