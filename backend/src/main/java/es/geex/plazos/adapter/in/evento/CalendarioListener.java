package es.geex.plazos.adapter.in.evento;

import es.geex.calendario.domain.evento.CalendarioModificado;
import es.geex.compartido.adapter.contexto.ContextoEjecucion;
import es.geex.plazos.application.port.in.RecalcularPlazosUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Síncrono, en la misma transacción que el cambio de festivo: un límite que caía en un día que ahora es
 * festivo pasa al siguiente hábil en el mismo momento (y al revés). Un festivo nacional o autonómico afecta a
 * todos los despachos, por eso se recalcula en modo sistema.
 */
@Component
class CalendarioListener {

    private final RecalcularPlazosUseCase recalcular;

    CalendarioListener(RecalcularPlazosUseCase recalcular) {
        this.recalcular = recalcular;
    }

    @EventListener
    void alCambiarCalendario(CalendarioModificado evento) {
        if (evento.afectaATodos()) {
            ContextoEjecucion.comoSistema(recalcular::recalcularTodos);
        } else {
            recalcular.recalcular(evento.despachoId());
        }
    }
}
