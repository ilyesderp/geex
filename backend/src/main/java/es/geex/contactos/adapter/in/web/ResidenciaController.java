package es.geex.contactos.adapter.in.web;

import es.geex.contactos.application.port.in.FichaResidenciaUseCase;
import es.geex.contactos.application.port.in.FichaResidenciaUseCase.EntradaRenovacion;
import es.geex.contactos.application.port.in.FichaResidenciaUseCase.EntradaResidencia;
import es.geex.contactos.application.port.in.FichaResidenciaUseCase.ResidenciaVista;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contactos/{id}")
@Tag(name = "Residencia y nacionalidad", description = "Tarjeta vigente, histórico, renovaciones y nacionalidad")
class ResidenciaController {

    private final FichaResidenciaUseCase residencia;

    ResidenciaController(FichaResidenciaUseCase residencia) {
        this.residencia = residencia;
    }

    @GetMapping("/residencia")
    @Operation(operationId = "obtenerResidencia", summary = "Residencia, nacionalidad y sus plazos calculados")
    ResidenciaVista obtener(@PathVariable UUID id) {
        return residencia.obtenerResidencia(id);
    }

    @PutMapping("/residencia")
    @Operation(operationId = "guardarResidencia",
            summary = "Guarda la tarjeta vigente, la siguiente residencia y el inicio de la residencia legal")
    ResidenciaVista guardar(@PathVariable UUID id, @Valid @RequestBody EntradaResidenciaDto e) {
        return residencia.guardarResidencia(id, new EntradaResidencia(e.tipo(), e.fechaConcesion(),
                e.fechaCaducidad(), e.siguienteTipo(), e.fechaResidenciaInicial()));
    }

    @PostMapping("/residencia/renovaciones")
    @Operation(operationId = "registrarRenovacionConcedida",
            summary = "Registra la nueva tarjeta concedida; la vigente pasa al histórico")
    ResidenciaVista registrarRenovacion(@PathVariable UUID id, @Valid @RequestBody EntradaRenovacionDto e) {
        return residencia.registrarRenovacionConcedida(id, new EntradaRenovacion(e.tipo(), e.fechaConcesion(),
                e.fechaCaducidad(), e.siguienteTipo()));
    }

    @PutMapping("/residencia/presentacion")
    @Operation(operationId = "marcarRenovacionPresentada", summary = "Anota que la renovación ya se presentó")
    ResidenciaVista marcarPresentada(@PathVariable UUID id, @Valid @RequestBody PresentacionDto e) {
        return residencia.marcarRenovacionPresentada(id, e.fecha());
    }

    @DeleteMapping("/residencia/presentacion")
    @Operation(operationId = "anularRenovacionPresentada", summary = "Quita la marca de renovación presentada")
    ResidenciaVista anularPresentada(@PathVariable UUID id) {
        return residencia.anularRenovacionPresentada(id);
    }

    @PutMapping("/nacionalidad")
    @Operation(operationId = "guardarNacionalidad", summary = "Supuesto de nacionalidad y segundo apellido")
    ResidenciaVista guardarNacionalidad(@PathVariable UUID id, @Valid @RequestBody NacionalidadDto e) {
        return residencia.guardarNacionalidad(id, e.supuesto(), e.segundoApellido());
    }

    record EntradaResidenciaDto(@Size(max = 60) String tipo, LocalDate fechaConcesion, LocalDate fechaCaducidad,
                                @Size(max = 60) String siguienteTipo, LocalDate fechaResidenciaInicial) {
    }

    record EntradaRenovacionDto(@NotNull @Size(max = 60) String tipo, LocalDate fechaConcesion,
                                @NotNull LocalDate fechaCaducidad, @Size(max = 60) String siguienteTipo) {
    }

    record PresentacionDto(@NotNull LocalDate fecha) {
    }

    record NacionalidadDto(@Size(max = 60) String supuesto, @Size(max = 100) String segundoApellido) {
    }
}
