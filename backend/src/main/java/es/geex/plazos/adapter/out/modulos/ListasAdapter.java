package es.geex.plazos.adapter.out.modulos;

import es.geex.configuracion.application.port.in.CatalogosUseCase;
import es.geex.configuracion.domain.TipoCatalogo;
import es.geex.plazos.application.port.out.ListasPort;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class ListasAdapter implements ListasPort {

    private final CatalogosUseCase catalogos;

    ListasAdapter(CatalogosUseCase catalogos) {
        this.catalogos = catalogos;
    }

    @Override
    public List<Valor> regimenes() {
        return valores(TipoCatalogo.REGIMEN);
    }

    @Override
    public List<Valor> supuestosNacionalidad() {
        return valores(TipoCatalogo.SUPUESTO_NACIONALIDAD);
    }

    private List<Valor> valores(TipoCatalogo tipo) {
        return catalogos.listarValores(tipo, false).stream().map(v -> new Valor(v.codigo(), v.etiqueta())).toList();
    }
}
