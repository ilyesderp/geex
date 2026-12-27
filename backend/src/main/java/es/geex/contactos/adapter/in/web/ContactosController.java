package es.geex.contactos.adapter.in.web;

import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.contactos.application.port.in.ContactosUseCase;
import es.geex.contactos.application.port.in.ContactosUseCase.Colaborador;
import es.geex.contactos.application.port.in.ContactosUseCase.ContactoEnPapelera;
import es.geex.contactos.application.port.in.ContactosUseCase.DireccionDto;
import es.geex.contactos.application.port.in.ContactosUseCase.EmailDto;
import es.geex.contactos.application.port.in.ContactosUseCase.EntradaContacto;
import es.geex.contactos.application.port.in.ContactosUseCase.FichaContacto;
import es.geex.contactos.application.port.in.ContactosUseCase.TelefonoDto;
import es.geex.contactos.application.port.in.ListadoContactosUseCase;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.CampoOrden;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.ConsultaContactos;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.FormatoExportacion;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.PaginaContactos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/contactos")
@Tag(name = "Contactos", description = "Fichas de contacto, listado, exportación y papelera")
class ContactosController {

    private final ContactosUseCase contactos;
    private final ListadoContactosUseCase listado;
    private final ExportadorContactos exportador;

    ContactosController(ContactosUseCase contactos, ListadoContactosUseCase listado, ExportadorContactos exportador) {
        this.contactos = contactos;
        this.listado = listado;
        this.exportador = exportador;
    }

    @GetMapping
    @Operation(operationId = "listarContactos",
            summary = "Un tramo del listado (el navegador pide más según se desplaza)")
    PaginaContactos listar(@RequestParam(required = false) String busqueda,
                           @RequestParam(required = false) Set<String> tipoCliente,
                           @RequestParam(required = false) Set<String> tipoPersona,
                           @RequestParam(required = false) Set<String> nacionalidad,
                           @RequestParam(required = false) Set<String> regimen,
                           @RequestParam(required = false) Boolean residente,
                           @RequestParam(required = false) Set<String> procedencia,
                           @RequestParam(required = false) Set<Integer> anioCaducidad,
                           @RequestParam(required = false) Set<Integer> mesCaducidad,
                           @RequestParam(defaultValue = "NOMBRE") CampoOrden orden,
                           @RequestParam(defaultValue = "false") boolean descendente,
                           @RequestParam(defaultValue = "0") int desde,
                           @RequestParam(defaultValue = "100") int limite) {
        return listado.listarContactos(new ConsultaContactos(busqueda, tipoCliente, tipoPersona, nacionalidad, regimen,
                residente, procedencia, anioCaducidad, mesCaducidad, orden, descendente), desde, limite);
    }

    @GetMapping(value = "/exportacion", produces = {MediaType.APPLICATION_PDF_VALUE,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"})
    @Operation(operationId = "exportarContactos",
            summary = "Exportar el listado filtrado a Excel o PDF, con las columnas indicadas")
    ResponseEntity<Resource> exportar(@RequestParam FormatoExportacion formato,
                                      @RequestParam(required = false) List<String> columna,
                                      @RequestParam(required = false) String busqueda,
                                      @RequestParam(required = false) Set<String> tipoCliente,
                                      @RequestParam(required = false) Set<String> tipoPersona,
                                      @RequestParam(required = false) Set<String> nacionalidad,
                                      @RequestParam(required = false) Set<String> regimen,
                                      @RequestParam(required = false) Boolean residente,
                                      @RequestParam(required = false) Set<String> procedencia,
                                      @RequestParam(required = false) Set<Integer> anioCaducidad,
                                      @RequestParam(required = false) Set<Integer> mesCaducidad,
                                      @RequestParam(defaultValue = "NOMBRE") CampoOrden orden,
                                      @RequestParam(defaultValue = "false") boolean descendente) {
        var consulta = new ConsultaContactos(busqueda, tipoCliente, tipoPersona, nacionalidad, regimen, residente,
                procedencia, anioCaducidad, mesCaducidad, orden, descendente);
        var filas = listado.exportarContactos(consulta, formato);
        ExportadorContactos.Archivo archivo = exportador.generar(filas, columna, formato);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(archivo.nombre(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(archivo.tipo()))
                .body(new ByteArrayResource(archivo.contenido()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "crearContacto", summary = "Alta de un contacto")
    FichaContacto crear(@Valid @RequestBody DatosFicha p) {
        return contactos.crearContacto(p.aEntrada());
    }

    @GetMapping("/{id}")
    @Operation(operationId = "obtenerContacto", summary = "Ficha de un contacto")
    FichaContacto obtener(@PathVariable UUID id) {
        return contactos.obtenerContacto(id);
    }

    @PutMapping("/{id}")
    @Operation(operationId = "modificarContacto", summary = "Guardar la ficha (con la versión que se cargó)")
    FichaContacto modificar(@PathVariable UUID id, @Valid @RequestBody DatosFicha p) {
        if (p.version() == null) {
            throw new ReglaNegocioException("VERSION_OBLIGATORIA",
                    "Falta la versión de la ficha que se está editando");
        }
        return contactos.modificarContacto(id, p.aEntrada(), p.version());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "enviarContactoAPapelera", summary = "Enviar a la papelera (se puede restaurar)")
    void borrar(@PathVariable UUID id) {
        contactos.enviarAPapelera(id);
    }

    @GetMapping("/papelera")
    @Operation(operationId = "listarPapeleraContactos", summary = "Contactos en la papelera")
    List<ContactoEnPapelera> papelera() {
        return contactos.listarPapelera();
    }

    @PostMapping("/{id}/restaurar")
    @Operation(operationId = "restaurarContacto", summary = "Sacar un contacto de la papelera")
    FichaContacto restaurar(@PathVariable UUID id) {
        return contactos.restaurarContacto(id);
    }

    @DeleteMapping("/{id}/definitivo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "eliminarContactoDefinitivamente",
            summary = "Eliminar para siempre un contacto de la papelera (solo el titular)")
    void eliminarDefinitivamente(@PathVariable UUID id) {
        contactos.eliminarDefinitivamente(id);
    }

    @GetMapping("/colaboradores")
    @Operation(operationId = "listarColaboradoresContactos",
            summary = "Colaboradores externos que pueden figurar como procedencia del cliente")
    List<Colaborador> colaboradores() {
        return contactos.listarColaboradores();
    }

    /** Datos de la ficha. {@code version} solo se envía al modificar. */
    record DatosFicha(
            @NotBlank @Size(max = 60) String tipoPersona,
            @NotBlank @Size(max = 60) String tipoCliente,
            boolean residente,
            @Size(max = 60) String genero,
            @NotBlank @Size(max = 150) String nombre,
            @Size(max = 100) String apellido1,
            @Size(max = 100) String apellido2,
            @Size(max = 60) String tipoDocumento,
            @Size(max = 30) String numeroDocumento,
            @Size(max = 60) String regimen,
            @Size(max = 60) String nacionalidad,
            LocalDate fechaNacimiento,
            @Size(max = 150) String lugarNacimiento,
            @Size(max = 150) String nombrePadre,
            @Size(max = 150) String nombreMadre,
            @Size(max = 60) String estadoCivil,
            UUID colaboradorId,
            Integer numeroHijos,
            Boolean hijosMenoresNacidosEspana,
            @NotNull @Size(max = 10) List<@Valid @NotNull Telefono> telefonos,
            @NotNull @Size(max = 10) List<@Valid @NotNull Email> emails,
            @NotNull @Size(max = 10) List<@Valid @NotNull Direccion> direcciones,
            @Size(max = 5000) String otrosDatos,
            @NotNull @Size(max = 40) Map<@Size(max = 60) String, Object> campos,
            Long version) {

        EntradaContacto aEntrada() {
            return new EntradaContacto(tipoPersona, tipoCliente, residente, genero, nombre, apellido1, apellido2,
                    tipoDocumento, numeroDocumento, regimen, nacionalidad, fechaNacimiento, lugarNacimiento,
                    nombrePadre, nombreMadre, estadoCivil, colaboradorId, numeroHijos, hijosMenoresNacidosEspana,
                    telefonos.stream().map(t -> new TelefonoDto(t.numero(), t.observaciones())).toList(),
                    emails.stream().map(e -> new EmailDto(e.direccion(), e.observaciones())).toList(),
                    direcciones.stream().map(d -> new DireccionDto(d.tipo(), d.via(), d.codigoPostal(), d.municipio(),
                            d.provincia(), d.pais(), d.observaciones())).toList(),
                    otrosDatos, campos);
        }
    }

    record Telefono(@NotBlank @Size(max = 30) String numero, @Size(max = 200) String observaciones) {
    }

    record Email(@NotBlank @Size(max = 254) String direccion, @Size(max = 200) String observaciones) {
    }

    record Direccion(@NotBlank @Size(max = 60) String tipo, @NotBlank @Size(max = 200) String via,
                     @Size(max = 10) String codigoPostal, @Size(max = 100) String municipio,
                     @Size(max = 100) String provincia, @Size(max = 60) String pais,
                     @Size(max = 200) String observaciones) {
    }
}
