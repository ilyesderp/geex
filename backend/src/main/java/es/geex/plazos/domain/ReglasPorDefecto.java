package es.geex.plazos.domain;

import java.util.List;

/**
 * Reglas iniciales de cada despacho, sacadas de los textos consolidados del BOE (consultados el 20/10/2026).
 * El despacho puede cambiarlas en Configuración → Reglas de plazos y volver a estas.
 *
 * <p>Los avisos (90 días; 60 en régimen comunitario) son los del documento de requisitos (págs. 21-22);
 * el inicio y el final de la presentación, los de la norma de cada régimen.
 */
public final class ReglasPorDefecto {

    private static final String RD_1155 = "RD 1155/2024: se solicita durante los dos meses previos a la caducidad "
            + "o dentro de los tres meses posteriores, sin perjuicio de la sanción (arts. 64.1, 71.1 y 80.1, "
            + "entre otros). Si el último día es inhábil, pasa al primer hábil siguiente (art. 30.5 Ley 39/2015).";

    public static final List<ReglaRenovacion> RENOVACION = List.of(
            new ReglaRenovacion("GENERAL", Duracion.dias(90), Duracion.meses(2), Duracion.meses(3), RD_1155),
            new ReglaRenovacion("COMUNITARIO", Duracion.dias(60), Duracion.meses(1), Duracion.meses(3),
                    "RD 240/2007, art. 11.1: la tarjeta de residencia permanente se solicita durante el mes "
                            + "anterior a la caducidad de la tarjeta o dentro de los tres meses posteriores, sin "
                            + "perjuicio de la sanción. Si el último día es inhábil, pasa al primer hábil "
                            + "siguiente (art. 30.5 Ley 39/2015)."),
            new ReglaRenovacion("INVERSORES", Duracion.dias(90), null, Duracion.habiles(90),
                    "Ley 14/2013, art. 76.3: la ley no fija desde cuándo se solicita, y la validez se prorroga si "
                            + "se solicita «en los noventa días posteriores» a la caducidad. Los días sin más son "
                            + "hábiles (art. 30.2 Ley 39/2015)."),
            new ReglaRenovacion("PROTECCION_INTERNACIONAL", Duracion.dias(90), null, null,
                    "La protección internacional se rige por la Ley 12/2009, que no fija un plazo de renovación "
                            + "como el del RD 1155/2024: por prudencia, el límite es la propia caducidad. Ajústalo "
                            + "si en tu oficina se aplica otro."),
            new ReglaRenovacion("OTROS", Duracion.dias(90), Duracion.meses(2), Duracion.meses(3), RD_1155));

    /** Régimen cuyas reglas se aplican si el contacto no tiene régimen o tiene uno añadido por el despacho. */
    public static final String REGIMEN_SIN_REGLA = "OTROS";

    private static final String CC_22_1 = "Código Civil, art. 22.1. Residencia legal, continuada e inmediatamente "
            + "anterior a la petición (art. 22.3), contada de fecha a fecha (art. 5.1).";
    private static final String CC_22_2 = "Código Civil, art. 22.2 %s). Residencia legal, continuada e "
            + "inmediatamente anterior a la petición (art. 22.3), contada de fecha a fecha (art. 5.1).";

    public static final List<ReglaNacionalidad> NACIONALIDAD = List.of(
            nacionalidad("GENERAL_10", 10, CC_22_1),
            nacionalidad("REFUGIADO_5", 5, CC_22_1),
            nacionalidad("IBEROAMERICA_2", 2, CC_22_1),
            nacionalidad("NACIDO_ESPANA_1", 1, CC_22_2.formatted("a")),
            nacionalidad("OPCION_NO_EJERCIDA_1", 1, CC_22_2.formatted("b")),
            nacionalidad("TUTELA_1", 1, CC_22_2.formatted("c")),
            nacionalidad("MATRIMONIO_1", 1, CC_22_2.formatted("d")),
            nacionalidad("VIUDEDAD_1", 1, CC_22_2.formatted("e")),
            nacionalidad("ASCENDENCIA_ESPANOLA_1", 1, CC_22_2.formatted("f")));

    private ReglasPorDefecto() {
    }

    private static ReglaNacionalidad nacionalidad(String supuesto, int anios, String fundamento) {
        return new ReglaNacionalidad(supuesto, Duracion.anios(anios), Duracion.meses(3), fundamento);
    }

    public static ReglaRenovacion renovacion(String regimen) {
        return RENOVACION.stream().filter(r -> r.regimen().equals(regimen)).findFirst().orElse(null);
    }

    public static ReglaNacionalidad nacionalidad(String supuesto) {
        return NACIONALIDAD.stream().filter(r -> r.supuesto().equals(supuesto)).findFirst().orElse(null);
    }
}
