package es.geex.configuracion.application.service;

import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.application.PublicadorEventos;
import es.geex.compartido.domain.ConflictoEdicionException;
import es.geex.compartido.domain.NoEncontradoException;
import es.geex.compartido.domain.Permiso;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.configuracion.application.port.in.CamposPersonalizadosUseCase;
import es.geex.configuracion.application.port.out.CampoPersonalizadoRepository;
import es.geex.configuracion.domain.CampoPersonalizado;
import es.geex.configuracion.domain.EntidadPersonalizable;
import es.geex.configuracion.domain.TipoCampo;
import es.geex.configuracion.domain.evento.CampoPersonalizadoModificado;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class CamposPersonalizadosService implements CamposPersonalizadosUseCase {

    private final CampoPersonalizadoRepository campos;
    private final ContextoUsuario contexto;
    private final PublicadorEventos eventos;
    private final Clock reloj;

    public CamposPersonalizadosService(CampoPersonalizadoRepository campos, ContextoUsuario contexto,
                                       PublicadorEventos eventos, Clock reloj) {
        this.campos = campos;
        this.contexto = contexto;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Override
    public List<CampoVista> listarCampos(EntidadPersonalizable entidad, boolean incluirInactivos) {
        return campos.listar(contexto.despachoId(), entidad).stream()
                .filter(c -> incluirInactivos || c.activo())
                .map(CamposPersonalizadosService::aVista)
                .toList();
    }

    @Override
    public CampoVista crearCampo(EntidadPersonalizable entidad, String etiqueta, TipoCampo tipo,
                                 List<String> opciones) {
        contexto.exigir(Permiso.CONFIGURACION_GESTIONAR);
        List<CampoPersonalizado> existentes = campos.listar(contexto.despachoId(), entidad);
        if (existentes.size() >= CampoPersonalizado.MAXIMO_POR_ENTIDAD) {
            throw new ReglaNegocioException("DEMASIADOS_CAMPOS",
                    "Se pueden crear como máximo " + CampoPersonalizado.MAXIMO_POR_ENTIDAD + " campos en "
                            + entidad.nombre() + ". Desactiva o reutiliza alguno de los existentes");
        }
        comprobarNombreLibre(existentes, etiqueta, null);
        int orden = existentes.stream().mapToInt(CampoPersonalizado::orden).max().orElse(0) + 1;
        var claves = existentes.stream().map(CampoPersonalizado::clave).collect(Collectors.toSet());
        CampoPersonalizado campo = CampoPersonalizado.nuevo(contexto.despachoId(), entidad, tipo, etiqueta, opciones,
                orden, claves);
        campos.guardar(campo);
        publicar(entidad, campo.id(), "creado «" + campo.etiqueta() + "» (" + tipo.etiqueta().toLowerCase() + ")");
        return aVista(campo);
    }

    @Override
    public CampoVista modificarCampo(EntidadPersonalizable entidad, UUID id, String etiqueta, List<String> opciones,
                                     boolean activo, long version) {
        contexto.exigir(Permiso.CONFIGURACION_GESTIONAR);
        List<CampoPersonalizado> existentes = campos.listar(contexto.despachoId(), entidad);
        CampoPersonalizado campo = existentes.stream().filter(c -> c.id().equals(id)).findFirst()
                .orElseThrow(CamposPersonalizadosService::noEncontrado);
        if (campo.version() != version) {
            throw new ConflictoEdicionException();
        }
        comprobarNombreLibre(existentes, etiqueta, id);
        String anterior = campo.etiqueta();
        boolean estabaActivo = campo.activo();
        campo.modificar(etiqueta, opciones, activo);
        campos.guardar(campo);
        String cambio = "modificado «" + anterior + "»"
                + (anterior.equals(campo.etiqueta()) ? "" : " → «" + campo.etiqueta() + "»")
                + (estabaActivo == activo ? "" : activo ? " (activado)" : " (desactivado)");
        publicar(entidad, id, cambio);
        return aVista(campos.buscar(contexto.despachoId(), id).orElseThrow());
    }

    @Override
    public List<CampoVista> reordenarCampos(EntidadPersonalizable entidad, List<UUID> idsEnOrden) {
        contexto.exigir(Permiso.CONFIGURACION_GESTIONAR);
        Map<UUID, CampoPersonalizado> porId = campos.listar(contexto.despachoId(), entidad).stream()
                .collect(Collectors.toMap(CampoPersonalizado::id, Function.identity()));
        if (idsEnOrden.size() != porId.size() || !porId.keySet().equals(new HashSet<>(idsEnOrden))) {
            throw new ReglaNegocioException("ORDEN_INCOMPLETO", "El nuevo orden debe incluir todos los campos");
        }
        List<CampoPersonalizado> ordenados = new ArrayList<>();
        for (int i = 0; i < idsEnOrden.size(); i++) {
            CampoPersonalizado campo = porId.get(idsEnOrden.get(i));
            campo.moverA(i + 1);
            ordenados.add(campo);
        }
        campos.guardarTodos(ordenados);
        publicar(entidad, null, "nuevo orden");
        return listarCampos(entidad, true);
    }

    @Override
    public Map<String, Object> validarValores(EntidadPersonalizable entidad, Map<String, Object> valores,
                                              Map<String, Object> anteriores) {
        Map<String, CampoPersonalizado> porClave = campos.listar(contexto.despachoId(), entidad).stream()
                .collect(Collectors.toMap(CampoPersonalizado::clave, Function.identity()));
        Map<String, Object> resultado = new LinkedHashMap<>();
        // Los campos desactivados no se editan, pero su valor anterior no se pierde
        if (anteriores != null) {
            anteriores.forEach((clave, valor) -> {
                CampoPersonalizado campo = porClave.get(clave);
                if (campo != null && !campo.activo() && valor != null) {
                    resultado.put(clave, valor);
                }
            });
        }
        if (valores != null) {
            valores.forEach((clave, valor) -> {
                CampoPersonalizado campo = porClave.get(clave);
                if (campo == null || !campo.activo()) {
                    throw new ReglaNegocioException("CAMPO_DESCONOCIDO", "El campo «" + clave + "» no existe o está desactivado");
                }
                Object normalizado = campo.normalizar(valor);
                if (normalizado != null) {
                    resultado.put(clave, normalizado);
                }
            });
        }
        return resultado;
    }

    private static void comprobarNombreLibre(List<CampoPersonalizado> existentes, String etiqueta, UUID excepto) {
        String buscada = etiqueta == null ? "" : etiqueta.strip();
        boolean ocupado = existentes.stream()
                .anyMatch(c -> !c.id().equals(excepto) && c.etiqueta().equalsIgnoreCase(buscada));
        if (ocupado) {
            throw new ReglaNegocioException("CAMPO_DUPLICADO", "Ya existe un campo con ese nombre");
        }
    }

    private void publicar(EntidadPersonalizable entidad, UUID campoId, String cambio) {
        eventos.publicar(new CampoPersonalizadoModificado(contexto.despachoId(), contexto.usuarioId(), entidad,
                campoId, cambio, reloj.instant()));
    }

    private static NoEncontradoException noEncontrado() {
        return new NoEncontradoException("CAMPO_NO_ENCONTRADO", "Campo no encontrado");
    }

    private static CampoVista aVista(CampoPersonalizado c) {
        return new CampoVista(c.id(), c.clave(), c.etiqueta(), c.tipo(), c.tipo().etiqueta(), c.opciones(), c.orden(),
                c.activo(), c.version());
    }
}
