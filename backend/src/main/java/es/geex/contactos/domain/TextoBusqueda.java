package es.geex.contactos.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Texto con el que se busca: sin tildes ni mayúsculas, como escribe la gente ("garcia" encuentra
 * "García"). Se aplica igual al texto guardado y a lo que se escribe en el buscador.
 */
public final class TextoBusqueda {

    private TextoBusqueda() {
    }

    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .strip();
    }
}
