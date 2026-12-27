package es.geex.contactos.adapter.in.web;

import es.geex.contactos.application.port.in.ContactosUseCase.ArchivoVista;
import es.geex.contactos.application.port.in.FichaContactoUseCase;
import es.geex.contactos.application.port.in.FichaContactoUseCase.Archivo;
import es.geex.contactos.application.port.in.FichaContactoUseCase.ConsentimientoVista;
import es.geex.contactos.application.port.in.FichaContactoUseCase.Descarga;
import es.geex.contactos.application.port.in.FichaContactoUseCase.NotaVista;
import es.geex.contactos.application.port.in.FichaContactoUseCase.VinculoVista;
import es.geex.contactos.domain.CaraDocumento;
import es.geex.contactos.domain.Consentimiento.TipoConsentimiento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Apartados de la ficha: notas, contactos vinculados, LOPD y documento de identidad.
 *
 * <p>Los archivos se descargan a través de la API (con la sesión del usuario), nunca con enlaces
 * públicos: el navegador los recibe y los muestra desde memoria (ADR 0007).
 */
@RestController
@RequestMapping("/api/contactos/{id}")
@Tag(name = "FichaContacto", description = "Notas, contactos vinculados, LOPD y documento de identidad")
class FichaContactoController {

    private final FichaContactoUseCase ficha;

    FichaContactoController(FichaContactoUseCase ficha) {
        this.ficha = ficha;
    }

    // ── Notas ────────────────────────────────────────────────────────────────

    @GetMapping("/notas")
    @Operation(operationId = "listarNotasContacto", summary = "Notas, de la más reciente a la más antigua")
    List<NotaVista> notas(@PathVariable UUID id) {
        return ficha.listarNotas(id);
    }

    @PostMapping("/notas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "anadirNotaContacto", summary = "Añadir una nota (fecha y autor automáticos)")
    NotaVista anadirNota(@PathVariable UUID id, @Valid @RequestBody NuevaNota p) {
        return ficha.anadirNota(id, p.texto());
    }

    @DeleteMapping("/notas/{nota}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "eliminarNotaContacto", summary = "Borrar una nota propia (el titular, cualquiera)")
    void eliminarNota(@PathVariable UUID id, @PathVariable UUID nota) {
        ficha.eliminarNota(id, nota);
    }

    // ── Contactos vinculados ─────────────────────────────────────────────────

    @GetMapping("/vinculos")
    @Operation(operationId = "listarVinculosContacto", summary = "Familiares vinculados con su parentesco")
    List<VinculoVista> vinculos(@PathVariable UUID id) {
        return ficha.listarVinculos(id);
    }

    @PostMapping("/vinculos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "vincularContacto", summary = "Vincular un familiar (parentesco obligatorio)")
    VinculoVista vincular(@PathVariable UUID id, @Valid @RequestBody NuevoVinculo p) {
        return ficha.vincular(id, p.vinculadoId(), p.parentesco(), p.detalle());
    }

    @DeleteMapping("/vinculos/{vinculo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "desvincularContacto", summary = "Deshacer un vínculo (los dos contactos se conservan)")
    void desvincular(@PathVariable UUID id, @PathVariable UUID vinculo) {
        ficha.desvincular(id, vinculo);
    }

    // ── LOPD ─────────────────────────────────────────────────────────────────

    @GetMapping("/consentimientos")
    @Operation(operationId = "listarConsentimientosContacto", summary = "Historial de consentimientos LOPD")
    List<ConsentimientoVista> consentimientos(@PathVariable UUID id) {
        return ficha.listarConsentimientos(id);
    }

    @PostMapping(value = "/consentimientos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "registrarConsentimientoContacto",
            summary = "Registrar que el cliente otorga o retira un consentimiento (con el impreso firmado, opcional)")
    ConsentimientoVista registrarConsentimiento(@PathVariable UUID id,
                                                @RequestParam TipoConsentimiento tipo,
                                                @RequestParam boolean otorgado,
                                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                                @RequestPart(required = false) MultipartFile documento) {
        return ficha.registrarConsentimiento(id, tipo, otorgado, fecha, documento == null ? null : archivo(documento));
    }

    @GetMapping(value = "/consentimientos/{consentimiento}/documento", produces = {MediaType.APPLICATION_PDF_VALUE,
            MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE, "image/webp"})
    @Operation(operationId = "descargarDocumentoConsentimiento", summary = "Impreso LOPD firmado")
    ResponseEntity<Resource> documentoConsentimiento(@PathVariable UUID id, @PathVariable UUID consentimiento) {
        return respuesta(ficha.descargarDocumentoConsentimiento(id, consentimiento));
    }

    // ── Documento de identidad ───────────────────────────────────────────────

    @PutMapping(value = "/documento-identidad/{cara}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "subirDocumentoIdentidad",
            summary = "Subir el anverso o el reverso de la tarjeta o del pasaporte (JPG, PNG, WebP o PDF)")
    ArchivoVista subirDocumento(@PathVariable UUID id, @PathVariable CaraDocumento cara,
                                @RequestPart MultipartFile archivo) {
        return ficha.subirDocumentoIdentidad(id, cara, archivo(archivo));
    }

    @GetMapping(value = "/documento-identidad/{cara}", produces = {MediaType.APPLICATION_PDF_VALUE,
            MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE, "image/webp"})
    @Operation(operationId = "descargarDocumentoIdentidad", summary = "Ver una cara del documento de identidad")
    ResponseEntity<Resource> descargarDocumento(@PathVariable UUID id, @PathVariable CaraDocumento cara) {
        return respuesta(ficha.descargarDocumentoIdentidad(id, cara));
    }

    @DeleteMapping("/documento-identidad/{cara}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "eliminarDocumentoIdentidad", summary = "Quitar una cara del documento de identidad")
    void eliminarDocumento(@PathVariable UUID id, @PathVariable CaraDocumento cara) {
        ficha.eliminarDocumentoIdentidad(id, cara);
    }

    private static Archivo archivo(MultipartFile archivo) {
        try {
            return new Archivo(archivo.getOriginalFilename(), archivo.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Archivo con su tipo real (detectado al subirlo), para mostrarlo en el navegador. No se guarda en
     * ninguna caché: son documentos de identidad.
     */
    private static ResponseEntity<Resource> respuesta(Descarga d) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.tipo().tipoMime()))
                .contentLength(d.tamano())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(d.nombre(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(d.datos()));
    }

    record NuevaNota(@NotBlank @Size(max = 4000) String texto) {
    }

    record NuevoVinculo(@NotNull UUID vinculadoId, @NotBlank @Size(max = 60) String parentesco,
                        @Size(max = 150) String detalle) {
    }
}
