package es.geex.plazos.domain;

/** Unidades en que se expresa un plazo (art. 30 Ley 39/2015; los años, art. 5 del Código Civil). */
public enum UnidadPlazo {
    DIAS_HABILES("día hábil", "días hábiles"),
    DIAS_NATURALES("día natural", "días naturales"),
    MESES("mes", "meses"),
    ANIOS("año", "años");

    private final String singular;
    private final String plural;

    UnidadPlazo(String singular, String plural) {
        this.singular = singular;
        this.plural = plural;
    }

    public String nombre(int cantidad) {
        return cantidad == 1 ? singular : plural;
    }
}
