package es.geex.contactos.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContactoTest {

    private static final DespachoId DESPACHO = DespachoId.nuevo();
    private static final UsuarioId AUTOR = new UsuarioId(UUID.randomUUID());
    private static final Instant AHORA = Instant.parse("2026-10-20T10:00:00Z");
    private static final LocalDate HOY = LocalDate.of(2026, 10, 20);

    // ── Documento de identidad ───────────────────────────────────────────────

    @Test
    void comprueba_la_letra_del_dni_y_del_nie() {
        assertThat(DocumentoIdentidad.crear("DNI", "12345678-z").numero()).isEqualTo("12345678Z");
        assertThat(DocumentoIdentidad.crear("NIE", "x 1234567 l").numero()).isEqualTo("X1234567L");
        assertThatThrownBy(() -> DocumentoIdentidad.crear("DNI", "12345678A"))
                .hasFieldOrPropertyWithValue("codigo", "DOCUMENTO_NO_VALIDO");
        assertThatThrownBy(() -> DocumentoIdentidad.crear("NIE", "X1234567A"))
                .hasFieldOrPropertyWithValue("codigo", "DOCUMENTO_NO_VALIDO");
        assertThatThrownBy(() -> DocumentoIdentidad.crear("DNI", "X1234567L"))
                .as("un NIE no vale como DNI").hasFieldOrPropertyWithValue("codigo", "DOCUMENTO_NO_VALIDO");
    }

    @Test
    void comprueba_el_nif_de_empresa_y_admite_el_de_persona_fisica() {
        assertThat(DocumentoIdentidad.crear("NIF", "B12345674").numero()).isEqualTo("B12345674");
        assertThat(DocumentoIdentidad.crear("NIF", "P1234567D").numero()).as("control con letra").isEqualTo("P1234567D");
        assertThat(DocumentoIdentidad.crear("NIF", "12345678Z").numero()).isEqualTo("12345678Z");
        assertThatThrownBy(() -> DocumentoIdentidad.crear("NIF", "B12345670"))
                .hasFieldOrPropertyWithValue("codigo", "DOCUMENTO_NO_VALIDO");
    }

    @Test
    void el_pasaporte_y_otros_tipos_solo_piden_un_formato_razonable() {
        assertThat(DocumentoIdentidad.crear("PASAPORTE", "ab 123456").numero()).isEqualTo("AB123456");
        assertThatThrownBy(() -> DocumentoIdentidad.crear("PASAPORTE", "AB1"))
                .hasFieldOrPropertyWithValue("codigo", "DOCUMENTO_NO_VALIDO");
        assertThat(DocumentoIdentidad.crear("DNI", "  ")).as("sin número no hay documento").isNull();
        assertThatThrownBy(() -> DocumentoIdentidad.crear(null, "12345678Z"))
                .hasFieldOrPropertyWithValue("codigo", "TIPO_DOCUMENTO_OBLIGATORIO");
    }

    // ── Medios de contacto ───────────────────────────────────────────────────

    @Test
    void un_cliente_necesita_telefono_y_correo() {
        assertThatThrownBy(() -> nuevo(datos("PRINCIPAL"), medios(true, false)))
                .hasFieldOrPropertyWithValue("codigo", "MEDIO_CONTACTO_OBLIGATORIO");
        assertThatThrownBy(() -> nuevo(datos("PRINCIPAL"), medios(false, true)))
                .hasFieldOrPropertyWithValue("codigo", "MEDIO_CONTACTO_OBLIGATORIO");
        assertThat(nuevo(datos("PRINCIPAL"), medios(true, true)).codigoVisible()).isEqualTo("00007");
    }

    @Test
    void a_un_contacto_vinculado_le_basta_uno_de_los_dos() {
        assertThat(nuevo(datos("VINCULADO"), medios(true, false))).isNotNull();
        assertThat(nuevo(datos("VINCULADO"), medios(false, true))).isNotNull();
        assertThatThrownBy(() -> nuevo(datos("VINCULADO"), medios(false, false)))
                .hasFieldOrPropertyWithValue("codigo", "MEDIO_CONTACTO_OBLIGATORIO");
    }

    @Test
    void valida_telefonos_y_correos_y_la_direccion_por_defecto_es_la_de_empadronamiento() {
        assertThatThrownBy(() -> new MediosContacto.Telefono("llamar por la tarde", null))
                .hasFieldOrPropertyWithValue("codigo", "TELEFONO_NO_VALIDO");
        assertThatThrownBy(() -> new MediosContacto.Email("ana@", null))
                .hasFieldOrPropertyWithValue("codigo", "EMAIL_NO_VALIDO");
        assertThat(new MediosContacto.Email("  Ana@Correo.ES ", null).direccion()).isEqualTo("ana@correo.es");
        var medios = new MediosContacto(List.of(), List.of(), List.of(
                new MediosContacto.Direccion("NOTIFICACION", "C/ Notificación 1", null, "Elche", null, null, null),
                new MediosContacto.Direccion("EMPADRONAMIENTO", "C/ Padrón 2", "03001", "Alicante", "Alicante", null, null)));
        assertThat(medios.direccionPredeterminada()).get().extracting(MediosContacto.Direccion::via)
                .isEqualTo("C/ Padrón 2");
        assertThat(medios.direccionPredeterminada().get().enUnaLinea()).isEqualTo("C/ Padrón 2, 03001 Alicante");
    }

    // ── Ficha ────────────────────────────────────────────────────────────────

    @Test
    void una_persona_juridica_no_tiene_apellidos_ni_datos_familiares() {
        var datos = new DatosContacto("JURIDICA", "PRINCIPAL", false, "MASCULINO", "Construcciones Pérez S.L.",
                "Pérez", null, null, null, null, LocalDate.of(1990, 1, 1), null, "Padre", null, "CASADO_A", null, 3,
                true);
        assertThat(datos.apellido1()).isNull();
        assertThat(datos.genero()).isNull();
        assertThat(datos.numeroHijos()).isNull();
        assertThat(datos.nombreCompleto()).isEqualTo("Construcciones Pérez S.L.");
    }

    @Test
    void una_persona_fisica_necesita_el_primer_apellido_y_una_fecha_de_nacimiento_razonable() {
        assertThatThrownBy(() -> new DatosContacto("FISICA", "PRINCIPAL", false, null, "Ana", " ", null, null, null,
                null, null, null, null, null, null, null, null, null))
                .hasFieldOrPropertyWithValue("codigo", "APELLIDO_OBLIGATORIO");
        var futuro = new DatosContacto("FISICA", "PRINCIPAL", false, null, "Ana", "Pérez", null, null, null, null,
                HOY.plusDays(1), null, null, null, null, null, null, null);
        assertThatThrownBy(() -> nuevo(futuro, medios(true, true)))
                .hasFieldOrPropertyWithValue("codigo", "FECHA_NACIMIENTO_NO_VALIDA");
    }

    @Test
    void el_texto_de_busqueda_ignora_tildes_mayusculas_y_espacios_del_telefono() {
        var datos = new DatosContacto("FISICA", "PRINCIPAL", true, null, "Íñigo", "García", "Núñez",
                DocumentoIdentidad.crear("NIE", "X1234567L"), null, null, null, null, null, null, null, null, null, null);
        var medios = new MediosContacto(List.of(new MediosContacto.Telefono("+34 600 12 34 56", null)),
                List.of(new MediosContacto.Email("Inigo@Correo.es", null)), List.of());
        String texto = nuevo(datos, medios).textoBusqueda();
        assertThat(texto).contains("inigo garcia nunez").contains("x1234567l").contains("+34600123456")
                .contains("inigo@correo.es").contains("00007");
    }

    @Test
    void en_la_papelera_no_se_modifica_y_se_puede_restaurar() {
        Contacto contacto = nuevo(datos("PRINCIPAL"), medios(true, true));
        contacto.enviarAPapelera(AUTOR, AHORA);
        assertThat(contacto.estaEnPapelera()).isTrue();
        assertThatThrownBy(() -> contacto.modificar(datos("PRINCIPAL"), medios(true, true), null, Map.of(), AHORA, HOY))
                .hasFieldOrPropertyWithValue("codigo", "CONTACTO_EN_PAPELERA");
        contacto.restaurar(AHORA);
        assertThat(contacto.estaEnPapelera()).isFalse();
        assertThatThrownBy(contacto::comprobarQueEstaEnPapelera)
                .hasFieldOrPropertyWithValue("codigo", "CONTACTO_NO_BORRADO");
    }

    @Test
    void un_vinculo_necesita_parentesco_y_detalle_si_es_otro_familiar() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        assertThatThrownBy(() -> Vinculo.nuevo(DESPACHO, a, a, "CONYUGE", null, AUTOR, AHORA))
                .hasFieldOrPropertyWithValue("codigo", "VINCULO_CONSIGO_MISMO");
        assertThatThrownBy(() -> Vinculo.nuevo(DESPACHO, a, b, "OTROS_FAMILIARES", " ", AUTOR, AHORA))
                .hasFieldOrPropertyWithValue("codigo", "DETALLE_PARENTESCO_OBLIGATORIO");
        assertThat(Vinculo.nuevo(DESPACHO, a, b, "CONYUGE", null, AUTOR, AHORA).otroExtremo(b)).isEqualTo(a);
    }

    private static Contacto nuevo(DatosContacto datos, MediosContacto medios) {
        return Contacto.nuevo(DESPACHO, 7, datos, medios, null, Map.of(), AUTOR, AHORA, HOY);
    }

    private static DatosContacto datos(String tipoCliente) {
        return new DatosContacto("FISICA", tipoCliente, false, null, "Ana", "Pérez", null, null, null, null, null,
                null, null, null, null, null, null, null);
    }

    private static MediosContacto medios(boolean telefono, boolean email) {
        return new MediosContacto(
                telefono ? List.of(new MediosContacto.Telefono("600123456", null)) : List.of(),
                email ? List.of(new MediosContacto.Email("ana@correo.es", null)) : List.of(),
                List.of());
    }
}
