package es.geex.compartido.application;

import es.geex.compartido.domain.ClaveArchivo;
import es.geex.compartido.domain.TipoArchivo;
import java.io.InputStream;
import java.util.Optional;

/**
 * Puerto de salida del almacén privado de archivos (documentos de identidad, escaneos, PDF firmados…).
 *
 * <p>Los archivos nunca se publican: solo se leen a través de la API, después de comprobar los
 * permisos en el caso de uso. La implementación rechaza cualquier clave de otro despacho que no sea el
 * de la sesión.
 */
public interface AlmacenArchivos {

    /** Guarda el contenido (ya validado: tipo y tamaño) en la clave indicada. */
    void guardar(ClaveArchivo clave, byte[] contenido, TipoArchivo tipo);

    /** Contenido del archivo, o vacío si no existe. Quien lo recibe debe cerrar el flujo. */
    Optional<Contenido> leer(ClaveArchivo clave);

    /** Borra el archivo; no hace nada si ya no existe. */
    void eliminar(ClaveArchivo clave);

    record Contenido(InputStream datos, long tamano, TipoArchivo tipo) {
    }
}
