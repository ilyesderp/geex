package es.geex.compartido.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * Tipos de archivo que GEEX acepta (documentos e imágenes escaneadas o fotografiadas).
 *
 * <p>El tipo se averigua por los primeros bytes del contenido ("firma" o número mágico), nunca por la
 * extensión ni por el tipo que declara el navegador: ambos los controla quien sube el archivo.
 */
public enum TipoArchivo {
    PDF("application/pdf", "pdf"),
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp");

    /** Bytes que hay que leer como mínimo para reconocer cualquiera de los tipos. */
    public static final int BYTES_FIRMA = 12;

    private final String tipoMime;
    private final String extension;

    TipoArchivo(String tipoMime, String extension) {
        this.tipoMime = tipoMime;
        this.extension = extension;
    }

    public String tipoMime() {
        return tipoMime;
    }

    public String extension() {
        return extension;
    }

    public boolean esImagen() {
        return this != PDF;
    }

    /** Reconoce el tipo por la firma del contenido; vacío si no es un tipo admitido. */
    public static Optional<TipoArchivo> detectar(byte[] inicio) {
        if (inicio == null) {
            return Optional.empty();
        }
        if (empiezaPor(inicio, 0, '%', 'P', 'D', 'F', '-')) {
            return Optional.of(PDF);
        }
        if (empiezaPor(inicio, 0, 0xFF, 0xD8, 0xFF)) {
            return Optional.of(JPEG);
        }
        if (empiezaPor(inicio, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of(PNG);
        }
        if (empiezaPor(inicio, 0, 'R', 'I', 'F', 'F') && empiezaPor(inicio, 8, 'W', 'E', 'B', 'P')) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    public static Optional<TipoArchivo> porTipoMime(String tipoMime) {
        return Arrays.stream(values()).filter(t -> t.tipoMime.equals(tipoMime)).findFirst();
    }

    private static boolean empiezaPor(byte[] datos, int desde, int... firma) {
        if (datos.length < desde + firma.length) {
            return false;
        }
        for (int i = 0; i < firma.length; i++) {
            if ((datos[desde + i] & 0xFF) != firma[i]) {
                return false;
            }
        }
        return true;
    }
}
