package es.geex.plazos.domain;

import es.geex.compartido.domain.ReglaNegocioException;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Cuándo avisar y cuándo presentar la renovación de una tarjeta, según el régimen del cliente.
 *
 * @param regimen    código del régimen (lista desplegable REGIMEN)
 * @param aviso      antelación con la que se avisa al cliente ("90 días naturales antes", pág. 21)
 * @param apertura   desde cuánto antes de la caducidad admite la ley la solicitud, o {@code null} si la ley
 *                   no fija un inicio (se puede presentar mientras la tarjeta está vigente)
 * @param posterior  cuánto después de la caducidad se admite aún (con posible sanción), o {@code null} si
 *                   no hay plazo posterior: el límite es la propia caducidad
 * @param fundamento la norma de la que salen los valores
 */
public record ReglaRenovacion(String regimen, Duracion aviso, Duracion apertura, Duracion posterior,
                              String fundamento) {

    public ReglaRenovacion {
        Objects.requireNonNull(regimen);
        Objects.requireNonNull(aviso);
        fundamento = fundamento == null || fundamento.isBlank() ? null : fundamento.strip();
        if (fundamento != null && fundamento.length() > 500) {
            throw new ReglaNegocioException("FUNDAMENTO_LARGO", "El fundamento es demasiado largo");
        }
        if (aviso.unidad() == UnidadPlazo.ANIOS || apertura != null && apertura.unidad() == UnidadPlazo.ANIOS
                || posterior != null && posterior.unidad() == UnidadPlazo.ANIOS) {
            throw new ReglaNegocioException("UNIDAD_NO_VALIDA", "Las renovaciones se cuentan en días o meses");
        }
    }

    /** Las fechas de la renovación de una tarjeta que caduca el día {@code caducidad}. */
    public PlazoRenovacion calcular(LocalDate caducidad, CalendarioPlazos calendario) {
        LocalDate fechaAviso = Computo.restar(caducidad, aviso, calendario);
        LocalDate fechaApertura = apertura == null ? null : Computo.restar(caducidad, apertura, calendario);
        if (posterior == null) {
            return new PlazoRenovacion(fechaAviso, fechaApertura, caducidad, caducidad, caducidad,
                    calendario.confirmado(caducidad));
        }
        Computo.Vencimiento limite = Computo.limite(caducidad, posterior, calendario);
        return new PlazoRenovacion(fechaAviso, fechaApertura, caducidad, limite.sinProrroga(), limite.fecha(),
                limite.calendarioConfirmado());
    }
}
