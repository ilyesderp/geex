package es.geex.contactos.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.contactos.domain.SituacionResidencia;
import java.util.UUID;

public interface ResidenciaRepository {

    /**
     * Residencia y nacionalidad del contacto, bloqueando su fila hasta el final de la transacción: dos personas
     * que registran a la vez una renovación del mismo cliente no pueden dejar dos tarjetas vigentes.
     */
    SituacionResidencia cargarParaModificar(DespachoId despacho, UUID contactoId);

    SituacionResidencia cargar(DespachoId despacho, UUID contactoId);

    void guardar(DespachoId despacho, SituacionResidencia situacion);
}
