package es.geex.contactos.domain;

/**
 * Códigos de las listas desplegables de los que dependen reglas de la ficha. Son valores predefinidos
 * ("sistema"): el despacho puede renombrarlos, pero no borrarlos, así que el código no cambia.
 */
public final class Codigos {

    public static final String PERSONA_FISICA = "FISICA";
    public static final String PERSONA_JURIDICA = "JURIDICA";

    public static final String CLIENTE_VINCULADO = "VINCULADO";

    public static final String DOCUMENTO_DNI = "DNI";
    public static final String DOCUMENTO_NIE = "NIE";
    public static final String DOCUMENTO_PASAPORTE = "PASAPORTE";
    public static final String DOCUMENTO_NIF = "NIF";

    /** "La dirección que por defecto siempre debe de cargarse a la hora de tratar el cliente es la de empadronamiento" (pág. 10). */
    public static final String DIRECCION_EMPADRONAMIENTO = "EMPADRONAMIENTO";

    public static final String PARENTESCO_OTROS = "OTROS_FAMILIARES";

    private Codigos() {
    }
}
