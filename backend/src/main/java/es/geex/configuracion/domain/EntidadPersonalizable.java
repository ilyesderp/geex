package es.geex.configuracion.domain;

/** Fichas a las que un despacho puede añadir campos propios. Los expedientes se añadirán en la fase 2. */
public enum EntidadPersonalizable {
    CONTACTO("Contactos");

    private final String nombre;

    EntidadPersonalizable(String nombre) {
        this.nombre = nombre;
    }

    public String nombre() {
        return nombre;
    }
}
