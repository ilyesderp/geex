package es.geex.contactos.domain;

import es.geex.compartido.domain.ClaveArchivo;
import es.geex.compartido.domain.TipoArchivo;
import java.time.Instant;
import java.util.Objects;

/** Archivo guardado en el almacén y asociado a la ficha (cara del documento de identidad, LOPD firmada…). */
public record ArchivoAdjunto(ClaveArchivo clave, String nombre, TipoArchivo tipo, long tamano, Instant subidoEn) {

    public ArchivoAdjunto {
        Objects.requireNonNull(clave);
        Objects.requireNonNull(nombre);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(subidoEn);
    }
}
