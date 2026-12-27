package es.geex.configuracion.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.geex.compartido.domain.DespachoId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CampoPersonalizadoTest {

    private static final DespachoId DESPACHO = DespachoId.nuevo();

    private static CampoPersonalizado campo(TipoCampo tipo, String etiqueta, List<String> opciones) {
        return CampoPersonalizado.nuevo(DESPACHO, EntidadPersonalizable.CONTACTO, tipo, etiqueta, opciones, 1, Set.of());
    }

    @Test
    void la_clave_sale_del_nombre_y_no_se_repite() {
        assertThat(campo(TipoCampo.TEXTO, "Nº Seguridad Social", List.of()).clave()).isEqualTo("n_seguridad_social");
        var repetido = CampoPersonalizado.nuevo(DESPACHO, EntidadPersonalizable.CONTACTO, TipoCampo.TEXTO,
                "Teléfono trabajo", List.of(), 2, Set.of("telefono_trabajo", "telefono_trabajo_2"));
        assertThat(repetido.clave()).isEqualTo("telefono_trabajo_3");
    }

    @Test
    void renombrar_no_cambia_la_clave_con_la_que_se_guardan_los_valores() {
        var c = campo(TipoCampo.TEXTO, "Profesión", List.of());
        c.modificar("Profesión u oficio", List.of(), true);
        assertThat(c.clave()).isEqualTo("profesion");
        assertThat(c.etiqueta()).isEqualTo("Profesión u oficio");
    }

    @Test
    void normaliza_cada_tipo_de_valor() {
        assertThat(campo(TipoCampo.TEXTO, "Notas", List.of()).normalizar("  hola  ")).isEqualTo("hola");
        var numero = campo(TipoCampo.NUMERO, "Ingresos", List.of());
        assertThat(numero.normalizar("1.250,50".replace(".", ""))).isEqualTo(new BigDecimal("1250.5"));
        assertThat(numero.normalizar(100)).isEqualTo(new BigDecimal("100"));
        assertThat(numero.normalizar("1.50000")).isEqualTo(new BigDecimal("1.5"));
        assertThat(campo(TipoCampo.FECHA, "Fecha de entrada", List.of()).normalizar("2024-02-29")).isEqualTo("2024-02-29");
        assertThat(campo(TipoCampo.SI_NO, "Habla español", List.of()).normalizar(true)).isEqualTo(true);
        assertThat(campo(TipoCampo.LISTA, "Idioma", List.of("Árabe", "Inglés")).normalizar("Inglés")).isEqualTo("Inglés");
        // Vacío = sin rellenar
        assertThat(campo(TipoCampo.NUMERO, "Ingresos", List.of()).normalizar("  ")).isNull();
        assertThat(campo(TipoCampo.TEXTO, "Notas", List.of()).normalizar(null)).isNull();
    }

    @Test
    void rechaza_valores_que_no_corresponden_al_tipo() {
        assertThatThrownBy(() -> campo(TipoCampo.NUMERO, "Ingresos", List.of()).normalizar("mil"))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO").hasMessageContaining("«Ingresos»");
        assertThatThrownBy(() -> campo(TipoCampo.NUMERO, "Ingresos", List.of()).normalizar("1.23456"))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO");
        assertThatThrownBy(() -> campo(TipoCampo.FECHA, "Entrada", List.of()).normalizar("2023-02-29"))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO");
        assertThatThrownBy(() -> campo(TipoCampo.FECHA, "Entrada", List.of()).normalizar("31/12/2024"))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO");
        assertThatThrownBy(() -> campo(TipoCampo.SI_NO, "Habla español", List.of()).normalizar("sí"))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO");
        assertThatThrownBy(() -> campo(TipoCampo.LISTA, "Idioma", List.of("Árabe")).normalizar("Ruso"))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO");
        assertThatThrownBy(() -> campo(TipoCampo.TEXTO, "Notas", List.of()).normalizar("x".repeat(501)))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO");
        assertThatThrownBy(() -> campo(TipoCampo.TEXTO, "Notas", List.of()).normalizar(12))
                .hasFieldOrPropertyWithValue("codigo", "VALOR_CAMPO_NO_VALIDO");
    }

    @Test
    void las_opciones_solo_existen_en_las_listas_y_no_se_repiten() {
        assertThatThrownBy(() -> campo(TipoCampo.TEXTO, "Notas", List.of("a")))
                .hasFieldOrPropertyWithValue("codigo", "OPCIONES_NO_PERMITIDAS");
        assertThatThrownBy(() -> campo(TipoCampo.LISTA, "Idioma", List.of(" ", "")))
                .hasFieldOrPropertyWithValue("codigo", "OPCIONES_OBLIGATORIAS");
        assertThatThrownBy(() -> campo(TipoCampo.LISTA, "Idioma", List.of("Árabe", "árabe ")))
                .hasFieldOrPropertyWithValue("codigo", "OPCION_DUPLICADA");
        assertThat(campo(TipoCampo.LISTA, "Idioma", List.of(" Árabe ", "", "Inglés")).opciones())
                .containsExactly("Árabe", "Inglés");
    }
}
