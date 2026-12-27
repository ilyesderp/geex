package es.geex.configuracion.adapter.in.web;

import es.geex.configuracion.application.port.in.VistasGuardadasUseCase;
import es.geex.configuracion.application.port.in.VistasGuardadasUseCase.VistaVista;
import es.geex.configuracion.domain.ListaConVistas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * Vistas guardadas de los listados. La configuración viaja tipada (el cliente TypeScript generado la
 * conoce) y se guarda como JSON: el backend no necesita interpretarla.
 */
@RestController
@RequestMapping("/api/vistas/{lista}")
@Tag(name = "Vistas", description = "Vistas personales de los listados (columnas, filtros y orden)")
class VistasGuardadasController {

    private final VistasGuardadasUseCase vistas;
    private final JsonMapper json;

    VistasGuardadasController(VistasGuardadasUseCase vistas, JsonMapper json) {
        this.vistas = vistas;
        this.json = json;
    }

    @GetMapping
    @Operation(operationId = "listarVistas", summary = "Mis vistas guardadas de un listado")
    List<VistaRespuesta> listar(@PathVariable ListaConVistas lista) {
        return vistas.listarVistas(lista).stream().map(this::aRespuesta).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "crearVista", summary = "Guardar la vista actual con un nombre")
    VistaRespuesta crear(@PathVariable ListaConVistas lista, @Valid @RequestBody DatosVista p) {
        return aRespuesta(vistas.crearVista(lista, p.nombre(), json.writeValueAsString(p.configuracion()),
                p.predeterminada()));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "modificarVista", summary = "Actualizar una vista guardada")
    VistaRespuesta modificar(@PathVariable ListaConVistas lista, @PathVariable UUID id,
                             @Valid @RequestBody DatosVista p) {
        return aRespuesta(vistas.modificarVista(lista, id, p.nombre(), json.writeValueAsString(p.configuracion()),
                p.predeterminada()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "eliminarVista", summary = "Eliminar una vista guardada")
    void eliminar(@PathVariable ListaConVistas lista, @PathVariable UUID id) {
        vistas.eliminarVista(lista, id);
    }

    private VistaRespuesta aRespuesta(VistaVista v) {
        return new VistaRespuesta(v.id(), v.nombre(), json.readValue(v.configuracion(), ConfiguracionVista.class),
                v.predeterminada());
    }

    record DatosVista(@NotBlank @Size(max = 60) String nombre, @NotNull @Valid ConfiguracionVista configuracion,
                      boolean predeterminada) {
    }

    record VistaRespuesta(UUID id, String nombre, ConfiguracionVista configuracion, boolean predeterminada) {
    }

    /**
     * @param columnas columnas visibles, en orden
     * @param orden    criterios de ordenación, del principal al secundario (vacío: el orden por defecto)
     * @param filtros  valores elegidos en cada filtro, por clave de columna
     * @param busqueda texto del buscador
     */
    record ConfiguracionVista(@NotNull @Size(max = 60) List<@NotBlank @Size(max = 60) String> columnas,
                              @NotNull @Size(max = 3) List<@NotNull @Valid OrdenVista> orden,
                              @NotNull @Size(max = 30) Map<@Size(max = 60) String, @NotNull @Size(max = 50) List<@Size(max = 200) String>> filtros,
                              @NotNull @Size(max = 200) String busqueda) {
    }

    record OrdenVista(@NotBlank @Size(max = 60) String campo, @NotNull DireccionOrden direccion) {
    }

    enum DireccionOrden { ASC, DESC }
}
