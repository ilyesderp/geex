package es.geex.contactos.domain;

import es.geex.compartido.domain.ReglaNegocioException;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Documento de identidad de un contacto (DOI): tipo y número, normalizado (mayúsculas, sin espacios,
 * puntos ni guiones) y comprobado según el tipo.
 *
 * <ul>
 *   <li>DNI: 8 cifras y letra de control (resto de dividir entre 23).</li>
 *   <li>NIE: X, Y o Z, 7 cifras y letra de control (la inicial cuenta como 0, 1 o 2).</li>
 *   <li>NIF de empresa: letra, 7 cifras y dígito o letra de control. También se admite el NIF de una
 *       persona física (con formato de DNI o NIE).</li>
 *   <li>Pasaporte y tipos añadidos por el despacho: de 5 a 20 letras o cifras.</li>
 * </ul>
 */
public record DocumentoIdentidad(String tipo, String numero) {

    private static final String LETRAS_DNI = "TRWAGMYFPDXBNJZSQVHLCKE";
    private static final String LETRAS_CONTROL_EMPRESA = "JABCDEFGHI";
    private static final Pattern DNI = Pattern.compile("\\d{8}[A-Z]");
    private static final Pattern NIE = Pattern.compile("[XYZ]\\d{7}[A-Z]");
    private static final Pattern EMPRESA = Pattern.compile("[ABCDEFGHJNPQRSUVW]\\d{7}[0-9A-J]");
    private static final Pattern GENERICO = Pattern.compile("[A-Z0-9]{5,20}");

    public DocumentoIdentidad {
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(numero);
    }

    /** Documento vacío si no hay número; si lo hay, el tipo es obligatorio y el número debe ser válido. */
    public static DocumentoIdentidad crear(String tipo, String numero) {
        String limpio = normalizar(numero);
        if (limpio.isEmpty()) {
            return null;
        }
        if (tipo == null || tipo.isBlank()) {
            throw new ReglaNegocioException("TIPO_DOCUMENTO_OBLIGATORIO", "Indica el tipo de documento (DNI, NIE, pasaporte…)");
        }
        boolean valido = switch (tipo) {
            case Codigos.DOCUMENTO_DNI -> dniValido(limpio);
            case Codigos.DOCUMENTO_NIE -> nieValido(limpio);
            case Codigos.DOCUMENTO_NIF -> dniValido(limpio) || nieValido(limpio) || nifEmpresaValido(limpio);
            default -> GENERICO.matcher(limpio).matches();
        };
        if (!valido) {
            throw new ReglaNegocioException("DOCUMENTO_NO_VALIDO", switch (tipo) {
                case Codigos.DOCUMENTO_DNI -> "El DNI no es válido: deben ser 8 cifras y la letra correcta";
                case Codigos.DOCUMENTO_NIE -> "El NIE no es válido: X, Y o Z, 7 cifras y la letra correcta";
                case Codigos.DOCUMENTO_NIF -> "El NIF no es válido: revisa la letra y las cifras";
                default -> "El número de documento debe tener entre 5 y 20 letras o cifras";
            });
        }
        return new DocumentoIdentidad(tipo, limpio);
    }

    public static String normalizar(String numero) {
        return numero == null ? "" : numero.toUpperCase(Locale.ROOT).replaceAll("[\\s.\\-]", "");
    }

    static boolean dniValido(String numero) {
        return DNI.matcher(numero).matches()
                && LETRAS_DNI.charAt(Integer.parseInt(numero.substring(0, 8)) % 23) == numero.charAt(8);
    }

    static boolean nieValido(String numero) {
        if (!NIE.matcher(numero).matches()) {
            return false;
        }
        String cifras = "XYZ".indexOf(numero.charAt(0)) + numero.substring(1, 8);
        return LETRAS_DNI.charAt(Integer.parseInt(cifras) % 23) == numero.charAt(8);
    }

    static boolean nifEmpresaValido(String numero) {
        if (!EMPRESA.matcher(numero).matches()) {
            return false;
        }
        int suma = 0;
        for (int i = 1; i <= 7; i++) {
            int cifra = numero.charAt(i) - '0';
            if (i % 2 == 1) {
                // Posiciones impares: se dobla la cifra y se suman sus dígitos
                int doble = cifra * 2;
                suma += doble / 10 + doble % 10;
            } else {
                suma += cifra;
            }
        }
        int control = (10 - suma % 10) % 10;
        char esperado = numero.charAt(8);
        return esperado == (char) ('0' + control) || esperado == LETRAS_CONTROL_EMPRESA.charAt(control);
    }
}
