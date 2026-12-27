package es.geex.contactos.adapter.out.modulos;

import es.geex.configuracion.application.port.in.CamposPersonalizadosUseCase;
import es.geex.configuracion.application.port.in.CatalogosUseCase;
import es.geex.configuracion.application.port.in.CatalogosUseCase.ValorVista;
import es.geex.configuracion.domain.EntidadPersonalizable;
import es.geex.configuracion.domain.TipoCatalogo;
import es.geex.contactos.application.port.out.ConfiguracionPort;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Listas desplegables y campos personalizados, a través de la interfaz pública del módulo Configuración. */
@Component
class ConfiguracionAdapter implements ConfiguracionPort {

    private final CatalogosUseCase catalogos;
    private final CamposPersonalizadosUseCase campos;

    ConfiguracionAdapter(CatalogosUseCase catalogos, CamposPersonalizadosUseCase campos) {
        this.catalogos = catalogos;
        this.campos = campos;
    }

    @Override
    public Map<String, Boolean> codigos(Lista lista) {
        Map<String, Boolean> resultado = new LinkedHashMap<>();
        for (ValorVista valor : catalogos.listarValores(TipoCatalogo.valueOf(lista.name()), true)) {
            resultado.put(valor.codigo(), valor.activo());
        }
        return resultado;
    }

    @Override
    public Map<String, Object> validarCampos(Map<String, Object> valores, Map<String, Object> anteriores) {
        return campos.validarValores(EntidadPersonalizable.CONTACTO, valores, anteriores);
    }
}
