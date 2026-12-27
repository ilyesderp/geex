package es.geex.configuracion.domain;

/** Tipos de dato de un campo personalizado. El tipo no se puede cambiar una vez creado el campo. */
public enum TipoCampo {
    TEXTO("Texto"),
    NUMERO("Número"),
    FECHA("Fecha"),
    SI_NO("Sí / No"),
    LISTA("Lista de opciones");

    private final String etiqueta;

    TipoCampo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
