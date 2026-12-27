package es.geex.compartido.domain;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Archivo recibido de un usuario, ya validado: no vacío, dentro del tamaño máximo y de un tipo admitido
 * según su contenido real.
 *
 * @param nombre nombre original saneado (solo para mostrarlo y para la descarga, nunca como ruta)
 */
public record ArchivoSubido(String nombre, byte[] contenido, TipoArchivo tipo) {

    private static final int LONGITUD_MAXIMA_NOMBRE = 150;

    public static ArchivoSubido validar(String nombreOriginal, byte[] contenido, long tamanoMaximo,
                                        Set<TipoArchivo> admitidos) {
        if (contenido == null || contenido.length == 0) {
            throw new ReglaNegocioException("ARCHIVO_VACIO", "El archivo está vacío");
        }
        if (contenido.length > tamanoMaximo) {
            throw new ReglaNegocioException("ARCHIVO_DEMASIADO_GRANDE",
                    "El archivo supera el tamaño máximo de " + megas(tamanoMaximo) + " MB");
        }
        byte[] inicio = Arrays.copyOf(contenido, Math.min(contenido.length, TipoArchivo.BYTES_FIRMA));
        TipoArchivo tipo = TipoArchivo.detectar(inicio)
                .filter(admitidos::contains)
                .orElseThrow(() -> new ReglaNegocioException("TIPO_ARCHIVO_NO_ADMITIDO",
                        "Tipo de archivo no admitido. Formatos válidos: " + admitidos.stream()
                                .map(t -> t.extension().toUpperCase()).sorted().collect(Collectors.joining(", "))));
        return new ArchivoSubido(sanear(nombreOriginal, tipo), contenido, tipo);
    }

    /**
     * Deja solo letras, números, espacios y {@code . _ - ( )}; sin rutas ni caracteres de control. Si no
     * queda nada útil, usa "archivo" con la extensión del tipo real.
     */
    static String sanear(String nombre, TipoArchivo tipo) {
        String base = nombre == null ? "" : nombre;
        int barra = Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\'));
        base = Normalizer.normalize(base.substring(barra + 1), Normalizer.Form.NFC)
                .replaceAll("[^\\p{L}\\p{N} ._()-]", "_")
                .replaceAll("_+", "_")
                .strip();
        if (base.isEmpty() || base.chars().allMatch(c -> c == '.' || c == '_')) {
            base = "archivo." + tipo.extension();
        }
        if (base.length() > LONGITUD_MAXIMA_NOMBRE) {
            base = base.substring(base.length() - LONGITUD_MAXIMA_NOMBRE);
        }
        return base;
    }

    private static long megas(long bytes) {
        return bytes / (1024 * 1024);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ArchivoSubido(String n, byte[] c, TipoArchivo t)
                && nombre.equals(n) && tipo == t && Arrays.equals(contenido, c);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * nombre.hashCode() + Arrays.hashCode(contenido)) + tipo.hashCode();
    }

    @Override
    public String toString() {
        return "ArchivoSubido[" + nombre + ", " + contenido.length + " bytes, " + tipo + "]";
    }
}
