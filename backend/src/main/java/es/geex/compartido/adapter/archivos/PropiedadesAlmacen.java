package es.geex.compartido.adapter.archivos;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Almacén de archivos compatible con S3 ({@code geex.almacen.*}). En local, SeaweedFS en Docker; en AWS,
 * Amazon S3 (sin {@code endpoint}, con las credenciales del rol de la instancia).
 *
 * @param endpoint      URL del servicio S3; vacío para Amazon S3
 * @param claveAcceso   identificador de la clave de acceso; vacío para usar las credenciales del entorno (AWS)
 * @param claveSecreta  clave secreta. Solo por variable de entorno, nunca en el repositorio.
 * @param tamanoMaximo  tamaño máximo de cada archivo subido
 */
@ConfigurationProperties("geex.almacen")
public record PropiedadesAlmacen(
        String endpoint,
        @DefaultValue("eu-south-2") String region,
        @DefaultValue("geex-archivos") String bucket,
        String claveAcceso,
        String claveSecreta,
        @DefaultValue("10MB") DataSize tamanoMaximo) {
}
