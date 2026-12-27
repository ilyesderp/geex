package es.geex.configuracion.adapter.in.web;

import es.geex.configuracion.application.port.in.CamposPersonalizadosUseCase;
import es.geex.configuracion.application.port.in.CamposPersonalizadosUseCase.CampoVista;
import es.geex.configuracion.domain.EntidadPersonalizable;
import es.geex.configuracion.domain.TipoCampo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/campos-personalizados/{entidad}")
@Tag(name = "CamposPersonalizados", description = "Campos propios del despacho en sus fichas")
class CamposPersonalizadosController {

    private final CamposPersonalizadosUseCase campos;

    CamposPersonalizadosController(CamposPersonalizadosUseCase campos) {
        this.campos = campos;
    }

    @GetMapping
    @Operation(operationId = "listarCamposPersonalizados",
            summary = "Campos de una ficha (solo activos salvo que se pida lo contrario)")
    List<CampoVista> listar(@PathVariable EntidadPersonalizable entidad,
                            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return campos.listarCampos(entidad, incluirInactivos);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "crearCampoPersonalizado", summary = "Crear un campo")
    CampoVista crear(@PathVariable EntidadPersonalizable entidad, @Valid @RequestBody NuevoCampo p) {
        return campos.crearCampo(entidad, p.etiqueta(), p.tipo(), p.opciones());
    }

    @PutMapping("/{id}")
    @Operation(operationId = "modificarCampoPersonalizado",
            summary = "Renombrar, cambiar las opciones o activar/desactivar un campo (el tipo no cambia)")
    CampoVista modificar(@PathVariable EntidadPersonalizable entidad, @PathVariable UUID id,
                         @Valid @RequestBody CambioCampo p) {
        return campos.modificarCampo(entidad, id, p.etiqueta(), p.opciones(), p.activo(), p.version());
    }

    @PutMapping("/orden")
    @Operation(operationId = "reordenarCamposPersonalizados", summary = "Reordenar los campos de una ficha")
    List<CampoVista> reordenar(@PathVariable EntidadPersonalizable entidad, @Valid @RequestBody NuevoOrdenCampos p) {
        return campos.reordenarCampos(entidad, p.ids());
    }

    record NuevoCampo(@NotBlank @Size(max = 80) String etiqueta, @NotNull TipoCampo tipo,
                      @Size(max = 30) List<@Size(max = 80) String> opciones) {
    }

    record CambioCampo(@NotBlank @Size(max = 80) String etiqueta,
                       @Size(max = 30) List<@Size(max = 80) String> opciones, boolean activo, long version) {
    }

    record NuevoOrdenCampos(@NotEmpty @Size(max = 100) List<UUID> ids) {
    }
}
