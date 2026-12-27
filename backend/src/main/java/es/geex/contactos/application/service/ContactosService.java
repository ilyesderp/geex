package es.geex.contactos.application.service;

import es.geex.compartido.application.AlmacenArchivos;
import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.application.PublicadorEventos;
import es.geex.compartido.domain.AccesoDenegadoException;
import es.geex.compartido.domain.ConflictoEdicionException;
import es.geex.compartido.domain.Permiso;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.Rol;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.in.ContactosUseCase;
import es.geex.contactos.application.port.in.ListadoContactosUseCase;
import es.geex.contactos.application.port.out.ConfiguracionPort;
import es.geex.contactos.application.port.out.ConfiguracionPort.Lista;
import es.geex.contactos.application.port.out.ConsentimientoRepository;
import es.geex.contactos.application.port.out.ContactoRepository;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.FilaContacto;
import es.geex.contactos.application.port.out.ContadorRepository;
import es.geex.contactos.application.port.out.PlazosPort;
import es.geex.contactos.application.port.out.ResidenciaRepository;
import es.geex.contactos.application.port.out.UsuariosPort;
import es.geex.contactos.domain.ArchivoAdjunto;
import es.geex.contactos.domain.CaraDocumento;
import es.geex.contactos.domain.Consentimiento;
import es.geex.contactos.domain.Consentimiento.TipoConsentimiento;
import es.geex.contactos.domain.Contacto;
import es.geex.contactos.domain.DatosContacto;
import es.geex.contactos.domain.DocumentoIdentidad;
import es.geex.contactos.domain.MediosContacto;
import es.geex.contactos.domain.evento.ContactoAuditado;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class ContactosService implements ContactosUseCase, ListadoContactosUseCase {

    private static final System.Logger LOG = System.getLogger(ContactosService.class.getName());
    /** Las fechas de alta y los plazos se cuentan en hora peninsular española. */
    static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final String CONTADOR_CONTACTOS = "CONTACTO";

    private final ContactoRepository contactos;
    private final ContadorRepository contadores;
    private final ConsentimientoRepository consentimientos;
    private final ConfiguracionPort configuracion;
    private final UsuariosPort usuarios;
    private final AlmacenArchivos almacen;
    private final ContextoUsuario contexto;
    private final PublicadorEventos eventos;
    private final Clock reloj;
    private final AccesoContactos acceso;
    private final ResidenciaRepository residencias;
    private final PlazosPort plazos;

    public ContactosService(ContactoRepository contactos, ContadorRepository contadores,
                            ConsentimientoRepository consentimientos, ConfiguracionPort configuracion,
                            UsuariosPort usuarios, AlmacenArchivos almacen, ResidenciaRepository residencias,
                            PlazosPort plazos, ContextoUsuario contexto, PublicadorEventos eventos, Clock reloj) {
        this.residencias = residencias;
        this.plazos = plazos;
        this.contactos = contactos;
        this.contadores = contadores;
        this.consentimientos = consentimientos;
        this.configuracion = configuracion;
        this.usuarios = usuarios;
        this.almacen = almacen;
        this.contexto = contexto;
        this.eventos = eventos;
        this.reloj = reloj;
        this.acceso = new AccesoContactos(contactos, contexto);
    }

    // ── Ficha ────────────────────────────────────────────────────────────────

    @Override
    public FichaContacto crearContacto(EntradaContacto entrada) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        DatosContacto datos = datos(entrada, null);
        MediosContacto medios = medios(entrada, null);
        Map<String, Object> campos = configuracion.validarCampos(entrada.campos(), Map.of());
        comprobarDocumentoLibre(datos.documento(), null);
        int codigo = Math.toIntExact(contadores.siguiente(contexto.despachoId(), CONTADOR_CONTACTOS));
        Contacto contacto = Contacto.nuevo(contexto.despachoId(), codigo, datos, medios, entrada.otrosDatos(),
                campos, contexto.usuarioId(), reloj.instant(), hoy());
        contactos.guardar(contacto);
        publicar("CONTACTO_CREADO", contacto, "Alta del contacto");
        return ficha(acceso.cargar(contacto.id()));
    }

    @Override
    public FichaContacto obtenerContacto(UUID id) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        return ficha(acceso.cargar(id));
    }

    @Override
    public FichaContacto modificarContacto(UUID id, EntradaContacto entrada, long version) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        Contacto contacto = acceso.cargarActivo(id);
        if (contacto.version() != version) {
            throw new ConflictoEdicionException();
        }
        DatosContacto datos = datos(entrada, contacto.datos());
        MediosContacto medios = medios(entrada, contacto.medios());
        Map<String, Object> campos = configuracion.validarCampos(entrada.campos(), contacto.campos());
        comprobarDocumentoLibre(datos.documento(), id);
        contacto.modificar(datos, medios, entrada.otrosDatos(), campos, reloj.instant(), hoy());
        contactos.guardar(contacto);
        sincronizarPlazos(contacto);
        publicar("CONTACTO_MODIFICADO", contacto, "Modificada la ficha");
        return ficha(acceso.cargar(id));
    }

    @Override
    public void enviarAPapelera(UUID id) {
        contexto.exigir(Permiso.CONTACTOS_BORRAR);
        Contacto contacto = acceso.cargarActivo(id);
        contacto.enviarAPapelera(contexto.usuarioId(), reloj.instant());
        contactos.guardar(contacto);
        sincronizarPlazos(contacto);
        publicar("CONTACTO_A_PAPELERA", contacto, "Enviado a la papelera");
    }

    @Override
    public FichaContacto restaurarContacto(UUID id) {
        contexto.exigir(Permiso.CONTACTOS_BORRAR);
        Contacto contacto = acceso.cargar(id);
        comprobarDocumentoLibre(contacto.datos().documento(), id);
        contacto.restaurar(reloj.instant());
        contactos.guardar(contacto);
        sincronizarPlazos(contacto);
        publicar("CONTACTO_RESTAURADO", contacto, "Restaurado desde la papelera");
        return ficha(acceso.cargar(id));
    }

    @Override
    public void eliminarDefinitivamente(UUID id) {
        contexto.exigir(Permiso.CONTACTOS_BORRAR);
        if (contexto.rol() != Rol.TITULAR) {
            throw new AccesoDenegadoException("SOLO_TITULAR",
                    "Solo un titular puede eliminar contactos definitivamente");
        }
        Contacto contacto = acceso.cargar(id);
        contacto.comprobarQueEstaEnPapelera();
        List<ArchivoAdjunto> archivos = new ArrayList<>(contacto.documento().values());
        consentimientos.listar(id).stream().map(Consentimiento::documento).filter(Objects::nonNull)
                .forEach(archivos::add);
        // Notas, vínculos y consentimientos se borran en cascada con la ficha
        contactos.eliminar(id);
        publicar("CONTACTO_ELIMINADO", contacto, "Eliminado definitivamente (con sus notas, vínculos,"
                + " consentimientos y " + archivos.size() + " archivo(s))");
        // Los archivos, después: si alguno fallara, queda un archivo huérfano pero ninguna ficha rota
        for (ArchivoAdjunto archivo : archivos) {
            try {
                almacen.eliminar(archivo.clave());
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.WARNING, "No se pudo borrar del almacén {0}: {1}",
                        archivo.clave().valor(), e.getMessage());
            }
        }
    }

    @Override
    public List<ContactoEnPapelera> listarPapelera() {
        contexto.exigir(Permiso.CONTACTOS_BORRAR);
        List<Contacto> borrados = contactos.listarPapelera(contexto.despachoId(), acceso.soloColaborador());
        Map<UsuarioId, String> nombres = usuarios.nombres(borrados.stream().map(Contacto::borradoPor)
                .filter(Objects::nonNull).distinct().toList());
        return borrados.stream()
                .map(c -> new ContactoEnPapelera(c.id(), c.codigoVisible(), c.nombreCompleto(), c.datos().tipoCliente(),
                        c.borradoEn(), nombres.getOrDefault(c.borradoPor(), "")))
                .toList();
    }

    @Override
    public List<Colaborador> listarColaboradores() {
        contexto.exigir(Permiso.CONTACTOS_VER);
        return usuarios.colaboradores(contexto.despachoId()).stream()
                .map(c -> new Colaborador(c.id().valor(), c.nombre(), c.activo()))
                .toList();
    }

    // ── Listado y exportación ────────────────────────────────────────────────

    @Override
    public PaginaContactos listarContactos(ConsultaContactos consulta, int desde, int limite) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        if (desde < 0 || limite < 1 || limite > LIMITE_TRAMO) {
            throw new ReglaNegocioException("TRAMO_NO_VALIDO", "Tramo de resultados no válido");
        }
        PaginaContactos pagina = contactos.listar(contexto.despachoId(), consulta, acceso.soloColaborador(), desde,
                limite);
        return new PaginaContactos(conPlazos(pagina.filas()), pagina.total());
    }

    /** Estado de la renovación y fecha de la nacionalidad (módulo Plazos), por lotes. */
    private List<FilaContacto> conPlazos(List<FilaContacto> filas) {
        List<FilaContacto> resultado = new ArrayList<>(filas.size());
        for (int i = 0; i < filas.size(); i += 1000) {
            List<FilaContacto> lote = filas.subList(i, Math.min(filas.size(), i + 1000));
            Map<UUID, PlazosPort.PlazosContacto> plazosLote = plazos.plazosDe(lote.stream().map(FilaContacto::id).toList());
            for (FilaContacto f : lote) {
                PlazosPort.PlazosContacto p = plazosLote.get(f.id());
                var r = p == null ? null : p.renovacion();
                var n = p == null ? null : p.nacionalidad();
                resultado.add(p == null ? f : f.conPlazos(r == null ? null : r.estado(),
                        r == null ? null : r.estadoEtiqueta(), n == null ? null : n.vencimiento()));
            }
        }
        return resultado;
    }

    @Override
    public List<FilaContacto> exportarContactos(ConsultaContactos consulta, FormatoExportacion formato) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        contexto.exigir(Permiso.CONTACTOS_EXPORTAR);
        int maximo = formato == FormatoExportacion.PDF ? MAXIMO_PDF : MAXIMO_EXCEL;
        PaginaContactos pagina = contactos.listar(contexto.despachoId(), consulta, acceso.soloColaborador(), 0,
                maximo + 1);
        if (pagina.total() > maximo) {
            throw new ReglaNegocioException("DEMASIADOS_PARA_EXPORTAR", formato == FormatoExportacion.PDF
                    ? "Un PDF puede tener como máximo " + MAXIMO_PDF + " contactos. Filtra el listado o exporta a Excel"
                    : "Como máximo se exportan " + MAXIMO_EXCEL + " contactos a la vez. Filtra el listado");
        }
        eventos.publicar(new ContactoAuditado(contexto.despachoId(), contexto.usuarioId(), "CONTACTOS_EXPORTADOS",
                null, "Exportados " + pagina.total() + " contactos a " + (formato == FormatoExportacion.PDF ? "PDF" : "Excel")
                + describirFiltros(consulta), reloj.instant()));
        return conPlazos(pagina.filas());
    }

    // ── Construcción y comprobaciones ────────────────────────────────────────

    /**
     * Datos genéricos comprobados contra las listas del despacho. Un valor desactivado se admite solo si
     * ya estaba en la ficha (para no obligar a cambiarlo al editar otra cosa).
     */
    private DatosContacto datos(EntradaContacto e, DatosContacto anteriores) {
        UsuarioId colaborador = colaborador(e.colaboradorId(), anteriores);
        DocumentoIdentidad documento = DocumentoIdentidad.crear(e.tipoDocumento(), e.numeroDocumento());
        DatosContacto datos = new DatosContacto(e.tipoPersona(), e.tipoCliente(), e.residente(), e.genero(), e.nombre(),
                e.apellido1(), e.apellido2(), documento, e.regimen(), e.nacionalidad(), e.fechaNacimiento(),
                e.lugarNacimiento(), e.nombrePadre(), e.nombreMadre(), e.estadoCivil(), colaborador, e.numeroHijos(),
                e.hijosMenoresNacidosEspana());
        comprobarValor(Lista.TIPO_PERSONA, datos.tipoPersona(), anteriores == null ? null : anteriores.tipoPersona(), "Tipo de persona");
        comprobarValor(Lista.TIPO_CLIENTE, datos.tipoCliente(), anteriores == null ? null : anteriores.tipoCliente(), "Tipo de cliente");
        comprobarValor(Lista.GENERO, datos.genero(), anteriores == null ? null : anteriores.genero(), "Género");
        comprobarValor(Lista.REGIMEN, datos.regimen(), anteriores == null ? null : anteriores.regimen(), "Régimen");
        comprobarValor(Lista.NACIONALIDAD, datos.nacionalidad(), anteriores == null ? null : anteriores.nacionalidad(), "Nacionalidad");
        comprobarValor(Lista.ESTADO_CIVIL, datos.estadoCivil(), anteriores == null ? null : anteriores.estadoCivil(), "Estado civil");
        comprobarValor(Lista.TIPO_DOCUMENTO_IDENTIDAD, documento == null ? null : documento.tipo(),
                anteriores == null || anteriores.documento() == null ? null : anteriores.documento().tipo(),
                "Tipo de documento");
        return datos;
    }

    private MediosContacto medios(EntradaContacto e, MediosContacto anteriores) {
        MediosContacto medios = new MediosContacto(
                lista(e.telefonos()).stream().map(t -> new MediosContacto.Telefono(t.numero(), t.observaciones())).toList(),
                lista(e.emails()).stream().map(m -> new MediosContacto.Email(m.direccion(), m.observaciones())).toList(),
                lista(e.direcciones()).stream().map(d -> new MediosContacto.Direccion(d.tipo(), d.via(), d.codigoPostal(),
                        d.municipio(), d.provincia(), d.pais(), d.observaciones())).toList());
        Map<String, Boolean> tipos = configuracion.codigos(Lista.TIPO_DIRECCION);
        List<String> usados = anteriores == null ? List.of()
                : anteriores.direcciones().stream().map(MediosContacto.Direccion::tipo).toList();
        for (MediosContacto.Direccion d : medios.direcciones()) {
            Boolean activo = tipos.get(d.tipo());
            if (activo == null || (!activo && !usados.contains(d.tipo()))) {
                throw new ReglaNegocioException("VALOR_NO_VALIDO", "Tipo de dirección no válido");
            }
        }
        return medios;
    }

    /** El colaborador elegido debe serlo de verdad; un colaborador que crea fichas queda como su procedencia. */
    private UsuarioId colaborador(UUID elegido, DatosContacto anteriores) {
        if (contexto.rol() == Rol.COLABORADOR) {
            return contexto.usuarioId();
        }
        if (elegido == null) {
            return null;
        }
        UsuarioId id = new UsuarioId(elegido);
        boolean mismo = anteriores != null && id.equals(anteriores.colaboradorId());
        boolean valido = usuarios.colaboradores(contexto.despachoId()).stream()
                .anyMatch(c -> c.id().equals(id) && (c.activo() || mismo));
        if (!valido) {
            throw new ReglaNegocioException("COLABORADOR_NO_VALIDO",
                    "La procedencia debe ser un colaborador externo activo del despacho");
        }
        return id;
    }

    private void comprobarValor(Lista lista, String codigo, String anterior, String campo) {
        if (codigo == null) {
            return;
        }
        Boolean activo = configuracion.codigos(lista).get(codigo);
        if (activo == null || (!activo && !codigo.equals(anterior))) {
            throw new ReglaNegocioException("VALOR_NO_VALIDO", "«" + campo + "»: valor no válido o desactivado");
        }
    }

    private void comprobarDocumentoLibre(DocumentoIdentidad documento, UUID excepto) {
        if (documento != null && contactos.existeDocumento(contexto.despachoId(), documento.tipo(), documento.numero(), excepto)) {
            throw new ReglaNegocioException("DOCUMENTO_DUPLICADO",
                    "Ya hay otro contacto con ese documento de identidad. Búscalo en el listado antes de crear uno nuevo");
        }
    }

    private FichaContacto ficha(Contacto c) {
        DatosContacto d = c.datos();
        Colaborador colaborador = null;
        if (d.colaboradorId() != null) {
            colaborador = usuarios.colaboradores(contexto.despachoId()).stream()
                    .filter(u -> u.id().equals(d.colaboradorId()))
                    .map(u -> new Colaborador(u.id().valor(), u.nombre(), u.activo()))
                    .findFirst()
                    .orElse(new Colaborador(d.colaboradorId().valor(), "", false));
        }
        return new FichaContacto(c.id(), c.codigoVisible(), c.fechaAlta(), d.tipoPersona(), d.tipoCliente(),
                d.residente(), d.genero(), d.nombre(), d.apellido1(), d.apellido2(), d.nombreCompleto(),
                d.documento() == null ? null : d.documento().tipo(), d.documento() == null ? null : d.documento().numero(),
                d.regimen(), d.nacionalidad(), d.fechaNacimiento(), d.lugarNacimiento(), d.nombrePadre(),
                d.nombreMadre(), d.estadoCivil(), colaborador, d.numeroHijos(), d.hijosMenoresNacidosEspana(),
                c.medios().telefonos().stream().map(t -> new TelefonoDto(t.numero(), t.observaciones())).toList(),
                c.medios().emails().stream().map(m -> new EmailDto(m.direccion(), m.observaciones())).toList(),
                c.medios().direcciones().stream().map(x -> new DireccionDto(x.tipo(), x.via(), x.codigoPostal(),
                        x.municipio(), x.provincia(), x.pais(), x.observaciones())).toList(),
                c.otrosDatos(), c.campos(),
                archivo(c.documento().get(CaraDocumento.ANVERSO)), archivo(c.documento().get(CaraDocumento.REVERSO)),
                estadoLopd(c.id()), c.creadoEn(), c.actualizadoEn(), c.version(), c.estaEnPapelera());
    }

    private EstadoLopd estadoLopd(UUID contacto) {
        List<Consentimiento> historial = consentimientos.listar(contacto);
        Boolean tratamiento = vigente(historial, TipoConsentimiento.TRATAMIENTO_DATOS);
        Boolean comerciales = vigente(historial, TipoConsentimiento.COMUNICACIONES_COMERCIALES);
        return new EstadoLopd(tratamiento, comerciales, !Boolean.TRUE.equals(tratamiento));
    }

    static Boolean vigente(List<Consentimiento> historial, TipoConsentimiento tipo) {
        return historial.stream().filter(c -> c.tipo() == tipo)
                .max(Comparator.comparing(Consentimiento::registradoEn))
                .map(Consentimiento::otorgado).orElse(null);
    }

    static ArchivoVista archivo(ArchivoAdjunto a) {
        return a == null ? null : new ArchivoVista(a.nombre(), a.tipo().tipoMime(), a.tamano(), a.subidoEn());
    }

    /** Nombre, régimen, residencia o papelera cambian sus plazos: se recalculan en la misma transacción. */
    private void sincronizarPlazos(Contacto contacto) {
        plazos.sincronizar(contacto, residencias.cargar(contexto.despachoId(), contacto.id()));
    }

    private void publicar(String accion, Contacto c, String que) {
        eventos.publicar(new ContactoAuditado(contexto.despachoId(), contexto.usuarioId(), accion, c.id(),
                que + ": " + c.codigoVisible() + " · " + c.nombreCompleto(), reloj.instant()));
    }

    private LocalDate hoy() {
        return LocalDate.ofInstant(reloj.instant(), ZONA);
    }

    private static <T> List<T> lista(List<T> valores) {
        return valores == null ? List.of() : valores;
    }

    private static String describirFiltros(ConsultaContactos c) {
        boolean filtrado = (c.busqueda() != null && !c.busqueda().isBlank()) || !c.tiposCliente().isEmpty()
                || !c.tiposPersona().isEmpty() || !c.nacionalidades().isEmpty() || !c.regimenes().isEmpty()
                || c.residente() != null || !c.procedencias().isEmpty() || !c.aniosCaducidad().isEmpty()
                || !c.mesesCaducidad().isEmpty();
        return filtrado ? " (listado filtrado)" : "";
    }
}
