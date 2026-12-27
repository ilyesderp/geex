package es.geex.plazos.application.port.in;

import es.geex.plazos.domain.TipoPlazo;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Renovaciones, Nacionalidades y Plazos: listados del modelo de lectura y resumen de la pantalla de inicio. */
public interface ConsultaPlazosUseCase {

    int LIMITE_TRAMO = 500;

    PaginaPlazos listarPlazos(FiltroPlazos filtro, int desde, int limite);

    ResumenPlazos consultarResumen();

    /**
     * @param tipos   vacío: todos
     * @param estados nombres de {@code EstadoRenovacion} o {@code EstadoNacionalidad}; vacío: todos
     * @param reglas  regímenes o supuestos; vacío: todos
     * @param anios   años de la fecha de vencimiento (caducidad o fecha posible de la nacionalidad); vacío: todos
     * @param meses   meses (1-12) de esa fecha; vacío: todos
     */
    record FiltroPlazos(String busqueda, Set<TipoPlazo> tipos, Set<String> estados, Set<String> reglas,
                        Set<Integer> anios, Set<Integer> meses, Orden orden, boolean descendente) {

        public FiltroPlazos {
            tipos = tipos == null ? Set.of() : Set.copyOf(tipos);
            estados = estados == null ? Set.of() : Set.copyOf(estados);
            reglas = reglas == null ? Set.of() : Set.copyOf(reglas);
            anios = anios == null ? Set.of() : Set.copyOf(anios);
            meses = meses == null ? Set.of() : Set.copyOf(meses);
            orden = orden == null ? Orden.SIGUIENTE_HITO : orden;
        }
    }

    enum Orden { SIGUIENTE_HITO, VENCIMIENTO, AVISO, LIMITE, NOMBRE, CODIGO }

    record PaginaPlazos(List<FilaPlazo> filas, long total) {
    }

    /**
     * Un plazo con su estado de hoy.
     *
     * @param claveRegla       régimen (renovación) o supuesto (nacionalidad)
     * @param fechaBase        caducidad de la tarjeta, o inicio de la residencia legal
     * @param vencimiento      caducidad, o primer día en que puede pedir la nacionalidad
     * @param siguienteHito    fecha del próximo paso ({@code null} si ya no queda ninguno)
     * @param dias             días hasta ese paso (negativos si ya pasó)
     * @param fundamento       norma en la que se basan las fechas
     */
    record FilaPlazo(
            UUID id,
            UUID contactoId,
            TipoPlazo tipo,
            int codigo,
            String nombre,
            String documento,
            String claveRegla,
            String tipoResidencia,
            String siguienteTipo,
            LocalDate fechaBase,
            LocalDate aviso,
            LocalDate apertura,
            LocalDate vencimiento,
            LocalDate limiteSinProrroga,
            LocalDate limite,
            LocalDate presentadaEl,
            boolean calendarioConfirmado,
            String estado,
            String estadoEtiqueta,
            LocalDate siguienteHito,
            Long dias,
            String fundamento) {
    }

    /** Recuentos para la pantalla de inicio. */
    record ResumenPlazos(long renovacionesAvisar, long renovacionesEnPlazo, long renovacionesCaducadas,
                         long nacionalidadesAvisar, long nacionalidadesPuedenSolicitarla) {
    }
}
