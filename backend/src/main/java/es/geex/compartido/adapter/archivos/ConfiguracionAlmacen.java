package es.geex.compartido.adapter.archivos;

import es.geex.compartido.application.AlmacenArchivos;
import java.net.URI;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropiedadesAlmacen.class)
class ConfiguracionAlmacen {

    @Bean(destroyMethod = "close")
    S3Client clienteS3(PropiedadesAlmacen propiedades) {
        var builder = S3Client.builder()
                .region(Region.of(propiedades.region()))
                .httpClient(UrlConnectionHttpClient.create());
        if (StringUtils.hasText(propiedades.claveAcceso())) {
            builder.credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(propiedades.claveAcceso(), propiedades.claveSecreta())));
        } else {
            // En AWS: credenciales del rol de la instancia o de la tarea, sin claves guardadas
            builder.credentialsProvider(DefaultCredentialsProvider.builder().build());
        }
        if (StringUtils.hasText(propiedades.endpoint())) {
            // Servicios compatibles (SeaweedFS): dirección propia y rutas del tipo /bucket/clave
            builder.endpointOverride(URI.create(propiedades.endpoint()))
                    .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                    // Desde la versión 2.30 el SDK añade sumas de comprobación propias de Amazon S3 a cada subida;
                    // los servicios compatibles no siempre las interpretan bien (SeaweedFS respondía a veces
                    // «Content-Md5 not valid»). Solo se envían cuando la operación las exige.
                    .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                    .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        }
        return builder.build();
    }

    @Bean
    AlmacenArchivos almacenArchivos(S3Client s3, PropiedadesAlmacen propiedades) {
        return new AlmacenS3(s3, propiedades.bucket());
    }
}
