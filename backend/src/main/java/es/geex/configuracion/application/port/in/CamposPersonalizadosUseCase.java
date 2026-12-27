package es.geex.configuracion.application.port.in;

import es.geex.configuracion.domain.EntidadPersonalizable;
import es.geex.configuracion.domain.TipoCampo;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Campos propios de cada despacho en sus fichas (Configuración → Campos personalizados). */
public interface CamposPersonalizadosUseCase {

    List<CampoVista> listarCampos(EntidadPersonalizable entidad, boolean incluirInactivos);

    CampoVista crearCampo(EntidadPersonalizable entidad, String etiqueta, TipoCampo tipo, List<String> opciones);

    CampoVista modificarCampo(EntidadPersonalizable entidad, UUID id, String etiqueta, List<String> opciones,
                              boolean activo, long version);

    List<CampoVista> reordenarCampos(EntidadPersonalizable entidad, List<UUID> idsEnOrden);

    /**
     * Comprueba los valores de los campos de una ficha y los devuelve normalizados, sin los vacíos. Solo
     * admite campos activos del despacho; los valores de campos desactivados que ya tenía la ficha se
     * conservan tal cual ({@code anteriores}).
     */
    Map<String, Object> validarValores(EntidadPersonalizable entidad, Map<String, Object> valores,
                                       Map<String, Object> anteriores);

    record CampoVista(UUID id, String clave, String etiqueta, TipoCampo tipo, String tipoEtiqueta,
                      List<String> opciones, int orden, boolean activo, long version) {
    }
}
