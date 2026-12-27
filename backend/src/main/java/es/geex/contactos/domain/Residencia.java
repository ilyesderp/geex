package es.geex.contactos.domain;

import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Una tarjeta o autorización de residencia del contacto: la vigente o una del histórico.
 *
 * @param tipo           código de la lista TIPO_RESIDENCIA
 * @param fechaConcesion fecha de la resolución favorable (de la inicial o de la renovación)
 * @param fechaCaducidad fin de la vigencia de la tarjeta
 * @param presentadaEl   fecha en que se presentó la renovación de esta tarjeta
 */
public record Residencia(UUID id, String tipo, LocalDate fechaConcesion, LocalDate fechaCaducidad,
                         LocalDate presentadaEl, boolean vigente, Instant creadoEn, UsuarioId creadoPor,
                         Instant actualizadoEn) {

    public Residencia {
        Objects.requireNonNull(id);
        Objects.requireNonNull(creadoEn);
        Objects.requireNonNull(actualizadoEn);
    }

    Residencia conDatos(String nuevoTipo, LocalDate concesion, LocalDate caducidad, Instant ahora) {
        return new Residencia(id, nuevoTipo, concesion, caducidad, presentadaEl, vigente, creadoEn, creadoPor, ahora);
    }

    Residencia conPresentacion(LocalDate fecha, Instant ahora) {
        return new Residencia(id, tipo, fechaConcesion, fechaCaducidad, fecha, vigente, creadoEn, creadoPor, ahora);
    }

    Residencia archivada(Instant ahora) {
        return new Residencia(id, tipo, fechaConcesion, fechaCaducidad, presentadaEl, false, creadoEn, creadoPor, ahora);
    }
}
