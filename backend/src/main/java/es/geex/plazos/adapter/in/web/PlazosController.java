package es.geex.plazos.adapter.in.web;

import es.geex.plazos.application.port.in.ConsultaPlazosUseCase;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.FiltroPlazos;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.Orden;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.PaginaPlazos;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.ResumenPlazos;
import es.geex.plazos.application.port.in.ReglasPlazosUseCase;
import es.geex.plazos.application.port.in.ReglasPlazosUseCase.ReglasVista;
import es.geex.plazos.domain.Duracion;
import es.geex.plazos.domain.TipoPlazo;
import es.geex.plazos.domain.UnidadPlazo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plazos")
@Tag(name = "Plazos", description = "Renovaciones, nacionalidades, plazos y sus reglas")
class PlazosController {

    private final ConsultaPlazosUseCase consulta;
    private final ReglasPlazosUseCase reglas;

    PlazosController(ConsultaPlazosUseCase consulta, ReglasPlazosUseCase reglas) {
        this.consulta = consulta;
        this.reglas = reglas;
    }

    @GetMapping
    @Operation(operationId = "listarPlazos",
            summary = "Un tramo de plazos (renovaciones, nacionalidades o todos) con su estado de hoy")
    PaginaPlazos listar(@RequestParam(required = false) String busqueda,
                        @RequestParam(required = false) Set<TipoPlazo> tipo,
                        @RequestParam(required = false) Set<String> estado,
                        @RequestParam(required = false) Set<String> regla,
                        @RequestParam(required = false) Set<Integer> anio,
                        @RequestParam(required = false) Set<Integer> mes,
                        @RequestParam(defaultValue = "SIGUIENTE_HITO") Orden orden,
                        @RequestParam(defaultValue = "false") boolean descendente,
                        @RequestParam(defaultValue = "0") int desde,
                        @RequestParam(defaultValue = "100") int limite) {
        return consulta.listarPlazos(new FiltroPlazos(busqueda, tipo, estado, regla, anio, mes, orden, descendente),
                desde, limite);
    }

    @GetMapping("/resumen")
    @Operation(operationId = "obtenerResumenPlazos", summary = "Recuentos para la pantalla de inicio")
    ResumenPlazos resumen() {
        return consulta.consultarResumen();
    }

    @GetMapping("/reglas")
    @Operation(operationId = "obtenerReglasPlazos", summary = "Reglas de renovación y de nacionalidad del despacho")
    ReglasVista obtenerReglas() {
        return reglas.obtenerReglas();
    }

    @PutMapping("/reglas/renovacion/{regimen}")
    @Operation(operationId = "guardarReglaRenovacion",
            summary = "Cambia la regla de un régimen y recalcula los plazos del despacho")
    ReglasVista guardarRenovacion(@PathVariable String regimen, @Valid @RequestBody ReglaRenovacionEntrada e) {
        return reglas.guardarReglaRenovacion(regimen, e.aviso().aDuracion(), aDuracion(e.apertura()),
                aDuracion(e.posterior()), e.fundamento());
    }

    @DeleteMapping("/reglas/renovacion/{regimen}")
    @Operation(operationId = "restablecerReglaRenovacion", summary = "Vuelve a los valores de la norma")
    ReglasVista restablecerRenovacion(@PathVariable String regimen) {
        return reglas.restablecerReglaRenovacion(regimen);
    }

    @PutMapping("/reglas/nacionalidad/{supuesto}")
    @Operation(operationId = "guardarReglaNacionalidad",
            summary = "Cambia la regla de un supuesto y recalcula los plazos del despacho")
    ReglasVista guardarNacionalidad(@PathVariable String supuesto, @Valid @RequestBody ReglaNacionalidadEntrada e) {
        return reglas.guardarReglaNacionalidad(supuesto, e.requisito().aDuracion(), e.aviso().aDuracion(),
                e.fundamento());
    }

    @DeleteMapping("/reglas/nacionalidad/{supuesto}")
    @Operation(operationId = "restablecerReglaNacionalidad", summary = "Vuelve a los valores de la norma")
    ReglasVista restablecerNacionalidad(@PathVariable String supuesto) {
        return reglas.restablecerReglaNacionalidad(supuesto);
    }

    private static Duracion aDuracion(DuracionEntrada d) {
        return d == null ? null : d.aDuracion();
    }

    record DuracionEntrada(int cantidad, @NotNull UnidadPlazo unidad) {

        Duracion aDuracion() {
            return new Duracion(cantidad, unidad);
        }
    }

    /** {@code apertura} o {@code posterior} nulos: sin inicio legal, o límite en la propia caducidad. */
    record ReglaRenovacionEntrada(@NotNull @Valid DuracionEntrada aviso, @Valid DuracionEntrada apertura,
                                  @Valid DuracionEntrada posterior, @Size(max = 500) String fundamento) {
    }

    record ReglaNacionalidadEntrada(@NotNull @Valid DuracionEntrada requisito, @NotNull @Valid DuracionEntrada aviso,
                                    @Size(max = 500) String fundamento) {
    }
}
