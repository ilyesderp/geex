package es.geex.compartido.adapter.archivos;

import es.geex.compartido.adapter.contexto.ContextoEjecucion;
import es.geex.compartido.application.AlmacenArchivos;
import es.geex.compartido.domain.ClaveArchivo;
import es.geex.compartido.domain.TipoArchivo;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;

/**
 * Almacén de archivos sobre cualquier servicio compatible con S3.
 *
 * <p>Defensa en profundidad, como Row Level Security en la base de datos: cada operación comprueba que
 * la clave pertenece al despacho de la sesión, aunque el caso de uso ya lo haya hecho.
 */
class AlmacenS3 implements AlmacenArchivos {

    private static final Logger log = LoggerFactory.getLogger(AlmacenS3.class);

    private final S3Client s3;
    private final String bucket;

    AlmacenS3(S3Client s3, String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public void guardar(ClaveArchivo clave, byte[] contenido, TipoArchivo tipo) {
        comprobarDespacho(clave);
        try {
            subir(clave, contenido, tipo);
        } catch (NoSuchBucketException e) {
            // El almacén se arrancó después que la aplicación o se ha vaciado: se crea y se reintenta
            crearBucketSiFalta();
            subir(clave, contenido, tipo);
        }
    }

    @Override
    public Optional<Contenido> leer(ClaveArchivo clave) {
        comprobarDespacho(clave);
        try {
            ResponseInputStream<GetObjectResponse> respuesta = s3.getObject(b -> b.bucket(bucket).key(clave.valor()));
            TipoArchivo tipo = TipoArchivo.porTipoMime(respuesta.response().contentType())
                    .orElseThrow(() -> new IllegalStateException("Tipo desconocido en el almacén: " + clave.valor()));
            return Optional.of(new Contenido(respuesta, respuesta.response().contentLength(), tipo));
        } catch (NoSuchKeyException | NoSuchBucketException e) {
            return Optional.empty();
        }
    }

    @Override
    public void eliminar(ClaveArchivo clave) {
        comprobarDespacho(clave);
        try {
            s3.deleteObject(b -> b.bucket(bucket).key(clave.valor()));
        } catch (NoSuchBucketException e) {
            // Nada que borrar
        }
    }

    /** Crea el bucket al arrancar; si el almacén aún no responde, la aplicación arranca igualmente. */
    @EventListener(ApplicationReadyEvent.class)
    void crearBucketAlArrancar() {
        try {
            crearBucketSiFalta();
        } catch (RuntimeException e) {
            log.warn("El almacén de archivos no está disponible ({}); se reintentará al subir el primer archivo",
                    e.getMessage());
        }
    }

    private void subir(ClaveArchivo clave, byte[] contenido, TipoArchivo tipo) {
        // Cifrado en reposo en el servidor (SSE-S3): lo admiten tanto SeaweedFS como Amazon S3
        s3.putObject(b -> b.bucket(bucket).key(clave.valor()).contentType(tipo.tipoMime())
                        .contentLength((long) contenido.length).serverSideEncryption(ServerSideEncryption.AES256),
                RequestBody.fromBytes(contenido));
    }

    private void crearBucketSiFalta() {
        try {
            s3.headBucket(b -> b.bucket(bucket));
        } catch (NoSuchBucketException e) {
            try {
                s3.createBucket(b -> b.bucket(bucket));
                log.info("Creado el bucket de archivos {}", bucket);
            } catch (BucketAlreadyOwnedByYouException yaExiste) {
                // Otra instancia lo ha creado a la vez
            }
        } catch (S3Exception e) {
            if (e.statusCode() != 404) {
                throw e;
            }
            s3.createBucket(b -> b.bucket(bucket));
        }
    }

    private static void comprobarDespacho(ClaveArchivo clave) {
        var datos = ContextoEjecucion.actual()
                .orElseThrow(() -> new IllegalStateException("Acceso al almacén sin contexto de ejecución"));
        if (!datos.sistema() && (datos.despachoId() == null || !clave.perteneceA(datos.despachoId()))) {
            throw new IllegalStateException("Acceso a un archivo de otro despacho: " + clave.valor());
        }
    }
}
