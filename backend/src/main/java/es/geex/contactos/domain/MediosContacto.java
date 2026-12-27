package es.geex.contactos.domain;

import es.geex.compartido.domain.ReglaNegocioException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Medios de contacto: "tantas direcciones, teléfonos, mails como queramos, con un campo de observaciones
 * para hacer cualquier aclaración sobre ese medio de contacto" (pág. 10).
 */
public record MediosContacto(List<Telefono> telefonos, List<Email> emails, List<Direccion> direcciones) {

    public static final int MAXIMO_POR_TIPO = 10;
    private static final int LONGITUD_OBSERVACIONES = 200;

    public MediosContacto {
        telefonos = List.copyOf(telefonos == null ? List.of() : telefonos);
        emails = List.copyOf(emails == null ? List.of() : emails);
        direcciones = List.copyOf(direcciones == null ? List.of() : direcciones);
        if (telefonos.size() > MAXIMO_POR_TIPO || emails.size() > MAXIMO_POR_TIPO
                || direcciones.size() > MAXIMO_POR_TIPO) {
            throw new ReglaNegocioException("DEMASIADOS_MEDIOS",
                    "Como máximo " + MAXIMO_POR_TIPO + " teléfonos, correos y direcciones por contacto");
        }
    }

    public static MediosContacto vacios() {
        return new MediosContacto(List.of(), List.of(), List.of());
    }

    /** La de empadronamiento si la hay; si no, la primera. */
    public Optional<Direccion> direccionPredeterminada() {
        return direcciones.stream().filter(d -> Codigos.DIRECCION_EMPADRONAMIENTO.equals(d.tipo())).findFirst()
                .or(() -> direcciones.stream().findFirst());
    }

    public record Telefono(String numero, String observaciones) {

        private static final Pattern FORMATO = Pattern.compile("\\+?[0-9 ()./-]{6,30}");

        public Telefono {
            numero = numero == null ? "" : numero.strip();
            if (!FORMATO.matcher(numero).matches() || soloCifras(numero).length() < 6) {
                throw new ReglaNegocioException("TELEFONO_NO_VALIDO",
                        "El teléfono «" + numero + "» no es válido: escribe solo cifras (y el prefijo con +)");
            }
            observaciones = limpiarObservaciones(observaciones);
        }

        /** Las cifras (con el + inicial), para buscar sin depender de espacios ni guiones. */
        public String cifras() {
            return (numero.startsWith("+") ? "+" : "") + soloCifras(numero);
        }
    }

    public record Email(String direccion, String observaciones) {

        // Comprobación práctica (la RFC 5322 completa admite casos que nadie usa)
        private static final Pattern FORMATO = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}");

        public Email {
            direccion = direccion == null ? "" : direccion.strip().toLowerCase(Locale.ROOT);
            if (direccion.length() > 254 || !FORMATO.matcher(direccion).matches()) {
                throw new ReglaNegocioException("EMAIL_NO_VALIDO", "El correo «" + direccion + "» no es válido");
            }
            observaciones = limpiarObservaciones(observaciones);
        }
    }

    /**
     * @param tipo código de la lista "Tipo de dirección" (empadronamiento, notificación…)
     */
    public record Direccion(String tipo, String via, String codigoPostal, String municipio, String provincia,
                            String pais, String observaciones) {

        public Direccion {
            if (tipo == null || tipo.isBlank()) {
                throw new ReglaNegocioException("TIPO_DIRECCION_OBLIGATORIO", "Indica el tipo de cada dirección");
            }
            via = texto(via, 200);
            if (via == null) {
                throw new ReglaNegocioException("DIRECCION_OBLIGATORIA", "Escribe la dirección (calle, número, piso…)");
            }
            codigoPostal = texto(codigoPostal, 10);
            municipio = texto(municipio, 100);
            provincia = texto(provincia, 100);
            pais = texto(pais, 60);
            observaciones = limpiarObservaciones(observaciones);
        }

        public String enUnaLinea() {
            StringBuilder linea = new StringBuilder(via);
            if (codigoPostal != null || municipio != null) {
                linea.append(", ").append(String.join(" ",
                        Stream.of(codigoPostal, municipio).filter(Objects::nonNull).toList()));
            }
            if (provincia != null && !provincia.equalsIgnoreCase(municipio)) {
                linea.append(" (").append(provincia).append(')');
            }
            return linea.toString();
        }
    }

    private static String soloCifras(String texto) {
        return texto.replaceAll("\\D", "");
    }

    private static String limpiarObservaciones(String texto) {
        return texto(texto, LONGITUD_OBSERVACIONES);
    }

    static String texto(String valor, int maximo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpio = valor.strip();
        if (limpio.length() > maximo) {
            throw new ReglaNegocioException("TEXTO_DEMASIADO_LARGO",
                    "«" + limpio.substring(0, 20) + "…» supera los " + maximo + " caracteres");
        }
        return limpio;
    }
}
