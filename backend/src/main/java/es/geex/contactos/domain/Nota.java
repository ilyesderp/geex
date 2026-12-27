package es.geex.contactos.domain;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Nota sobre un contacto: "al apuntar cada nota se grabe automáticamente la fecha de registro […] y el
 * usuario que lo ha registrado" (pág. 13). No se editan; quien la escribió (o el titular) puede borrarla.
 */
public record Nota(UUID id, DespachoId despachoId, UUID contactoId, String texto, UsuarioId autorId,
                   Instant creadaEn) {

    public static final int LONGITUD_MAXIMA = 4000;

    public Nota {
        Objects.requireNonNull(id);
        Objects.requireNonNull(despachoId);
        Objects.requireNonNull(contactoId);
        Objects.requireNonNull(autorId);
        Objects.requireNonNull(creadaEn);
        if (texto == null || texto.isBlank()) {
            throw new ReglaNegocioException("NOTA_VACIA", "Escribe el texto de la nota");
        }
        texto = texto.strip();
        if (texto.length() > LONGITUD_MAXIMA) {
            throw new ReglaNegocioException("NOTA_DEMASIADO_LARGA",
                    "Una nota puede tener como máximo " + LONGITUD_MAXIMA + " caracteres");
        }
    }

    public static Nota nueva(DespachoId despacho, UUID contacto, String texto, UsuarioId autor, Instant ahora) {
        return new Nota(UUID.randomUUID(), despacho, contacto, texto, autor, ahora);
    }
}
