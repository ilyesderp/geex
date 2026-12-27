package es.geex.plazos.application.service;

import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.application.PublicadorEventos;
import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.Permiso;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.Rol;
import es.geex.compartido.domain.UsuarioId;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase;
import es.geex.plazos.application.port.in.RecalcularPlazosUseCase;
import es.geex.plazos.application.port.in.RegistroPlazos;
import es.geex.plazos.application.port.in.ReglasPlazosUseCase;
import es.geex.plazos.application.port.out.CalendarioPort;
import es.geex.plazos.application.port.out.ListasPort;
import es.geex.plazos.application.port.out.PlazoRepository;
import es.geex.plazos.application.port.out.ReglaRepository;
import es.geex.plazos.domain.CalendarioPlazos;
import es.geex.plazos.domain.Duracion;
import es.geex.plazos.domain.EstadoNacionalidad;
import es.geex.plazos.domain.EstadoRenovacion;
import es.geex.plazos.domain.Plazo;
import es.geex.plazos.domain.Plazo.DatosContactoPlazo;
import es.geex.plazos.domain.ReglaNacionalidad;
import es.geex.plazos.domain.ReglaRenovacion;
import es.geex.plazos.domain.ReglasDespacho;
import es.geex.plazos.domain.ReglasPorDefecto;
import es.geex.plazos.domain.TipoPlazo;
import es.geex.plazos.domain.evento.ReglaPlazoModificada;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Calcula y guarda los plazos del modelo de lectura y responde a los listados.
 *
 * <p>Solo se guardan las fechas; el estado (Próxima, En plazo…) depende del día y se deduce al consultar, así
 * que no hace falta ninguna tarea nocturna. Las fechas se recalculan cuando cambia lo que las determina: la
 * ficha del contacto, una regla o un festivo.
 */
public class PlazosService implements RegistroPlazos, ConsultaPlazosUseCase, ReglasPlazosUseCase,
        RecalcularPlazosUseCase {

    static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private final PlazoRepository plazos;
    private final ReglaRepository reglas;
    private final CalendarioPort calendario;
    private final ListasPort listas;
    private final ContextoUsuario contexto;
    private final PublicadorEventos eventos;
    private final Clock reloj;

    public PlazosService(PlazoRepository plazos, ReglaRepository reglas, CalendarioPort calendario, ListasPort listas,
                         ContextoUsuario contexto, PublicadorEventos eventos, Clock reloj) {
        this.plazos = plazos;
        this.reglas = reglas;
        this.calendario = calendario;
        this.listas = listas;
        this.contexto = contexto;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    // ── Registro (desde Contactos) ───────────────────────────────────────────

    @Override
    public void sincronizar(SituacionContacto s) {
        DespachoId despacho = contexto.despachoId();
        ReglasDespacho vigentes = reglasDe(despacho);
        DatosContactoPlazo datos = new DatosContactoPlazo(s.codigo(), s.nombre(), s.documento(), s.colaboradorId(),
                s.enPapelera());
        boolean extranjeroResidente = s.residente() && !s.personaJuridica();

        if (extranjeroResidente && s.caducidad() != null) {
            String regimen = s.regimen() == null ? ReglasPorDefecto.REGIMEN_SIN_REGLA : s.regimen();
            UUID id = idExistente(despacho, s.contactoId(), TipoPlazo.RENOVACION_RESIDENCIA);
            CalendarioPlazos dias = calendario.calendario(despacho, s.caducidad().minusYears(1),
                    s.caducidad().plusYears(1));
            plazos.guardar(despacho, Plazo.renovacion(id, s.contactoId(), datos, regimen, s.tipoResidencia(),
                    s.siguienteTipo(), vigentes.renovacion(regimen).calcular(s.caducidad(), dias), s.presentadaEl()));
        } else {
            plazos.eliminar(despacho, s.contactoId(), TipoPlazo.RENOVACION_RESIDENCIA);
        }

        if (extranjeroResidente && s.inicioResidencia() != null && s.supuestoNacionalidad() != null) {
            ReglaNacionalidad regla = vigentes.nacionalidad(s.supuestoNacionalidad());
            UUID id = idExistente(despacho, s.contactoId(), TipoPlazo.NACIONALIDAD);
            CalendarioPlazos dias = calendario.calendario(despacho, s.inicioResidencia(),
                    s.inicioResidencia().plusYears(21));
            plazos.guardar(despacho, Plazo.nacionalidad(id, s.contactoId(), datos, s.supuestoNacionalidad(),
                    s.inicioResidencia(), regla.calcular(s.inicioResidencia(), dias)));
        } else {
            plazos.eliminar(despacho, s.contactoId(), TipoPlazo.NACIONALIDAD);
        }
    }

    @Override
    public Map<UUID, PlazosContacto> consultarPlazosDeContactos(Collection<UUID> contactos) {
        if (contactos.isEmpty()) {
            return Map.of();
        }
        DespachoId despacho = contexto.despachoId();
        ReglasDespacho vigentes = reglasDe(despacho);
        LocalDate hoy = hoy();
        Map<UUID, FilaPlazo> renovaciones = new HashMap<>();
        Map<UUID, FilaPlazo> nacionalidades = new HashMap<>();
        for (Plazo p : plazos.listarDeContactos(despacho, contactos)) {
            (p.tipo() == TipoPlazo.RENOVACION_RESIDENCIA ? renovaciones : nacionalidades)
                    .put(p.contactoId(), fila(p, hoy, vigentes));
        }
        Map<UUID, PlazosContacto> resultado = new LinkedHashMap<>();
        for (UUID id : contactos) {
            if (renovaciones.containsKey(id) || nacionalidades.containsKey(id)) {
                resultado.put(id, new PlazosContacto(renovaciones.get(id), nacionalidades.get(id)));
            }
        }
        return resultado;
    }

    // ── Recalcular ───────────────────────────────────────────────────────────

    @Override
    public void recalcular(DespachoId despacho) {
        List<Plazo> todos = plazos.listarTodos(despacho);
        if (todos.isEmpty()) {
            return;
        }
        ReglasDespacho vigentes = reglasDe(despacho);
        LocalDate desde = todos.stream().map(Plazo::fechaBase).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate hasta = todos.stream().map(Plazo::fechaBase).max(Comparator.naturalOrder()).orElseThrow();
        CalendarioPlazos dias = calendario.calendario(despacho, desde.minusYears(1), hasta.plusYears(21));
        List<Plazo> recalculados = new ArrayList<>(todos.size());
        for (Plazo p : todos) {
            recalculados.add(p.tipo() == TipoPlazo.RENOVACION_RESIDENCIA
                    ? Plazo.renovacion(p.id(), p.contactoId(), p.contacto(), p.claveRegla(), p.tipoResidencia(),
                    p.siguienteTipo(), vigentes.renovacion(p.claveRegla()).calcular(p.fechaBase(), dias),
                    p.presentadaEl())
                    : Plazo.nacionalidad(p.id(), p.contactoId(), p.contacto(), p.claveRegla(), p.fechaBase(),
                    vigentes.nacionalidad(p.claveRegla()).calcular(p.fechaBase(), dias)));
        }
        plazos.guardarTodos(despacho, recalculados);
    }

    @Override
    public void recalcularTodos() {
        for (DespachoId despacho : plazos.despachosConPlazos()) {
            recalcular(despacho);
        }
    }

    // ── Consultas ────────────────────────────────────────────────────────────

    @Override
    public PaginaPlazos listarPlazos(FiltroPlazos filtro, int desde, int limite) {
        contexto.exigir(Permiso.PLAZOS_VER);
        if (desde < 0 || limite < 1 || limite > LIMITE_TRAMO) {
            throw new ReglaNegocioException("TRAMO_NO_VALIDO", "Tramo no válido");
        }
        if (filtro.meses().stream().anyMatch(m -> m < 1 || m > 12)) {
            throw new ReglaNegocioException("MES_NO_VALIDO", "El mes debe estar entre 1 y 12");
        }
        DespachoId despacho = contexto.despachoId();
        LocalDate hoy = hoy();
        ReglasDespacho vigentes = reglasDe(despacho);
        PlazoRepository.Pagina pagina = plazos.buscar(despacho, filtro, hoy, soloColaborador(), desde, limite);
        return new PaginaPlazos(pagina.plazos().stream().map(p -> fila(p, hoy, vigentes)).toList(), pagina.total());
    }

    @Override
    public ResumenPlazos consultarResumen() {
        contexto.exigir(Permiso.PLAZOS_VER);
        Map<String, Long> n = plazos.contarPorEstado(contexto.despachoId(), hoy(), soloColaborador());
        String r = TipoPlazo.RENOVACION_RESIDENCIA.name() + ":";
        String nac = TipoPlazo.NACIONALIDAD.name() + ":";
        return new ResumenPlazos(
                n.getOrDefault(r + EstadoRenovacion.AVISAR, 0L),
                n.getOrDefault(r + EstadoRenovacion.EN_PLAZO, 0L),
                n.getOrDefault(r + EstadoRenovacion.CADUCADA_CON_SANCION, 0L)
                        + n.getOrDefault(r + EstadoRenovacion.FUERA_DE_PLAZO, 0L),
                n.getOrDefault(nac + EstadoNacionalidad.AVISAR, 0L),
                n.getOrDefault(nac + EstadoNacionalidad.PUEDE_SOLICITARLA, 0L));
    }

    // ── Reglas ───────────────────────────────────────────────────────────────

    @Override
    public ReglasVista obtenerReglas() {
        contexto.exigir(Permiso.PLAZOS_VER);
        return vistaReglas(contexto.despachoId());
    }

    @Override
    public ReglasVista guardarReglaRenovacion(String regimen, Duracion aviso, Duracion apertura, Duracion posterior,
                                              String fundamento) {
        contexto.exigir(Permiso.CONFIGURACION_GESTIONAR);
        String etiqueta = etiquetaRegimen(regimen);
        DespachoId despacho = contexto.despachoId();
        reglas.guardar(despacho, new ReglaRenovacion(regimen, aviso, apertura, posterior, fundamento),
                contexto.usuarioId(), reloj.instant());
        recalcular(despacho);
        publicar("Regla de renovación de «" + etiqueta + "»: aviso " + aviso.descripcion() + " antes"
                + (apertura == null ? ", sin inicio legal" : ", se presenta desde " + apertura.descripcion() + " antes")
                + (posterior == null ? ", límite en la caducidad" : ", hasta " + posterior.descripcion() + " después"),
                regimen);
        return vistaReglas(despacho);
    }

    @Override
    public ReglasVista restablecerReglaRenovacion(String regimen) {
        contexto.exigir(Permiso.CONFIGURACION_GESTIONAR);
        String etiqueta = etiquetaRegimen(regimen);
        DespachoId despacho = contexto.despachoId();
        reglas.eliminarRenovacion(despacho, regimen);
        recalcular(despacho);
        publicar("Regla de renovación de «" + etiqueta + "» restablecida a los valores de la norma", regimen);
        return vistaReglas(despacho);
    }

    @Override
    public ReglasVista guardarReglaNacionalidad(String supuesto, Duracion requisito, Duracion aviso,
                                                String fundamento) {
        contexto.exigir(Permiso.CONFIGURACION_GESTIONAR);
        String etiqueta = etiquetaSupuesto(supuesto);
        DespachoId despacho = contexto.despachoId();
        reglas.guardar(despacho, new ReglaNacionalidad(supuesto, requisito, aviso, fundamento),
                contexto.usuarioId(), reloj.instant());
        recalcular(despacho);
        publicar("Regla de nacionalidad de «" + etiqueta + "»: " + requisito.descripcion()
                + " de residencia, aviso " + aviso.descripcion() + " antes", supuesto);
        return vistaReglas(despacho);
    }

    @Override
    public ReglasVista restablecerReglaNacionalidad(String supuesto) {
        contexto.exigir(Permiso.CONFIGURACION_GESTIONAR);
        String etiqueta = etiquetaSupuesto(supuesto);
        DespachoId despacho = contexto.despachoId();
        reglas.eliminarNacionalidad(despacho, supuesto);
        recalcular(despacho);
        publicar("Regla de nacionalidad de «" + etiqueta + "» restablecida a los valores de la norma", supuesto);
        return vistaReglas(despacho);
    }

    private ReglasVista vistaReglas(DespachoId despacho) {
        ReglasDespacho vigentes = reglasDe(despacho);
        List<ReglaRenovacionVista> renovacion = new ArrayList<>();
        for (ListasPort.Valor v : conDefecto(listas.regimenes(), ReglasPorDefecto.RENOVACION.stream()
                .map(ReglaRenovacion::regimen).toList())) {
            ReglaRenovacion r = vigentes.renovacion(v.codigo());
            boolean propia = vigentes.renovacionModificada(v.codigo()) || ReglasPorDefecto.renovacion(v.codigo()) != null;
            renovacion.add(new ReglaRenovacionVista(v.codigo(), v.etiqueta(), r.aviso(), r.apertura(), r.posterior(),
                    r.fundamento(), vigentes.renovacionModificada(v.codigo()), propia ? null : r.regimen()));
        }
        List<ReglaNacionalidadVista> nacionalidad = new ArrayList<>();
        for (ListasPort.Valor v : conDefecto(listas.supuestosNacionalidad(), ReglasPorDefecto.NACIONALIDAD.stream()
                .map(ReglaNacionalidad::supuesto).toList())) {
            ReglaNacionalidad r = vigentes.nacionalidad(v.codigo());
            boolean propia = vigentes.nacionalidadModificada(v.codigo())
                    || ReglasPorDefecto.nacionalidad(v.codigo()) != null;
            nacionalidad.add(new ReglaNacionalidadVista(v.codigo(), v.etiqueta(), r.requisito(), r.aviso(),
                    r.fundamento(), vigentes.nacionalidadModificada(v.codigo()), propia ? null : r.supuesto()));
        }
        return new ReglasVista(renovacion, nacionalidad, contexto.tienePermiso(Permiso.CONFIGURACION_GESTIONAR));
    }

    /** Los valores de la lista y, al final, los de la norma que el despacho haya desactivado o borrado. */
    private static List<ListasPort.Valor> conDefecto(List<ListasPort.Valor> valores, List<String> codigosNorma) {
        List<ListasPort.Valor> todos = new ArrayList<>(valores);
        for (String codigo : codigosNorma) {
            if (todos.stream().noneMatch(v -> v.codigo().equals(codigo))) {
                todos.add(new ListasPort.Valor(codigo, codigo));
            }
        }
        return todos;
    }

    private String etiquetaRegimen(String regimen) {
        return etiqueta(listas.regimenes(), regimen, ReglasPorDefecto.renovacion(regimen) != null);
    }

    private String etiquetaSupuesto(String supuesto) {
        return etiqueta(listas.supuestosNacionalidad(), supuesto, ReglasPorDefecto.nacionalidad(supuesto) != null);
    }

    private static String etiqueta(List<ListasPort.Valor> valores, String codigo, boolean deLaNorma) {
        return valores.stream().filter(v -> v.codigo().equals(codigo)).map(ListasPort.Valor::etiqueta).findFirst()
                .orElseGet(() -> {
                    if (!deLaNorma) {
                        throw new ReglaNegocioException("VALOR_NO_VALIDO", "Ese valor no está en la lista");
                    }
                    return codigo;
                });
    }

    // ── Auxiliares ───────────────────────────────────────────────────────────

    private FilaPlazo fila(Plazo p, LocalDate hoy, ReglasDespacho vigentes) {
        String estado = p.estado(hoy);
        String etiqueta = p.tipo() == TipoPlazo.RENOVACION_RESIDENCIA
                ? EstadoRenovacion.valueOf(estado).etiqueta() : EstadoNacionalidad.valueOf(estado).etiqueta();
        String fundamento = p.tipo() == TipoPlazo.RENOVACION_RESIDENCIA
                ? vigentes.renovacion(p.claveRegla()).fundamento() : vigentes.nacionalidad(p.claveRegla()).fundamento();
        return new FilaPlazo(p.id(), p.contactoId(), p.tipo(), p.contacto().codigo(), p.contacto().nombre(),
                p.contacto().documento(), p.claveRegla(), p.tipoResidencia(), p.siguienteTipo(), p.fechaBase(),
                p.aviso(), p.apertura(), p.vencimiento(), p.limiteSinProrroga(), p.limite(), p.presentadaEl(),
                p.calendarioConfirmado(), estado, etiqueta, p.siguienteHito(hoy), p.diasHastaSiguienteHito(hoy),
                fundamento);
    }

    private ReglasDespacho reglasDe(DespachoId despacho) {
        return new ReglasDespacho(reglas.listarRenovacion(despacho), reglas.listarNacionalidad(despacho));
    }

    private UUID idExistente(DespachoId despacho, UUID contacto, TipoPlazo tipo) {
        return plazos.buscar(despacho, contacto, tipo).map(Plazo::id).orElseGet(UUID::randomUUID);
    }

    private UsuarioId soloColaborador() {
        return contexto.rol() == Rol.COLABORADOR ? contexto.usuarioId() : null;
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj.withZone(ZONA));
    }

    private void publicar(String descripcion, String clave) {
        eventos.publicar(new ReglaPlazoModificada(contexto.despachoId(), contexto.usuarioId(), descripcion,
                Objects.requireNonNull(clave), reloj.instant()));
    }
}
