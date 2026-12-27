package es.geex.plazos.domain;

/** Situación de la renovación de una tarjeta, en el orden en que se recorre. */
public enum EstadoRenovacion {
    PROXIMA("Próxima"),
    AVISAR("Avisar al cliente"),
    EN_PLAZO("En plazo"),
    CADUCADA_CON_SANCION("Caducada: plazo con sanción"),
    FUERA_DE_PLAZO("Fuera de plazo"),
    PRESENTADA("Presentada");

    private final String etiqueta;

    EstadoRenovacion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
