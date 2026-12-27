package es.geex.plazos.adapter.out.modulos;

import es.geex.calendario.application.port.in.ConsultaCalendario;
import es.geex.compartido.domain.DespachoId;
import es.geex.plazos.application.port.out.CalendarioPort;
import es.geex.plazos.domain.CalendarioPlazos;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
class CalendarioAdapter implements CalendarioPort {

    private final ConsultaCalendario calendario;

    CalendarioAdapter(ConsultaCalendario calendario) {
        this.calendario = calendario;
    }

    @Override
    public CalendarioPlazos calendario(DespachoId despacho, LocalDate desde, LocalDate hasta) {
        var dias = calendario.consultarDiasInhabiles(despacho, desde, hasta);
        return new CalendarioPlazos(dias.festivos(), dias.aniosConfirmados());
    }
}
