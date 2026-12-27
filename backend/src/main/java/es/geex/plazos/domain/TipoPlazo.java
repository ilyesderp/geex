package es.geex.plazos.domain;

/** Clases de fechas críticas del listado de Plazos. Las de expedientes llegan en la fase 2. */
public enum TipoPlazo {
    RENOVACION_RESIDENCIA("Renovación de residencia"),
    NACIONALIDAD("Nacionalidad");

    private final String etiqueta;

    TipoPlazo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
