package es.geex.compartido.domain;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Ubicación de un archivo en el almacén: {@code despachos/<despacho>/<categoria>/<uuid>}.
 *
 * <p>La genera siempre el servidor (nunca sale de datos de la petición) y empieza por el despacho dueño
 * del archivo, de modo que el almacén puede comprobar en cada lectura que pertenece al despacho de la
 * sesión, igual que Row Level Security en la base de datos.
 */
public record ClaveArchivo(String valor) {

    private static final Pattern CATEGORIA = Pattern.compile("[a-z][a-z0-9-]{1,39}");
    private static final Pattern FORMATO = Pattern.compile(
            "despachos/[0-9a-f-]{36}/[a-z][a-z0-9-]{1,39}/[0-9a-f-]{36}");

    public ClaveArchivo {
        Objects.requireNonNull(valor);
        if (!FORMATO.matcher(valor).matches()) {
            throw new IllegalArgumentException("Clave de archivo no válida");
        }
    }

    /** Nueva clave única para un archivo del despacho, dentro de una categoría (p. ej. {@code contactos}). */
    public static ClaveArchivo nueva(DespachoId despacho, String categoria) {
        if (categoria == null || !CATEGORIA.matcher(categoria).matches()) {
            throw new IllegalArgumentException("Categoría de archivo no válida: " + categoria);
        }
        return new ClaveArchivo("despachos/" + despacho.valor() + "/" + categoria + "/" + UUID.randomUUID());
    }

    public DespachoId despacho() {
        return new DespachoId(UUID.fromString(valor.substring("despachos/".length(), "despachos/".length() + 36)));
    }

    public boolean perteneceA(DespachoId despacho) {
        return despacho().equals(despacho);
    }
}
