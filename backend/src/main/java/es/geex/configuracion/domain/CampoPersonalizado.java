package es.geex.configuracion.domain;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.ReglaNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Campo propio que un despacho añade a una ficha (p. ej. "Número de la Seguridad Social" en Contactos).
 *
 * <p>Su {@code clave} se fija al crearlo y no cambia aunque se renombre: es con la que se guardan los
 * valores en cada ficha. El tipo tampoco cambia, para que los valores ya guardados sigan siendo válidos.
 */
public class CampoPersonalizado {

    public static final int LONGITUD_MAXIMA_ETIQUETA = 80;
    public static final int LONGITUD_MAXIMA_TEXTO = 500;
    public static final int MAXIMO_OPCIONES = 30;
    public static final int MAXIMO_POR_ENTIDAD = 40;
    private static final BigDecimal LIMITE_NUMERO = new BigDecimal("1e15");

    private final UUID id;
    private final DespachoId despachoId;
    private final EntidadPersonalizable entidad;
    private final String clave;
    private final TipoCampo tipo;
    private String etiqueta;
    private List<String> opciones;
    private int orden;
    private boolean activo;
    private final long version;

    private CampoPersonalizado(UUID id, DespachoId despachoId, EntidadPersonalizable entidad, String clave,
                               TipoCampo tipo, String etiqueta, List<String> opciones, int orden, boolean activo,
                               long version) {
        this.id = Objects.requireNonNull(id);
        this.despachoId = Objects.requireNonNull(despachoId);
        this.entidad = Objects.requireNonNull(entidad);
        this.clave = Objects.requireNonNull(clave);
        this.tipo = Objects.requireNonNull(tipo);
        this.etiqueta = validarEtiqueta(etiqueta);
        this.opciones = validarOpciones(tipo, opciones);
        this.orden = orden;
        this.activo = activo;
        this.version = version;
    }

    public static CampoPersonalizado nuevo(DespachoId despacho, EntidadPersonalizable entidad, TipoCampo tipo,
                                           String etiqueta, List<String> opciones, int orden,
                                           Set<String> clavesExistentes) {
        String base = CodigoCatalogo.desdeEtiqueta(validarEtiqueta(etiqueta)).toLowerCase(Locale.ROOT);
        base = base.length() > 50 ? base.substring(0, 50) : base;
        String clave = base;
        for (int i = 2; clavesExistentes.contains(clave); i++) {
            clave = base + "_" + i;
        }
        return new CampoPersonalizado(UUID.randomUUID(), despacho, entidad, clave, tipo, etiqueta, opciones, orden,
                true, 0);
    }

    public static CampoPersonalizado reconstruir(UUID id, DespachoId despacho, EntidadPersonalizable entidad,
                                                 String clave, TipoCampo tipo, String etiqueta, List<String> opciones,
                                                 int orden, boolean activo, long version) {
        return new CampoPersonalizado(id, despacho, entidad, clave, tipo, etiqueta, opciones, orden, activo, version);
    }

    public void modificar(String nuevaEtiqueta, List<String> nuevasOpciones, boolean activo) {
        this.etiqueta = validarEtiqueta(nuevaEtiqueta);
        this.opciones = validarOpciones(tipo, nuevasOpciones);
        this.activo = activo;
    }

    public void moverA(int posicion) {
        this.orden = posicion;
    }

    /**
     * Comprueba un valor recibido para este campo y lo devuelve en su forma canónica: texto recortado,
     * {@link BigDecimal}, fecha ISO ({@code aaaa-mm-dd}), {@link Boolean} o una de las opciones. Un valor
     * vacío devuelve {@code null} (el campo queda sin rellenar).
     */
    public Object normalizar(Object valor) {
        if (valor == null || (valor instanceof String texto && texto.isBlank())) {
            return null;
        }
        return switch (tipo) {
            case TEXTO -> {
                String texto = comoTexto(valor).strip();
                if (texto.length() > LONGITUD_MAXIMA_TEXTO) {
                    throw invalido("no puede superar los " + LONGITUD_MAXIMA_TEXTO + " caracteres");
                }
                yield texto;
            }
            case NUMERO -> {
                BigDecimal numero;
                try {
                    numero = valor instanceof Number n ? new BigDecimal(n.toString())
                            : new BigDecimal(comoTexto(valor).strip().replace(',', '.'));
                } catch (NumberFormatException e) {
                    throw invalido("debe ser un número");
                }
                BigDecimal canonico = numero.stripTrailingZeros();
                if (canonico.scale() < 0) {
                    canonico = canonico.setScale(0);
                }
                if (canonico.abs().compareTo(LIMITE_NUMERO) >= 0 || canonico.scale() > 4) {
                    throw invalido("número fuera de rango (máximo 4 decimales)");
                }
                yield canonico;
            }
            case FECHA -> {
                try {
                    LocalDate fecha = LocalDate.parse(comoTexto(valor).strip());
                    if (fecha.getYear() < 1900 || fecha.getYear() > 2200) {
                        throw invalido("fecha fuera de rango");
                    }
                    yield fecha.toString();
                } catch (DateTimeParseException e) {
                    throw invalido("debe ser una fecha (aaaa-mm-dd)");
                }
            }
            case SI_NO -> {
                if (valor instanceof Boolean b) {
                    yield b;
                }
                throw invalido("debe ser sí o no");
            }
            case LISTA -> {
                String opcion = comoTexto(valor).strip();
                if (!opciones.contains(opcion)) {
                    throw invalido("\"" + opcion + "\" no es una de las opciones");
                }
                yield opcion;
            }
        };
    }

    private String comoTexto(Object valor) {
        if (valor instanceof String texto) {
            return texto;
        }
        if (tipo == TipoCampo.NUMERO && valor instanceof Number) {
            return valor.toString();
        }
        throw invalido("tipo de dato incorrecto");
    }

    private ReglaNegocioException invalido(String motivo) {
        return new ReglaNegocioException("VALOR_CAMPO_NO_VALIDO", "«" + etiqueta + "»: " + motivo);
    }

    private static String validarEtiqueta(String etiqueta) {
        if (etiqueta == null || etiqueta.isBlank()) {
            throw new ReglaNegocioException("ETIQUETA_OBLIGATORIA", "El nombre del campo es obligatorio");
        }
        String limpia = etiqueta.strip();
        if (limpia.length() > LONGITUD_MAXIMA_ETIQUETA) {
            throw new ReglaNegocioException("ETIQUETA_LARGA",
                    "El nombre del campo no puede superar los " + LONGITUD_MAXIMA_ETIQUETA + " caracteres");
        }
        return limpia;
    }

    private static List<String> validarOpciones(TipoCampo tipo, List<String> opciones) {
        List<String> lista = opciones == null ? List.of() : opciones;
        if (tipo != TipoCampo.LISTA) {
            if (!lista.isEmpty()) {
                throw new ReglaNegocioException("OPCIONES_NO_PERMITIDAS", "Solo los campos de tipo lista tienen opciones");
            }
            return List.of();
        }
        List<String> limpias = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        for (String opcion : lista) {
            if (opcion == null || opcion.isBlank()) {
                continue;
            }
            String limpia = opcion.strip();
            if (limpia.length() > LONGITUD_MAXIMA_ETIQUETA) {
                throw new ReglaNegocioException("OPCION_LARGA",
                        "Cada opción puede tener como máximo " + LONGITUD_MAXIMA_ETIQUETA + " caracteres");
            }
            if (!vistas.add(limpia.toLowerCase(Locale.ROOT))) {
                throw new ReglaNegocioException("OPCION_DUPLICADA", "La opción «" + limpia + "» está repetida");
            }
            limpias.add(limpia);
        }
        if (limpias.isEmpty()) {
            throw new ReglaNegocioException("OPCIONES_OBLIGATORIAS", "Añade al menos una opción a la lista");
        }
        if (limpias.size() > MAXIMO_OPCIONES) {
            throw new ReglaNegocioException("DEMASIADAS_OPCIONES",
                    "Una lista puede tener como máximo " + MAXIMO_OPCIONES + " opciones");
        }
        return List.copyOf(limpias);
    }

    public UUID id() { return id; }
    public DespachoId despachoId() { return despachoId; }
    public EntidadPersonalizable entidad() { return entidad; }
    public String clave() { return clave; }
    public TipoCampo tipo() { return tipo; }
    public String etiqueta() { return etiqueta; }
    public List<String> opciones() { return opciones; }
    public int orden() { return orden; }
    public boolean activo() { return activo; }
    public long version() { return version; }
}
