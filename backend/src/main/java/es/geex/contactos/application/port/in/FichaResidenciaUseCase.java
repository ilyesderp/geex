package es.geex.contactos.application.port.in;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Apartados «Residencia» y «Nacionalidad» de la ficha (págs. 19-26). */
public interface FichaResidenciaUseCase {

    ResidenciaVista obtenerResidencia(UUID contactoId);

    /** Guarda (o corrige) la tarjeta vigente, la siguiente residencia y el inicio de la residencia legal. */
    ResidenciaVista guardarResidencia(UUID contactoId, EntradaResidencia entrada);

    /** La renovación se concedió: la tarjeta vigente pasa al histórico. */
    ResidenciaVista registrarRenovacionConcedida(UUID contactoId, EntradaRenovacion entrada);

    ResidenciaVista marcarRenovacionPresentada(UUID contactoId, LocalDate fecha);

    ResidenciaVista anularRenovacionPresentada(UUID contactoId);

    ResidenciaVista guardarNacionalidad(UUID contactoId, String supuesto, String segundoApellido);

    record EntradaResidencia(String tipo, LocalDate fechaConcesion, LocalDate fechaCaducidad, String siguienteTipo,
                             LocalDate fechaResidenciaInicial) {
    }

    record EntradaRenovacion(String tipo, LocalDate fechaConcesion, LocalDate fechaCaducidad, String siguienteTipo) {
    }

    /**
     * @param residente  si el contacto está marcado como residente en España
     * @param apellido2  segundo apellido actual (vacío: «al hacerse españoles los que tienen un solo apellido
     *                   están obligados a ponerse otro», pág. 26)
     */
    record ResidenciaVista(
            UUID contactoId,
            boolean residente,
            boolean personaJuridica,
            String regimen,
            String apellido2,
            TarjetaVista actual,
            List<TarjetaVista> historico,
            String siguienteTipo,
            LocalDate fechaResidenciaInicial,
            String supuestoNacionalidad,
            String segundoApellidoNacionalidad,
            PlazoVista renovacion,
            PlazoVista nacionalidad,
            boolean puedeEditar) {
    }

    record TarjetaVista(UUID id, String tipo, LocalDate fechaConcesion, LocalDate fechaCaducidad,
                        LocalDate presentadaEl) {
    }

    /**
     * Fechas calculadas por el módulo Plazos.
     *
     * @param claveRegla régimen o supuesto cuya regla se aplicó
     * @param vencimiento caducidad de la tarjeta, o primer día para pedir la nacionalidad
     */
    record PlazoVista(String estado, String estadoEtiqueta, String claveRegla, LocalDate aviso, LocalDate apertura,
                      LocalDate vencimiento, LocalDate limiteSinProrroga, LocalDate limite, LocalDate presentadaEl,
                      LocalDate siguienteHito, Long dias, boolean calendarioConfirmado, String fundamento) {
    }
}
