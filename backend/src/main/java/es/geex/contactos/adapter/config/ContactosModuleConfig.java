package es.geex.contactos.adapter.config;

import es.geex.compartido.adapter.transaccion.CasosDeUso;
import es.geex.compartido.application.AlmacenArchivos;
import es.geex.compartido.application.ContextoUsuario;
import es.geex.compartido.application.PublicadorEventos;
import es.geex.contactos.application.port.in.ContactosUseCase;
import es.geex.contactos.application.port.in.FichaContactoUseCase;
import es.geex.contactos.application.port.in.FichaResidenciaUseCase;
import es.geex.contactos.application.port.in.ListadoContactosUseCase;
import es.geex.contactos.application.port.out.ConfiguracionPort;
import es.geex.contactos.application.port.out.ConsentimientoRepository;
import es.geex.contactos.application.port.out.ContactoRepository;
import es.geex.contactos.application.port.out.ContadorRepository;
import es.geex.contactos.application.port.out.NotaRepository;
import es.geex.contactos.application.port.out.PlazosPort;
import es.geex.contactos.application.port.out.ResidenciaRepository;
import es.geex.contactos.application.port.out.UsuariosPort;
import es.geex.contactos.application.port.out.VinculoRepository;
import es.geex.contactos.application.service.ContactosService;
import es.geex.contactos.application.service.FichaContactoService;
import es.geex.contactos.application.service.FichaResidenciaService;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.util.unit.DataSize;

@Configuration(proxyBeanMethods = false)
class ContactosModuleConfig {

    @Bean(defaultCandidate = false)
    ContactosService contactosService(ContactoRepository contactos, ContadorRepository contadores,
                                      ConsentimientoRepository consentimientos, ConfiguracionPort configuracion,
                                      UsuariosPort usuarios, AlmacenArchivos almacen,
                                      ResidenciaRepository residencias, PlazosPort plazos, ContextoUsuario contexto,
                                      PublicadorEventos eventos, Clock reloj) {
        return new ContactosService(contactos, contadores, consentimientos, configuracion, usuarios, almacen,
                residencias, plazos, contexto, eventos, reloj);
    }

    @Bean
    ContactosUseCase contactosUseCase(@Qualifier("contactosService") ContactosService s,
                                      PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(ContactosUseCase.class, s, tx);
    }

    @Bean
    ListadoContactosUseCase listadoContactosUseCase(@Qualifier("contactosService") ContactosService s,
                                                    PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(ListadoContactosUseCase.class, s, tx);
    }

    @Bean
    FichaResidenciaUseCase fichaResidenciaUseCase(ContactoRepository contactos, ResidenciaRepository residencias,
                                                  ConfiguracionPort configuracion, PlazosPort plazos,
                                                  ContextoUsuario contexto, PublicadorEventos eventos, Clock reloj,
                                                  PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(FichaResidenciaUseCase.class, new FichaResidenciaService(contactos,
                residencias, configuracion, plazos, contexto, eventos, reloj), tx);
    }

    @Bean
    FichaContactoUseCase fichaContactoUseCase(ContactoRepository contactos, NotaRepository notas,
                                              VinculoRepository vinculos, ConsentimientoRepository consentimientos,
                                              ConfiguracionPort configuracion, UsuariosPort usuarios,
                                              AlmacenArchivos almacen, ContextoUsuario contexto,
                                              PublicadorEventos eventos, Clock reloj,
                                              @Value("${geex.almacen.tamano-maximo:10MB}") DataSize tamanoMaximo,
                                              PlatformTransactionManager tx) {
        return CasosDeUso.transaccional(FichaContactoUseCase.class, new FichaContactoService(contactos, notas,
                vinculos, consentimientos, configuracion, usuarios, almacen, contexto, eventos, reloj,
                tamanoMaximo.toBytes()), tx);
    }
}
