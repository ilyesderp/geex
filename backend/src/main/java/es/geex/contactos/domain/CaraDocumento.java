package es.geex.contactos.domain;

/** "Dos recuadros para subir el anverso y el reverso de la tarjeta de residencia del cliente o el pasaporte" (pág. 7). */
public enum CaraDocumento {
    ANVERSO("anverso"),
    REVERSO("reverso");

    private final String nombre;

    CaraDocumento(String nombre) {
        this.nombre = nombre;
    }

    public String nombre() {
        return nombre;
    }
}
