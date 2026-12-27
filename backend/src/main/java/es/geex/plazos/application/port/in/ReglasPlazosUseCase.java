package es.geex.plazos.application.port.in;

import es.geex.plazos.domain.Duracion;
import java.util.List;

/** Configuración → Reglas de plazos: avisos y plazos de renovación por régimen y años de nacionalidad. */
public interface ReglasPlazosUseCase {

    ReglasVista obtenerReglas();

    /** Cambia la regla de un régimen y recalcula todos los plazos del despacho. */
    ReglasVista guardarReglaRenovacion(String regimen, Duracion aviso, Duracion apertura, Duracion posterior,
                                       String fundamento);

    /** Vuelve a los valores de la norma. */
    ReglasVista restablecerReglaRenovacion(String regimen);

    ReglasVista guardarReglaNacionalidad(String supuesto, Duracion requisito, Duracion aviso, String fundamento);

    ReglasVista restablecerReglaNacionalidad(String supuesto);

    record ReglasVista(List<ReglaRenovacionVista> renovacion, List<ReglaNacionalidadVista> nacionalidad,
                       boolean puedeEditar) {
    }

    /**
     * @param modificada {@code true} si el despacho la ha cambiado (se puede restablecer)
     * @param heredada   régimen cuya regla aplica porque este no tiene una propia ({@code null} si la tiene)
     */
    record ReglaRenovacionVista(String regimen, String etiqueta, Duracion aviso, Duracion apertura,
                                Duracion posterior, String fundamento, boolean modificada, String heredada) {
    }

    record ReglaNacionalidadVista(String supuesto, String etiqueta, Duracion requisito, Duracion aviso,
                                  String fundamento, boolean modificada, String heredada) {
    }
}
