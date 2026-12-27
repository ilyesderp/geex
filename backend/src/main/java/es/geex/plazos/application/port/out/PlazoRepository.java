package es.geex.plazos.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.FiltroPlazos;
import es.geex.plazos.domain.Plazo;
import es.geex.plazos.domain.TipoPlazo;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface PlazoRepository {

    Optional<Plazo> buscar(DespachoId despacho, UUID contactoId, TipoPlazo tipo);

    /** Inserta o sustituye el plazo de ese contacto y tipo. */
    void guardar(DespachoId despacho, Plazo plazo);

    void guardarTodos(DespachoId despacho, Collection<Plazo> plazos);

    void eliminar(DespachoId despacho, UUID contactoId, TipoPlazo tipo);

    List<Plazo> listarDeContactos(DespachoId despacho, Collection<UUID> contactos);

    /** Todos los plazos del despacho, para recalcularlos tras un cambio de reglas o de calendario. */
    List<Plazo> listarTodos(DespachoId despacho);

    /**
     * Página filtrada y ordenada con el estado de {@code hoy}, fuera de la papelera.
     *
     * @param soloColaborador si no es {@code null}, solo los contactos que aportó ese colaborador
     */
    Pagina buscar(DespachoId despacho, FiltroPlazos filtro, LocalDate hoy, UsuarioId soloColaborador, int desde,
                  int limite);

    /** Número de plazos de cada tipo y estado de {@code hoy}, fuera de la papelera: clave «TIPO:ESTADO». */
    Map<String, Long> contarPorEstado(DespachoId despacho, LocalDate hoy, UsuarioId soloColaborador);

    /** Despachos con algún plazo (para recalcular tras cambiar un festivo nacional o autonómico). */
    List<DespachoId> despachosConPlazos();

    record Pagina(List<Plazo> plazos, long total) {
    }
}
