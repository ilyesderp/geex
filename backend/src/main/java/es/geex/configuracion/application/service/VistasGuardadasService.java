package es.geex.configuracion.application.service;

import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.domain.NoEncontradoException;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.configuracion.application.port.in.VistasGuardadasUseCase;
import es.geex.configuracion.application.port.out.VistaGuardadaRepository;
import es.geex.configuracion.domain.ListaConVistas;
import es.geex.configuracion.domain.VistaGuardada;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Vistas guardadas de cada usuario. No requieren permisos propios: son preferencias personales y solo
 * deciden cómo se presentan datos que el usuario ya puede ver.
 */
public class VistasGuardadasService implements VistasGuardadasUseCase {

    private final VistaGuardadaRepository vistas;
    private final ContextoUsuario contexto;
    private final Clock reloj;

    public VistasGuardadasService(VistaGuardadaRepository vistas, ContextoUsuario contexto, Clock reloj) {
        this.vistas = vistas;
        this.contexto = contexto;
        this.reloj = reloj;
    }

    @Override
    public List<VistaVista> listarVistas(ListaConVistas lista) {
        return propias(lista).stream()
                .sorted(Comparator.comparing(VistaGuardada::nombre, String.CASE_INSENSITIVE_ORDER))
                .map(VistasGuardadasService::aVista)
                .toList();
    }

    @Override
    public VistaVista crearVista(ListaConVistas lista, String nombre, String configuracion, boolean predeterminada) {
        List<VistaGuardada> existentes = propias(lista);
        if (existentes.size() >= VistaGuardada.MAXIMO_POR_LISTA) {
            throw new ReglaNegocioException("DEMASIADAS_VISTAS",
                    "Puedes guardar como máximo " + VistaGuardada.MAXIMO_POR_LISTA + " vistas por listado");
        }
        VistaGuardada vista = VistaGuardada.nueva(contexto.despachoId(), contexto.usuarioId(), lista, nombre,
                configuracion, predeterminada, reloj.instant());
        comprobarNombreLibre(existentes, vista);
        if (predeterminada) {
            quitarPredeterminada(existentes, null);
        }
        vistas.guardar(vista);
        return aVista(vista);
    }

    @Override
    public VistaVista modificarVista(ListaConVistas lista, UUID id, String nombre, String configuracion,
                                     boolean predeterminada) {
        List<VistaGuardada> existentes = propias(lista);
        VistaGuardada vista = existentes.stream().filter(v -> v.id().equals(id)).findFirst()
                .orElseThrow(() -> new NoEncontradoException("VISTA_NO_ENCONTRADA", "Vista no encontrada"));
        vista.modificar(nombre, configuracion, predeterminada);
        comprobarNombreLibre(existentes, vista);
        if (predeterminada) {
            quitarPredeterminada(existentes, id);
        }
        vistas.guardar(vista);
        return aVista(vista);
    }

    @Override
    public void eliminarVista(ListaConVistas lista, UUID id) {
        boolean propia = propias(lista).stream().anyMatch(v -> v.id().equals(id));
        if (!propia) {
            throw new NoEncontradoException("VISTA_NO_ENCONTRADA", "Vista no encontrada");
        }
        vistas.eliminar(id);
    }

    private List<VistaGuardada> propias(ListaConVistas lista) {
        return vistas.listar(contexto.despachoId(), contexto.usuarioId(), lista);
    }

    private void quitarPredeterminada(List<VistaGuardada> existentes, UUID excepto) {
        existentes.stream()
                .filter(v -> v.predeterminada() && !v.id().equals(excepto))
                .forEach(v -> {
                    v.dejarDeSerPredeterminada();
                    vistas.guardar(v);
                });
    }

    private static void comprobarNombreLibre(List<VistaGuardada> existentes, VistaGuardada vista) {
        if (existentes.stream().anyMatch(v -> !v.id().equals(vista.id()) && v.mismoNombre(vista.nombre()))) {
            throw new ReglaNegocioException("VISTA_DUPLICADA", "Ya tienes una vista con ese nombre");
        }
    }

    private static VistaVista aVista(VistaGuardada v) {
        return new VistaVista(v.id(), v.nombre(), v.configuracion(), v.predeterminada());
    }
}
