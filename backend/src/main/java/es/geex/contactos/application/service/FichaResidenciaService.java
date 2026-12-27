package es.geex.contactos.application.service;

import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.application.PublicadorEventos;
import es.geex.compartido.domain.Permiso;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.contactos.application.port.in.FichaResidenciaUseCase;
import es.geex.contactos.application.port.out.ConfiguracionPort;
import es.geex.contactos.application.port.out.ConfiguracionPort.Lista;
import es.geex.contactos.application.port.out.ContactoRepository;
import es.geex.contactos.application.port.out.PlazosPort;
import es.geex.contactos.application.port.out.ResidenciaRepository;
import es.geex.contactos.domain.Contacto;
import es.geex.contactos.domain.Residencia;
import es.geex.contactos.domain.SituacionResidencia;
import es.geex.contactos.domain.evento.ContactoAuditado;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Residencia y nacionalidad del contacto. Cada cambio recalcula sus plazos en la misma transacción, así que
 * Renovaciones, Nacionalidades y Plazos nunca muestran una fecha antigua.
 */
public class FichaResidenciaService implements FichaResidenciaUseCase {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ResidenciaRepository residencias;
    private final ConfiguracionPort configuracion;
    private final PlazosPort plazos;
    private final ContextoUsuario contexto;
    private final PublicadorEventos eventos;
    private final Clock reloj;
    private final AccesoContactos acceso;

    public FichaResidenciaService(ContactoRepository contactos, ResidenciaRepository residencias,
                                  ConfiguracionPort configuracion, PlazosPort plazos, ContextoUsuario contexto,
                                  PublicadorEventos eventos, Clock reloj) {
        this.residencias = residencias;
        this.configuracion = configuracion;
        this.plazos = plazos;
        this.contexto = contexto;
        this.eventos = eventos;
        this.reloj = reloj;
        this.acceso = new AccesoContactos(contactos, contexto);
    }

    @Override
    public ResidenciaVista obtenerResidencia(UUID contactoId) {
        contexto.exigir(Permiso.CONTACTOS_VER);
        Contacto contacto = acceso.cargar(contactoId);
        return vista(contacto, residencias.cargar(contexto.despachoId(), contactoId));
    }

    @Override
    public ResidenciaVista guardarResidencia(UUID contactoId, EntradaResidencia e) {
        return modificar(contactoId, (contacto, s) -> {
            String anteriorTipo = s.vigente().map(Residencia::tipo).orElse(null);
            comprobarValor(Lista.TIPO_RESIDENCIA, e.tipo(), anteriorTipo, "Tipo de residencia actual");
            comprobarValor(Lista.TIPO_RESIDENCIA, e.siguienteTipo(), s.siguienteTipo(), "Siguiente tipo de residencia");
            s.guardar(contacto.datos().residente(), e.tipo(), e.fechaConcesion(), e.fechaCaducidad(), e.siguienteTipo(),
                    e.fechaResidenciaInicial(), contexto.usuarioId(), reloj.instant(), hoy());
        }, "RESIDENCIA_MODIFICADA", "Modificada la residencia");
    }

    @Override
    public ResidenciaVista registrarRenovacionConcedida(UUID contactoId, EntradaRenovacion e) {
        return modificar(contactoId, (contacto, s) -> {
            comprobarValor(Lista.TIPO_RESIDENCIA, e.tipo(), null, "Tipo de residencia");
            comprobarValor(Lista.TIPO_RESIDENCIA, e.siguienteTipo(), s.siguienteTipo(), "Siguiente tipo de residencia");
            s.registrarRenovacion(contacto.datos().residente(), e.tipo(), e.fechaConcesion(), e.fechaCaducidad(),
                    e.siguienteTipo(), contexto.usuarioId(), reloj.instant(), hoy());
        }, "RENOVACION_CONCEDIDA", "Registrada la renovación concedida (caduca el "
                + (e.fechaCaducidad() == null ? "—" : FECHA.format(e.fechaCaducidad())) + ")");
    }

    @Override
    public ResidenciaVista marcarRenovacionPresentada(UUID contactoId, LocalDate fecha) {
        if (fecha == null) {
            throw new ReglaNegocioException("FECHA_OBLIGATORIA", "Indica la fecha de presentación");
        }
        return modificar(contactoId, (contacto, s) -> s.marcarPresentada(fecha, reloj.instant(), hoy()),
                "RENOVACION_PRESENTADA", "Renovación presentada el " + FECHA.format(fecha));
    }

    @Override
    public ResidenciaVista anularRenovacionPresentada(UUID contactoId) {
        return modificar(contactoId, (contacto, s) -> s.anularPresentacion(reloj.instant()),
                "RENOVACION_PRESENTADA_ANULADA", "Anulada la presentación de la renovación");
    }

    @Override
    public ResidenciaVista guardarNacionalidad(UUID contactoId, String supuesto, String segundoApellido) {
        return modificar(contactoId, (contacto, s) -> {
            comprobarValor(Lista.SUPUESTO_NACIONALIDAD, supuesto, s.supuestoNacionalidad(), "Supuesto");
            s.guardarNacionalidad(supuesto, segundoApellido);
        }, "NACIONALIDAD_MODIFICADA", "Modificados los datos de nacionalidad");
    }

    private ResidenciaVista modificar(UUID contactoId, Cambio cambio, String accion, String que) {
        contexto.exigir(Permiso.CONTACTOS_EDITAR);
        Contacto contacto = acceso.cargarActivo(contactoId);
        SituacionResidencia s = residencias.cargarParaModificar(contexto.despachoId(), contactoId);
        cambio.aplicar(contacto, s);
        residencias.guardar(contexto.despachoId(), s);
        plazos.sincronizar(contacto, s);
        eventos.publicar(new ContactoAuditado(contexto.despachoId(), contexto.usuarioId(), accion, contacto.id(),
                que + ": " + contacto.codigoVisible() + " · " + contacto.nombreCompleto(), reloj.instant()));
        return vista(contacto, residencias.cargar(contexto.despachoId(), contactoId));
    }

    @FunctionalInterface
    private interface Cambio {
        void aplicar(Contacto contacto, SituacionResidencia situacion);
    }

    private ResidenciaVista vista(Contacto c, SituacionResidencia s) {
        PlazosPort.PlazosContacto p = plazos.plazosDe(List.of(c.id())).get(c.id());
        return new ResidenciaVista(c.id(), c.datos().residente(), c.datos().esPersonaJuridica(), c.datos().regimen(),
                c.datos().apellido2(), s.vigente().map(FichaResidenciaService::tarjeta).orElse(null),
                s.historico().stream().map(FichaResidenciaService::tarjeta).toList(), s.siguienteTipo(),
                s.fechaResidenciaInicial(), s.supuestoNacionalidad(), s.segundoApellidoNacionalidad(),
                p == null ? null : p.renovacion(), p == null ? null : p.nacionalidad(),
                contexto.tienePermiso(Permiso.CONTACTOS_EDITAR) && !c.estaEnPapelera());
    }

    private static TarjetaVista tarjeta(Residencia r) {
        return new TarjetaVista(r.id(), r.tipo(), r.fechaConcesion(), r.fechaCaducidad(), r.presentadaEl());
    }

    /** Un valor desactivado se admite solo si ya estaba guardado. */
    private void comprobarValor(Lista lista, String codigo, String anterior, String campo) {
        if (codigo == null || codigo.isBlank()) {
            return;
        }
        Boolean activo = configuracion.codigos(lista).get(codigo);
        if (activo == null || (!activo && !codigo.equals(anterior))) {
            throw new ReglaNegocioException("VALOR_NO_VALIDO", "«" + campo + "»: valor no válido o desactivado");
        }
    }

    private LocalDate hoy() {
        return LocalDate.ofInstant(reloj.instant(), ContactosService.ZONA);
    }
}
