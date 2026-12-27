package es.geex.plazos.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.geex.compartido.domain.ReglaNegocioException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Cómputo de plazos (art. 30 Ley 39/2015, art. 5 del Código Civil). Los casos de días y meses son los del
 * conjunto de datos abierto plazos-extranjeria-es (MIT), comprobados contra el BOE; los de renovación, los
 * del documento de requisitos (pág. 22) y los del RD 1155/2024 y el RD 240/2007.
 */
class ComputoPlazosTest {

    /** Festivos nacionales de 2026 (BOE-A-2025-23702) y los fijos de 2027 (aún provisional). */
    private static final List<LocalDate> NACIONALES = List.of(
            d("2026-01-01"), d("2026-01-06"), d("2026-04-03"), d("2026-05-01"), d("2026-10-12"),
            d("2026-12-08"), d("2026-12-25"),
            d("2027-01-01"), d("2027-01-06"), d("2027-03-26"), d("2027-10-12"), d("2027-11-01"),
            d("2027-12-06"), d("2027-12-08"));

    private final CalendarioPlazos nacional = new CalendarioPlazos(Set.copyOf(NACIONALES), Set.of(2026));

    private static LocalDate d(String iso) {
        return LocalDate.parse(iso);
    }

    // ── Días y meses ─────────────────────────────────────────────────────────

    @Test
    void meses_de_fecha_a_fecha_y_sin_dia_equivalente_el_ultimo_del_mes() {
        assertThat(Computo.sumar(d("2026-01-31"), Duracion.meses(1), nacional)).isEqualTo(d("2026-02-28"));
        assertThat(Computo.sumar(d("2028-01-31"), Duracion.meses(1), nacional)).isEqualTo(d("2028-02-29"));
        assertThat(Computo.sumar(d("2026-03-31"), Duracion.meses(3), nacional)).isEqualTo(d("2026-06-30"));
    }

    @Test
    void un_limite_en_sabado_seguido_de_festivo_pasa_al_primer_habil() {
        Computo.Vencimiento v = Computo.limite(d("2026-09-10"), Duracion.meses(1), nacional);
        assertThat(v.sinProrroga()).isEqualTo(d("2026-10-10"));
        assertThat(v.fecha()).as("domingo 11 y fiesta nacional el lunes 12").isEqualTo(d("2026-10-13"));
        assertThat(v.prorrogado()).isTrue();
        assertThat(v.calendarioConfirmado()).isTrue();
    }

    @Test
    void dias_habiles_desde_el_dia_siguiente_saltando_fines_de_semana_y_festivos() {
        assertThat(Computo.limite(d("2026-12-03"), Duracion.habiles(5), nacional).fecha()).isEqualTo(d("2026-12-11"));
        assertThat(Computo.limite(d("2026-12-03"), Duracion.habiles(20), nacional).fecha()).isEqualTo(d("2027-01-05"));

        Computo.Vencimiento navidad = Computo.limite(d("2026-12-24"), Duracion.habiles(10), nacional);
        assertThat(navidad.fecha()).isEqualTo(d("2027-01-12"));
        assertThat(navidad.prorrogado()).isFalse();
        assertThat(navidad.calendarioConfirmado()).as("2027 aún es provisional").isFalse();
    }

    @Test
    void los_festivos_de_la_comunidad_y_los_locales_tambien_cuentan() {
        List<LocalDate> conDiada = new ArrayList<>(NACIONALES);
        conDiada.add(d("2026-09-11"));
        CalendarioPlazos cataluna = new CalendarioPlazos(Set.copyOf(conDiada), Set.of(2026));

        assertThat(Computo.sumar(d("2026-09-08"), Duracion.habiles(3), nacional)).isEqualTo(d("2026-09-11"));
        assertThat(Computo.sumar(d("2026-09-08"), Duracion.habiles(3), cataluna)).isEqualTo(d("2026-09-14"));
    }

    @Test
    void restar_no_mueve_la_fecha_aunque_caiga_en_inhabil() {
        assertThat(Computo.restar(d("2027-03-27"), Duracion.dias(60), nacional)).isEqualTo(d("2027-01-26"));
        assertThat(Computo.restar(d("2026-10-13"), Duracion.habiles(1), nacional))
                .as("el lunes 12 es festivo: el hábil anterior es el viernes 9").isEqualTo(d("2026-10-09"));
    }

    @Test
    void duraciones_fuera_de_rango_se_rechazan() {
        assertThatThrownBy(() -> Duracion.meses(-1)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> Duracion.anios(50)).isInstanceOf(ReglaNegocioException.class);
    }

    // ── Renovaciones ─────────────────────────────────────────────────────────

    @Test
    void ejemplo_del_documento_comunitario_avisa_60_dias_antes() {
        // Pág. 22: «si un cliente renueva el 27/03/2027 y tiene régimen comunitario, el aviso debería
        // saltar en la fecha 26/01/2027»
        PlazoRenovacion p = ReglasPorDefecto.renovacion("COMUNITARIO").calcular(d("2027-03-27"), nacional);
        assertThat(p.aviso()).isEqualTo(d("2027-01-26"));
        assertThat(p.apertura()).as("RD 240/2007 art. 11.1: el mes anterior").isEqualTo(d("2027-02-27"));
        assertThat(p.limiteSinProrroga()).isEqualTo(d("2027-06-27"));
        assertThat(p.limite()).as("el 27/06/2027 es domingo").isEqualTo(d("2027-06-28"));
        assertThat(p.calendarioConfirmado()).isFalse();
    }

    @Test
    void regimen_general_aviso_90_dias_apertura_dos_meses_limite_tres_meses() {
        PlazoRenovacion p = ReglasPorDefecto.renovacion("GENERAL").calcular(d("2027-03-27"), nacional);
        assertThat(p.aviso()).isEqualTo(d("2026-12-27"));
        assertThat(p.apertura()).isEqualTo(d("2027-01-27"));
        assertThat(p.caducidad()).isEqualTo(d("2027-03-27"));
        assertThat(p.limite()).isEqualTo(d("2027-06-28"));
    }

    @Test
    void el_estado_recorre_proxima_avisar_en_plazo_sancion_y_fuera_de_plazo() {
        PlazoRenovacion p = ReglasPorDefecto.renovacion("GENERAL").calcular(d("2027-03-27"), nacional);

        assertThat(p.estado(d("2026-12-01"), null)).isEqualTo(EstadoRenovacion.PROXIMA);
        assertThat(p.diasHastaSiguienteHito(d("2026-12-01"), EstadoRenovacion.PROXIMA)).isEqualTo(26);
        assertThat(p.estado(d("2026-12-27"), null)).isEqualTo(EstadoRenovacion.AVISAR);
        assertThat(p.estado(d("2027-01-27"), null)).isEqualTo(EstadoRenovacion.EN_PLAZO);
        assertThat(p.estado(d("2027-03-27"), null)).as("el día de la caducidad aún está en plazo")
                .isEqualTo(EstadoRenovacion.EN_PLAZO);
        assertThat(p.estado(d("2027-03-28"), null)).isEqualTo(EstadoRenovacion.CADUCADA_CON_SANCION);
        assertThat(p.estado(d("2027-06-28"), null)).isEqualTo(EstadoRenovacion.CADUCADA_CON_SANCION);
        assertThat(p.estado(d("2027-06-29"), null)).isEqualTo(EstadoRenovacion.FUERA_DE_PLAZO);
        assertThat(p.diasHastaSiguienteHito(d("2027-06-29"), EstadoRenovacion.FUERA_DE_PLAZO)).isEqualTo(-1);
        assertThat(p.estado(d("2027-06-29"), d("2027-02-10"))).isEqualTo(EstadoRenovacion.PRESENTADA);
    }

    @Test
    void inversores_sin_inicio_legal_estan_en_plazo_desde_el_aviso_y_90_dias_habiles_despues() {
        PlazoRenovacion p = ReglasPorDefecto.renovacion("INVERSORES").calcular(d("2026-10-30"), nacional);
        assertThat(p.apertura()).isNull();
        assertThat(p.estado(d("2026-07-01"), null)).isEqualTo(EstadoRenovacion.PROXIMA);
        assertThat(p.estado(d("2026-08-01"), null)).isEqualTo(EstadoRenovacion.EN_PLAZO);
        assertThat(p.limite()).isEqualTo(Computo.sumar(d("2026-10-30"), Duracion.habiles(90), nacional));
        assertThat(p.limite()).isAfter(d("2027-01-28")); // 90 naturales serían el 28/01/2027
    }

    @Test
    void sin_plazo_posterior_el_limite_es_la_caducidad() {
        PlazoRenovacion p = ReglasPorDefecto.renovacion("PROTECCION_INTERNACIONAL").calcular(d("2026-11-15"), nacional);
        assertThat(p.limite()).isEqualTo(d("2026-11-15"));
        assertThat(p.estado(d("2026-11-16"), null)).isEqualTo(EstadoRenovacion.FUERA_DE_PLAZO);
    }

    @Test
    void las_renovaciones_no_se_cuentan_en_anios() {
        assertThatThrownBy(() -> new ReglaRenovacion("GENERAL", Duracion.anios(1), null, null, null))
                .isInstanceOf(ReglaNegocioException.class);
    }

    // ── Nacionalidad ─────────────────────────────────────────────────────────

    @Test
    void nacionalidad_de_fecha_a_fecha_sin_mover_a_dia_habil() {
        PlazoNacionalidad diez = ReglasPorDefecto.nacionalidad("GENERAL_10").calcular(d("2016-02-29"), nacional);
        assertThat(diez.posible()).as("sin 29 de febrero, el último día del mes").isEqualTo(d("2026-02-28"));
        assertThat(diez.aviso()).isEqualTo(d("2025-11-28"));

        PlazoNacionalidad uno = ReglasPorDefecto.nacionalidad("MATRIMONIO_1").calcular(d("2025-04-05"), nacional);
        assertThat(uno.posible()).as("domingo: no es un plazo que venza").isEqualTo(d("2026-04-05"));

        assertThat(diez.estado(d("2025-11-27"))).isEqualTo(EstadoNacionalidad.PROXIMA);
        assertThat(diez.estado(d("2025-11-28"))).isEqualTo(EstadoNacionalidad.AVISAR);
        assertThat(diez.estado(d("2026-02-28"))).isEqualTo(EstadoNacionalidad.PUEDE_SOLICITARLA);
        assertThat(diez.diasHastaSiguienteHito(d("2026-02-28"))).isNull();
    }

    @Test
    void cada_supuesto_del_codigo_civil_tiene_su_regla() {
        assertThat(ReglasPorDefecto.NACIONALIDAD).hasSize(9);
        assertThat(ReglasPorDefecto.nacionalidad("REFUGIADO_5").requisito()).isEqualTo(Duracion.anios(5));
        assertThat(ReglasPorDefecto.nacionalidad("IBEROAMERICA_2").requisito()).isEqualTo(Duracion.anios(2));
        assertThat(ReglasPorDefecto.RENOVACION).extracting(ReglaRenovacion::regimen)
                .containsExactlyInAnyOrder("GENERAL", "COMUNITARIO", "INVERSORES", "PROTECCION_INTERNACIONAL", "OTROS");
    }
}
