package es.geex.plazos.adapter.config;

import es.geex.compartido.adapter.transaccion.CasosDeUso;
import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.application.PublicadorEventos;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase;
import es.geex.plazos.application.port.in.RecalcularPlazosUseCase;
import es.geex.plazos.application.port.in.RegistroPlazos;
import es.geex.plazos.application.port.in.ReglasPlazosUseCase;
import es.geex.plazos.application.port.out.CalendarioPort;
import es.geex.plazos.application.port.out.ListasPort;
import es.geex.plazos.application.port.out.PlazoRepository;
import es.geex.plazos.application.port.out.ReglaRepository;
import es.geex.plazos.application.service.PlazosService;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration(proxyBeanMethods = false)
class PlazosModuleConfig {

    @Bean(defaultCandidate = false)
    PlazosService plazosService(PlazoRepository plazos, ReglaRepository reglas, CalendarioPort calendario,
                                ListasPort listas, ContextoUsuario contexto, PublicadorEventos eventos, Clock reloj) {
        return new PlazosService(plazos, reglas, calendario, listas, contexto, eventos, reloj);
    }

    @Bean
    RegistroPlazos registroPlazos(@Qualifier("plazosService") PlazosService s, PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(RegistroPlazos.class, s, tx);
    }

    @Bean
    ConsultaPlazosUseCase consultaPlazosUseCase(@Qualifier("plazosService") PlazosService s,
                                                PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(ConsultaPlazosUseCase.class, s, tx);
    }

    @Bean
    ReglasPlazosUseCase reglasPlazosUseCase(@Qualifier("plazosService") PlazosService s,
                                            PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(ReglasPlazosUseCase.class, s, tx);
    }

    @Bean
    RecalcularPlazosUseCase recalcularPlazosUseCase(@Qualifier("plazosService") PlazosService s,
                                                    PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(RecalcularPlazosUseCase.class, s, tx);
    }
}
