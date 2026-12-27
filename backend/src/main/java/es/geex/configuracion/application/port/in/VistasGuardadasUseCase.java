package es.geex.configuracion.application.port.in;

import es.geex.configuracion.domain.ListaConVistas;
import java.util.List;
import java.util.UUID;

/** Vistas personales de cada listado (columnas, filtros y orden). Cada usuario solo ve las suyas. */
public interface VistasGuardadasUseCase {

    List<VistaVista> listarVistas(ListaConVistas lista);

    VistaVista crearVista(ListaConVistas lista, String nombre, String configuracion, boolean predeterminada);

    VistaVista modificarVista(ListaConVistas lista, UUID id, String nombre, String configuracion,
                              boolean predeterminada);

    void eliminarVista(ListaConVistas lista, UUID id);

    /** @param configuracion documento JSON con las columnas, los filtros y el orden */
    record VistaVista(UUID id, String nombre, String configuracion, boolean predeterminada) {
    }
}
