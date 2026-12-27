package es.geex.compartido.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ArchivosTest {

    static final byte[] PDF = "%PDF-1.7\n%âãÏÓ\n1 0 obj".getBytes(StandardCharsets.ISO_8859_1);
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};
    static final Set<TipoArchivo> TODOS = EnumSet.allOf(TipoArchivo.class);

    @Test
    void reconoce_el_tipo_por_el_contenido_y_no_por_el_nombre() {
        assertThat(TipoArchivo.detectar(PDF)).contains(TipoArchivo.PDF);
        assertThat(TipoArchivo.detectar(JPEG)).contains(TipoArchivo.JPEG);
        assertThat(TipoArchivo.detectar(PNG)).contains(TipoArchivo.PNG);
        assertThat(TipoArchivo.detectar(WEBP)).contains(TipoArchivo.WEBP);
        // Un ejecutable renombrado a .pdf no pasa
        assertThat(TipoArchivo.detectar(new byte[]{'M', 'Z', (byte) 0x90, 0})).isEmpty();
        assertThat(TipoArchivo.detectar(new byte[]{'%', 'P'})).isEmpty();
        assertThatThrownBy(() -> ArchivoSubido.validar("pasaporte.pdf", new byte[]{'M', 'Z', 0, 0}, 1000, TODOS))
                .hasFieldOrPropertyWithValue("codigo", "TIPO_ARCHIVO_NO_ADMITIDO");
    }

    @Test
    void rechaza_archivos_vacios_demasiado_grandes_o_de_tipos_no_admitidos() {
        assertThatThrownBy(() -> ArchivoSubido.validar("a.pdf", new byte[0], 1000, TODOS))
                .hasFieldOrPropertyWithValue("codigo", "ARCHIVO_VACIO");
        assertThatThrownBy(() -> ArchivoSubido.validar("a.pdf", PDF, PDF.length - 1, TODOS))
                .hasFieldOrPropertyWithValue("codigo", "ARCHIVO_DEMASIADO_GRANDE");
        assertThatThrownBy(() -> ArchivoSubido.validar("foto.png", PNG, 1000, EnumSet.of(TipoArchivo.PDF)))
                .hasFieldOrPropertyWithValue("codigo", "TIPO_ARCHIVO_NO_ADMITIDO")
                .hasMessageContaining("PDF");
        assertThat(ArchivoSubido.validar("dni.jpg", JPEG, JPEG.length, TODOS).tipo()).isEqualTo(TipoArchivo.JPEG);
    }

    @Test
    void sanea_el_nombre_original() {
        assertThat(ArchivoSubido.sanear("C:\\fakepath\\Tarjeta (anverso).jpg", TipoArchivo.JPEG))
                .isEqualTo("Tarjeta (anverso).jpg");
        assertThat(ArchivoSubido.sanear("../../etc/passwd", TipoArchivo.PDF)).isEqualTo("passwd");
        assertThat(ArchivoSubido.sanear("Résumé\u0000\r\n\"x\".pdf", TipoArchivo.PDF)).isEqualTo("Résumé_x_.pdf");
        assertThat(ArchivoSubido.sanear("..", TipoArchivo.PDF)).isEqualTo("archivo.pdf");
        assertThat(ArchivoSubido.sanear(null, TipoArchivo.PNG)).isEqualTo("archivo.png");
        assertThat(ArchivoSubido.sanear("a".repeat(300) + ".pdf", TipoArchivo.PDF)).hasSize(150).endsWith(".pdf");
    }

    @Test
    void la_clave_de_un_archivo_empieza_por_su_despacho() {
        DespachoId despacho = DespachoId.nuevo();
        ClaveArchivo clave = ClaveArchivo.nueva(despacho, "contactos");
        assertThat(clave.valor()).startsWith("despachos/" + despacho.valor() + "/contactos/");
        assertThat(clave.perteneceA(despacho)).isTrue();
        assertThat(clave.perteneceA(DespachoId.nuevo())).isFalse();
        assertThat(new ClaveArchivo(clave.valor())).isEqualTo(clave);
    }

    @Test
    void no_admite_claves_ni_categorias_manipuladas() {
        DespachoId despacho = DespachoId.nuevo();
        assertThatThrownBy(() -> ClaveArchivo.nueva(despacho, "../otro")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ClaveArchivo.nueva(despacho, "Contactos")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ClaveArchivo("despachos/" + despacho.valor() + "/contactos/../../x"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
