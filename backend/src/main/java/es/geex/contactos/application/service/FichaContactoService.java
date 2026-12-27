package es.geex.contactos.application.service;

import es.geex.compartido.application.AlmacenArchivos;
import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.application.PublicadorEventos;
import es.geex.compartido.domain.AccesoDenegadoException;
import es.geex.compartido.domain.ArchivoSubido;
import es.geex.compartido.domain.ClaveArchivo;
import es.geex.compartido.domain.NoEncontradoException;
import es.geex.compartido.domain.Permiso;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.Rol;
import es.geex.compartido.domain.TipoArchivo;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.in.ContactosUseCase.ArchivoVista;
import es.geex.contactos.application.port.in.FichaContactoUseCase;
import es.geex.contactos.application.port.out.ConfiguracionPort;
import es.geex.contactos.application.port.out.ConfiguracionPort.Lista;
import es.geex.contactos.application.port.out.ConsentimientoRepository;
import es.geex.contactos.application.port.out.ContactoRepository;
import es.geex.contactos.application.port.out.NotaRepository;
import es.geex.contactos.application.port.out.UsuariosPort;
import es.geex.contactos.application.port.out.VinculoRepository;
import es.geex.contactos.domain.ArchivoAdjunto;
import es.geex.contactos.domain.CaraDocumento;
import es.geex.contactos.domain.Consentimiento;
import es.geex.contactos.domain.Consentimiento.TipoConsentimiento;
import es.geex.contactos.domain.Contacto;
import es.geex.contactos.domain.Nota;
import es.geex.contactos.domain.Vinculo;
import es.geex.contactos.domain.evento.ContactoAuditado;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class FichaContactoService implements FichaContactoUseCase {

    private static final System.Logger LOG = System.getLogger(FichaContactoService.class.getName());
    private static final Set<TipoArchivo> TIPOS_ADMITIDOS = EnumSet.of(TipoArchivo.PDF, TipoArchivo.JPEG,
            TipoArchivo.PNG, TipoArchivo.WEBP);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ContactoRepository contactos;
    private final NotaRepository notas;
    private final VinculoRepository vinculos;
    private final ConsentimientoRepository consentimientos;
    private final ConfiguracionPort configuracion;
    private final UsuariosPort usuarios;
    private final AlmacenArchivos almacen;
    private final ContextoUsuario contexto;
    private final PublicadorEventos eventos;
    private final Clock reloj;
    private final long tamanoMaximo;
    private final AccesoContactos acceso;

    public FichaContactoService(ContactoRepository contactos, NotaRepository notas, VinculoRepository vinculos,
                                ConsentimientoRepository consentimientos, ConfiguracionPort configuracion,
                                UsuariosPort usuarios, AlmacenArchivos almacen, ContextoUsuario contexto,
                                PublicadorEventos eventos, Clock reloj, long tamanoMaximo) {
        this.contactos = contactos;
        this.notas = notas;
        this.vinculos = vinculos;
        this.consentimientos = consentimientos;
        this.configuracion = configuracion;
        this.usuarios = usuarios;
        this.almacen = almacen;
        this.contexto = contexto;
        this.eventos = eventos;
        this.reloj = reloj;
        this.tamanoMaximo = tamanoMaximo;
        this.acceso = new AccesoContactos(contactos, contexto);
    }

    // ── Notas ────────────────────────────────────────────────────────────────

    @Override
    public List<NotaVista> listarNotas(UUID contacto) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        acceso.cargar(contacto);
        List<Nota> lista = notas.listar(contacto);
        Map<UsuarioId, String> nombres = usuarios.nombres(lista.stream().map(Nota::autorId).distinct().toList());
        return lista.stream().map(n -> vista(n, nombres)).toList();
    }

    @Override
    public NotaVista anadirNota(UUID contacto, String texto) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        Contacto c = acceso.cargarActivo(contacto);
        Nota nota = Nota.nueva(contexto.despachoId(), contacto, texto, contexto.usuarioId(), reloj.instant());
        notas.guardar(nota);
        publicar("NOTA_ANADIDA", c, "Nota añadida");
        return vista(nota, usuarios.nombres(List.of(nota.autorId())));
    }

    @Override
    public void eliminarNota(UUID contacto, UUID nota) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        Contacto c = acceso.cargarActivo(contacto);
        Nota existente = notas.buscar(nota).filter(n -> n.contactoId().equals(contacto))
                .orElseThrow(() -> new NoEncontradoException("NOTA_NO_ENCONTRADA", "Nota no encontrada"));
        if (!puedeBorrar(existente)) {
            throw new AccesoDenegadoException("NOTA_AJENA", "Solo quien escribió la nota (o un titular) puede borrarla");
        }
        notas.eliminar(nota);
        publicar("NOTA_ELIMINADA", c, "Nota del " + FECHA.format(existente.creadaEn().atZone(ContactosService.ZONA))
                + " eliminada");
    }

    private boolean puedeBorrar(Nota nota) {
        return nota.autorId().equals(contexto.usuarioId()) || contexto.rol() == Rol.TITULAR;
    }

    private NotaVista vista(Nota n, Map<UsuarioId, String> nombres) {
        return new NotaVista(n.id(), n.texto(), n.autorId().valor(), nombres.getOrDefault(n.autorId(), ""),
                n.creadaEn(), puedeBorrar(n) && contexto.tienePermiso(Permiso.CONTACTOS_EDITAR));
    }

    // ── Contactos vinculados ─────────────────────────────────────────────────

    @Override
    public List<VinculoVista> listarVinculos(UUID contacto) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        acceso.cargar(contacto);
        List<Vinculo> lista = vinculos.listar(contacto);
        Map<UUID, Contacto> otros = contactos.buscarVarios(contexto.despachoId(),
                        lista.stream().map(v -> v.otroExtremo(contacto)).toList()).stream()
                .collect(Collectors.toMap(Contacto::id, Function.identity()));
        UsuarioId colaborador = acceso.soloColaborador();
        return lista.stream()
                .filter(v -> {
                    Contacto otro = otros.get(v.otroExtremo(contacto));
                    // Los familiares en la papelera o que el colaborador no puede ver no aparecen
                    return otro != null && !otro.estaEnPapelera()
                            && (colaborador == null || colaborador.equals(otro.datos().colaboradorId()));
                })
                .map(v -> vista(v, contacto, otros.get(v.otroExtremo(contacto))))
                .toList();
    }

    @Override
    public VinculoVista vincular(UUID contacto, UUID vinculado, String parentesco, String detalle) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        Contacto principal = acceso.cargarActivo(contacto);
        Contacto familiar = acceso.cargarActivo(vinculado);
        Boolean activo = configuracion.codigos(Lista.PARENTESCO).get(parentesco);
        if (!Boolean.TRUE.equals(activo)) {
            throw new ReglaNegocioException("VALOR_NO_VALIDO", "Parentesco no válido o desactivado");
        }
        if (vinculos.existe(contacto, vinculado)) {
            throw new ReglaNegocioException("YA_VINCULADOS", "Estos dos contactos ya están vinculados");
        }
        Vinculo vinculo = Vinculo.nuevo(contexto.despachoId(), contacto, vinculado, parentesco, detalle,
                contexto.usuarioId(), reloj.instant());
        vinculos.guardar(vinculo);
        publicar("VINCULO_CREADO", principal, "Vinculado con " + familiar.codigoVisible() + " · "
                + familiar.nombreCompleto());
        return vista(vinculo, contacto, familiar);
    }

    @Override
    public void desvincular(UUID contacto, UUID vinculo) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        Contacto c = acceso.cargarActivo(contacto);
        Vinculo existente = vinculos.buscar(vinculo)
                .filter(v -> v.contactoId().equals(contacto) || v.vinculadoId().equals(contacto))
                .orElseThrow(() -> new NoEncontradoException("VINCULO_NO_ENCONTRADO", "Vínculo no encontrado"));
        // El otro extremo también debe ser visible (un colaborador no deshace vínculos con fichas ajenas)
        Contacto otro = acceso.cargar(existente.otroExtremo(contacto));
        vinculos.eliminar(vinculo);
        publicar("VINCULO_ELIMINADO", c, "Desvinculado de " + otro.codigoVisible() + " · " + otro.nombreCompleto());
    }

    private static VinculoVista vista(Vinculo v, UUID desde, Contacto otro) {
        return new VinculoVista(v.id(), otro.id(), otro.codigoVisible(), otro.nombreCompleto(),
                otro.datos().tipoCliente(), v.parentesco(), v.detalle(), v.contactoId().equals(desde), v.creadoEn());
    }

    // ── LOPD ─────────────────────────────────────────────────────────────────

    @Override
    public List<ConsentimientoVista> listarConsentimientos(UUID contacto) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        acceso.cargar(contacto);
        List<Consentimiento> lista = consentimientos.listar(contacto);
        Map<UsuarioId, String> nombres = usuarios.nombres(lista.stream().map(Consentimiento::registradoPor)
                .distinct().toList());
        return lista.stream().map(c -> vista(c, nombres)).toList();
    }

    @Override
    public ConsentimientoVista registrarConsentimiento(UUID contacto, TipoConsentimiento tipo, boolean otorgado,
                                                       LocalDate fecha, Archivo documento) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        Contacto c = acceso.cargarActivo(contacto);
        if (tipo == null) {
            throw new ReglaNegocioException("TIPO_OBLIGATORIO", "Indica qué consentimiento se registra");
        }
        ArchivoAdjunto adjunto = null;
        if (documento != null && documento.contenido() != null && documento.contenido().length > 0) {
            contexto.exigir(Permiso.DOCUMENTOS_EDITAR);
            adjunto = guardarArchivo(documento, "lopd");
        }
        Consentimiento consentimiento;
        try {
            consentimiento = Consentimiento.registrar(contexto.despachoId(), contacto, tipo, otorgado, fecha, adjunto,
                    contexto.usuarioId(), reloj.instant(), LocalDate.ofInstant(reloj.instant(), ContactosService.ZONA));
            consentimientos.guardar(consentimiento);
        } catch (RuntimeException e) {
            if (adjunto != null) {
                borrarDelAlmacen(adjunto);
            }
            throw e;
        }
        publicar("CONSENTIMIENTO_REGISTRADO", c, tipo.etiqueta() + ": " + (otorgado ? "otorgado" : "retirado")
                + " el " + FECHA.format(fecha) + (adjunto == null ? "" : ", con documento firmado"));
        return vista(consentimiento, usuarios.nombres(List.of(contexto.usuarioId())));
    }

    @Override
    public Descarga descargarDocumentoConsentimiento(UUID contacto, UUID consentimiento) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        contexto.exigir(Permiso.DOCUMENTOS_VER);
        acceso.cargar(contacto);
        ArchivoAdjunto archivo = consentimientos.buscar(consentimiento)
                .filter(c -> c.contactoId().equals(contacto))
                .map(Consentimiento::documento)
                .orElseThrow(() -> new NoEncontradoException("DOCUMENTO_NO_ENCONTRADO", "Documento no encontrado"));
        return descargar(archivo);
    }

    private ConsentimientoVista vista(Consentimiento c, Map<UsuarioId, String> nombres) {
        return new ConsentimientoVista(c.id(), c.tipo(), c.tipo().etiqueta(), c.otorgado(), c.fecha(),
                ContactosService.archivo(c.documento()), nombres.getOrDefault(c.registradoPor(), ""), c.registradoEn());
    }

    // ── Documento de identidad ───────────────────────────────────────────────

    @Override
    public ArchivoVista subirDocumentoIdentidad(UUID contacto, CaraDocumento cara, Archivo archivo) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        contexto.exigir(Permiso.DOCUMENTOS_EDITAR);
        Contacto c = acceso.cargarActivo(contacto);
        ArchivoAdjunto nuevo = guardarArchivo(archivo, "contactos");
        var anterior = c.adjuntarDocumento(cara, nuevo, reloj.instant());
        try {
            contactos.guardar(c);
        } catch (RuntimeException e) {
            // Si la ficha no se guarda (p. ej. otra persona la cambió a la vez), el archivo nuevo sobra
            borrarDelAlmacen(nuevo);
            throw e;
        }
        publicar("DOCUMENTO_IDENTIDAD_SUBIDO", c, (anterior.isPresent() ? "Sustituido" : "Subido") + " el "
                + cara.nombre() + " del documento de identidad");
        anterior.ifPresent(this::borrarDelAlmacen);
        return ContactosService.archivo(nuevo);
    }

    @Override
    public Descarga descargarDocumentoIdentidad(UUID contacto, CaraDocumento cara) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        contexto.exigir(Permiso.DOCUMENTOS_VER);
        ArchivoAdjunto archivo = acceso.cargar(contacto).documento().get(cara);
        if (archivo == null) {
            throw new NoEncontradoException("DOCUMENTO_NO_ENCONTRADO", "Aún no se ha subido el " + cara.nombre());
        }
        return descargar(archivo);
    }

    @Override
    public void eliminarDocumentoIdentidad(UUID contacto, CaraDocumento cara) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        contexto.exigir(Permiso.DOCUMENTOS_BORRAR);
        Contacto c = acceso.cargarActivo(contacto);
        ArchivoAdjunto anterior = c.quitarDocumento(cara, reloj.instant())
                .orElseThrow(() -> new NoEncontradoException("DOCUMENTO_NO_ENCONTRADO", "No hay " + cara.nombre()));
        contactos.guardar(c);
        publicar("DOCUMENTO_IDENTIDAD_ELIMINADO", c, "Eliminado el " + cara.nombre() + " del documento de identidad");
        borrarDelAlmacen(anterior);
    }

    // ── Archivos ─────────────────────────────────────────────────────────────

    private ArchivoAdjunto guardarArchivo(Archivo archivo, String categoria) {
        ArchivoSubido subido = ArchivoSubido.validar(archivo.nombre(), archivo.contenido(), tamanoMaximo,
                TIPOS_ADMITIDOS);
        ClaveArchivo clave = ClaveArchivo.nueva(contexto.despachoId(), categoria);
        almacen.guardar(clave, subido.contenido(), subido.tipo());
        return new ArchivoAdjunto(clave, subido.nombre(), subido.tipo(), subido.contenido().length, reloj.instant());
    }

    private Descarga descargar(ArchivoAdjunto archivo) {
        var contenido = almacen.leer(archivo.clave())
                .orElseThrow(() -> new NoEncontradoException("ARCHIVO_NO_DISPONIBLE",
                        "El archivo no está disponible en el almacén. Vuelve a subirlo"));
        return new Descarga(archivo.nombre(), contenido.tipo(), contenido.tamano(), contenido.datos());
    }

    private void borrarDelAlmacen(ArchivoAdjunto archivo) {
        try {
            almacen.eliminar(archivo.clave());
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "No se pudo borrar del almacén {0}: {1}", archivo.clave().valor(),
                    e.getMessage());
        }
    }

    private void publicar(String accion, Contacto c, String que) {
        eventos.publicar(new ContactoAuditado(contexto.despachoId(), contexto.usuarioId(), accion, c.id(),
                que + ": " + c.codigoVisible() + " · " + c.nombreCompleto(), reloj.instant()));
    }
}
