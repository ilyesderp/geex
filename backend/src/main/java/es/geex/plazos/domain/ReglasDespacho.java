package es.geex.plazos.domain;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Las reglas que se aplican en un despacho: las que ha cambiado y, para lo demás, las de la norma.
 *
 * <p>Un régimen sin regla propia (sin régimen, o uno añadido por el despacho a la lista) usa la de «Otros».
 * Un supuesto de nacionalidad añadido por el despacho usa la del caso general (10 años): la fecha más
 * tardía, para no avisar antes de tiempo.
 */
public final class ReglasDespacho {

    public static final String SUPUESTO_SIN_REGLA = "GENERAL_10";

    private final Map<String, ReglaRenovacion> renovacion;
    private final Map<String, ReglaNacionalidad> nacionalidad;

    public ReglasDespacho(Iterable<ReglaRenovacion> renovacion, Iterable<ReglaNacionalidad> nacionalidad) {
        this.renovacion = mapa(renovacion, ReglaRenovacion::regimen);
        this.nacionalidad = mapa(nacionalidad, ReglaNacionalidad::supuesto);
    }

    public static ReglasDespacho porDefecto() {
        return new ReglasDespacho(java.util.List.of(), java.util.List.of());
    }

    public ReglaRenovacion renovacion(String regimen) {
        if (regimen != null) {
            ReglaRenovacion propia = renovacion.get(regimen);
            if (propia != null) {
                return propia;
            }
            ReglaRenovacion legal = ReglasPorDefecto.renovacion(regimen);
            if (legal != null) {
                return legal;
            }
        }
        return renovacion.getOrDefault(ReglasPorDefecto.REGIMEN_SIN_REGLA,
                ReglasPorDefecto.renovacion(ReglasPorDefecto.REGIMEN_SIN_REGLA));
    }

    public ReglaNacionalidad nacionalidad(String supuesto) {
        ReglaNacionalidad propia = nacionalidad.get(supuesto);
        if (propia != null) {
            return propia;
        }
        ReglaNacionalidad legal = ReglasPorDefecto.nacionalidad(supuesto);
        if (legal != null) {
            return legal;
        }
        return nacionalidad.getOrDefault(SUPUESTO_SIN_REGLA, ReglasPorDefecto.nacionalidad(SUPUESTO_SIN_REGLA));
    }

    public boolean renovacionModificada(String regimen) {
        return renovacion.containsKey(regimen);
    }

    public boolean nacionalidadModificada(String supuesto) {
        return nacionalidad.containsKey(supuesto);
    }

    private static <T> Map<String, T> mapa(Iterable<T> reglas, Function<T, String> clave) {
        return java.util.stream.StreamSupport.stream(reglas.spliterator(), false)
                .collect(Collectors.toUnmodifiableMap(clave, Function.identity()));
    }
}
