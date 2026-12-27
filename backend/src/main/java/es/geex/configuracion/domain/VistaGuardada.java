package es.geex.configuracion.domain;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Vista de un listado guardada por un usuario: qué columnas ve, con qué filtros y en qué orden.
 *
 * <p>La configuración es un documento JSON que interpreta el frontend; aquí solo se limita su tamaño.
 * Las vistas son personales: nadie más las ve ni las puede cambiar.
 */
public class VistaGuardada {

    public static final int LONGITUD_MAXIMA_NOMBRE = 60;
    public static final int TAMANO_MAXIMO_CONFIGURACION = 16 * 1024;
    public static final int MAXIMO_POR_LISTA = 20;

    private final UUID id;
    private final DespachoId despachoId;
    private final UsuarioId usuarioId;
    private final ListaConVistas lista;
    private String nombre;
    private String configuracion;
    private boolean predeterminada;
    private final Instant creadaEn;

    private VistaGuardada(UUID id, DespachoId despachoId, UsuarioId usuarioId, ListaConVistas lista, String nombre,
                          String configuracion, boolean predeterminada, Instant creadaEn) {
        this.id = Objects.requireNonNull(id);
        this.despachoId = Objects.requireNonNull(despachoId);
        this.usuarioId = Objects.requireNonNull(usuarioId);
        this.lista = Objects.requireNonNull(lista);
        this.nombre = validarNombre(nombre);
        this.configuracion = validarConfiguracion(configuracion);
        this.predeterminada = predeterminada;
        this.creadaEn = Objects.requireNonNull(creadaEn);
    }

    public static VistaGuardada nueva(DespachoId despacho, UsuarioId usuario, ListaConVistas lista, String nombre,
                                      String configuracion, boolean predeterminada, Instant ahora) {
        return new VistaGuardada(UUID.randomUUID(), despacho, usuario, lista, nombre, configuracion, predeterminada,
                ahora);
    }

    public static VistaGuardada reconstruir(UUID id, DespachoId despacho, UsuarioId usuario, ListaConVistas lista,
                                            String nombre, String configuracion, boolean predeterminada,
                                            Instant creadaEn) {
        return new VistaGuardada(id, despacho, usuario, lista, nombre, configuracion, predeterminada, creadaEn);
    }

    public void modificar(String nuevoNombre, String nuevaConfiguracion, boolean predeterminada) {
        this.nombre = validarNombre(nuevoNombre);
        this.configuracion = validarConfiguracion(nuevaConfiguracion);
        this.predeterminada = predeterminada;
    }

    public void dejarDeSerPredeterminada() {
        this.predeterminada = false;
    }

    public boolean mismoNombre(String otro) {
        return otro != null && nombre.equalsIgnoreCase(otro.strip());
    }

    private static String validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("NOMBRE_OBLIGATORIO", "Pon un nombre a la vista");
        }
        String limpio = nombre.strip();
        if (limpio.length() > LONGITUD_MAXIMA_NOMBRE) {
            throw new ReglaNegocioException("NOMBRE_LARGO",
                    "El nombre no puede superar los " + LONGITUD_MAXIMA_NOMBRE + " caracteres");
        }
        return limpio;
    }

    private static String validarConfiguracion(String configuracion) {
        if (configuracion == null || configuracion.isBlank()) {
            throw new ReglaNegocioException("CONFIGURACION_OBLIGATORIA", "La vista no tiene configuración");
        }
        if (configuracion.length() > TAMANO_MAXIMO_CONFIGURACION) {
            throw new ReglaNegocioException("CONFIGURACION_DEMASIADO_GRANDE", "La vista es demasiado grande");
        }
        return configuracion;
    }

    public UUID id() { return id; }
    public DespachoId despachoId() { return despachoId; }
    public UsuarioId usuarioId() { return usuarioId; }
    public ListaConVistas lista() { return lista; }
    public String nombre() { return nombre; }
    public String configuracion() { return configuracion; }
    public boolean predeterminada() { return predeterminada; }
    public Instant creadaEn() { return creadaEn; }
}
