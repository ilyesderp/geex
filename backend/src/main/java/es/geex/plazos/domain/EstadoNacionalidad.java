package es.geex.plazos.domain;

public enum EstadoNacionalidad {
    PROXIMA("Próxima"),
    AVISAR("Avisar al cliente"),
    PUEDE_SOLICITARLA("Puede solicitarla");

    private final String etiqueta;

    EstadoNacionalidad(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
