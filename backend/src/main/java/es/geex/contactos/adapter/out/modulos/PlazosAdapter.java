package es.geex.contactos.adapter.out.modulos;

import es.geex.contactos.application.port.in.FichaResidenciaUseCase.PlazoVista;
import es.geex.contactos.application.port.out.PlazosPort;
import es.geex.contactos.domain.Contacto;
import es.geex.contactos.domain.Residencia;
import es.geex.contactos.domain.SituacionResidencia;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.FilaPlazo;
import es.geex.plazos.application.port.in.RegistroPlazos;
import es.geex.plazos.application.port.in.RegistroPlazos.SituacionContacto;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** A través de la interfaz pública del módulo Plazos. */
@Component
class PlazosAdapter implements PlazosPort {

    private final RegistroPlazos registro;

    PlazosAdapter(RegistroPlazos registro) {
        this.registro = registro;
    }

    @Override
    public void sincronizar(Contacto c, SituacionResidencia s) {
        Residencia vigente = s.vigente().orElse(null);
        var datos = c.datos();
        String apellidos = String.join(" ", java.util.stream.Stream.of(datos.apellido1(), datos.apellido2())
                .filter(java.util.Objects::nonNull).toList());
        String nombre = apellidos.isEmpty() ? datos.nombre() : apellidos + ", " + datos.nombre();
        registro.sincronizar(new SituacionContacto(
                c.id(),
                c.codigo(),
                nombre,
                datos.documento() == null ? null : datos.documento().numero(),
                datos.colaboradorId() == null ? null : datos.colaboradorId().valor(),
                c.estaEnPapelera(),
                datos.esPersonaJuridica(),
                datos.residente(),
                datos.regimen(),
                vigente == null ? null : vigente.tipo(),
                vigente == null ? null : vigente.fechaCaducidad(),
                vigente == null ? null : vigente.presentadaEl(),
                s.siguienteTipo(),
                s.fechaResidenciaInicial(),
                s.supuestoNacionalidad()));
    }

    @Override
    public Map<UUID, PlazosContacto> plazosDe(Collection<UUID> contactos) {
        Map<UUID, PlazosContacto> resultado = new LinkedHashMap<>();
        registro.consultarPlazosDeContactos(contactos).forEach((id, p) ->
                resultado.put(id, new PlazosContacto(vista(p.renovacion()), vista(p.nacionalidad()))));
        return resultado;
    }

    private static PlazoVista vista(FilaPlazo f) {
        return f == null ? null : new PlazoVista(f.estado(), f.estadoEtiqueta(), f.claveRegla(), f.aviso(),
                f.apertura(), f.vencimiento(), f.limiteSinProrroga(), f.limite(), f.presentadaEl(), f.siguienteHito(),
                f.dias(), f.calendarioConfirmado(), f.fundamento());
    }
}
