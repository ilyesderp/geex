package es.geex.contactos.domain;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Vínculo entre un cliente y un familiar "que es quien le otorga el derecho de residencia" (pág. 12),
 * con el parentesco a efectos de extranjería, obligatorio. Para «Otros familiares» se escribe cuál.
 *
 * @param contactoId  el cliente desde cuya ficha se creó el vínculo
 * @param vinculadoId el familiar
 */
public record Vinculo(UUID id, DespachoId despachoId, UUID contactoId, UUID vinculadoId, String parentesco,
                      String detalle, Instant creadoEn, UsuarioId creadoPor) {

    public Vinculo {
        Objects.requireNonNull(id);
        Objects.requireNonNull(despachoId);
        Objects.requireNonNull(contactoId);
        Objects.requireNonNull(vinculadoId);
        Objects.requireNonNull(creadoEn);
        if (contactoId.equals(vinculadoId)) {
            throw new ReglaNegocioException("VINCULO_CONSIGO_MISMO", "Un contacto no puede estar vinculado consigo mismo");
        }
        if (parentesco == null || parentesco.isBlank()) {
            throw new ReglaNegocioException("PARENTESCO_OBLIGATORIO", "El parentesco es obligatorio");
        }
        detalle = MediosContacto.texto(detalle, 150);
        if (Codigos.PARENTESCO_OTROS.equals(parentesco) && detalle == null) {
            throw new ReglaNegocioException("DETALLE_PARENTESCO_OBLIGATORIO",
                    "Escribe de qué familiar se trata (p. ej. «hermano», «sobrina»)");
        }
    }

    public static Vinculo nuevo(DespachoId despacho, UUID contacto, UUID vinculado, String parentesco, String detalle,
                                UsuarioId autor, Instant ahora) {
        return new Vinculo(UUID.randomUUID(), despacho, contacto, vinculado, parentesco, detalle, ahora, autor);
    }

    /** El otro extremo visto desde una ficha. */
    public UUID otroExtremo(UUID desde) {
        return contactoId.equals(desde) ? vinculadoId : contactoId;
    }
}
