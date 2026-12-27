package es.geex.plazos.domain;

import es.geex.compartido.domain.ReglaNegocioException;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Años de residencia legal y continuada que exige cada supuesto de nacionalidad por residencia (art. 22
 * del Código Civil) y con cuánta antelación se avisa.
 *
 * @param supuesto   código del supuesto (lista desplegable SUPUESTO_NACIONALIDAD)
 * @param requisito  residencia exigida, normalmente en años
 * @param aviso      antelación del aviso al cliente
 * @param fundamento la norma de la que salen los valores
 */
public record ReglaNacionalidad(String supuesto, Duracion requisito, Duracion aviso, String fundamento) {

    public ReglaNacionalidad {
        Objects.requireNonNull(supuesto);
        Objects.requireNonNull(requisito);
        Objects.requireNonNull(aviso);
        fundamento = fundamento == null || fundamento.isBlank() ? null : fundamento.strip();
        if (fundamento != null && fundamento.length() > 500) {
            throw new ReglaNegocioException("FUNDAMENTO_LARGO", "El fundamento es demasiado largo");
        }
        if (requisito.cantidad() == 0) {
            throw new ReglaNegocioException("DURACION_NO_VALIDA", "Indica los años de residencia exigidos");
        }
    }

    /**
     * Fechas desde el inicio de la residencia legal. La fecha posible no se mueve a un día hábil: no es el
     * fin de un plazo sino el primer día en que se cumplen los años (de fecha a fecha, art. 5.1 CC).
     */
    public PlazoNacionalidad calcular(LocalDate inicioResidencia, CalendarioPlazos calendario) {
        LocalDate posible = Computo.sumar(inicioResidencia, requisito, calendario);
        return new PlazoNacionalidad(Computo.restar(posible, aviso, calendario), posible);
    }
}
