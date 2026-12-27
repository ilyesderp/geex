package es.geex.compartido;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.geex.compartido.adapter.contexto.ContextoEjecucion;
import es.geex.compartido.application.AlmacenArchivos;
import es.geex.compartido.domain.ClaveArchivo;
import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.Rol;
import es.geex.compartido.domain.TipoArchivo;
import es.geex.compartido.domain.UsuarioId;
import es.geex.soporte.PruebaIntegracion;
import java.io.InputStream;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** El almacén de archivos contra un SeaweedFS real: guardar, leer, borrar y aislamiento entre despachos. */
class AlmacenArchivosIntegracionTest extends PruebaIntegracion {

    private static final byte[] PDF = "%PDF-1.7\ncontenido de prueba".getBytes();

    @Autowired
    AlmacenArchivos almacen;

    @Test
    void guarda_lee_y_borra_un_archivo_del_despacho() throws Exception {
        DespachoId despacho = DespachoId.nuevo();
        ClaveArchivo clave = ClaveArchivo.nueva(despacho, "pruebas");

        conDespacho(despacho, () -> almacen.guardar(clave, PDF, TipoArchivo.PDF));

        byte[] leido = conDespacho(despacho, () -> {
            var contenido = almacen.leer(clave).orElseThrow();
            assertThat(contenido.tipo()).isEqualTo(TipoArchivo.PDF);
            assertThat(contenido.tamano()).isEqualTo(PDF.length);
            try (InputStream datos = contenido.datos()) {
                return datos.readAllBytes();
            }
        });
        assertThat(leido).isEqualTo(PDF);

        conDespacho(despacho, () -> almacen.eliminar(clave));
        assertThat(conDespacho(despacho, () -> almacen.leer(clave))).isEmpty();
        // Borrar algo que ya no existe no es un error
        conDespacho(despacho, () -> almacen.eliminar(clave));
    }

    @Test
    void un_despacho_no_puede_leer_ni_borrar_archivos_de_otro() throws Exception {
        DespachoId propietario = DespachoId.nuevo();
        DespachoId otro = DespachoId.nuevo();
        ClaveArchivo clave = ClaveArchivo.nueva(propietario, "pruebas");
        conDespacho(propietario, () -> almacen.guardar(clave, PDF, TipoArchivo.PDF));

        assertThatThrownBy(() -> conDespacho(otro, () -> almacen.leer(clave)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> conDespacho(otro, () -> almacen.eliminar(clave)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> conDespacho(otro, () -> almacen.guardar(clave, PDF, TipoArchivo.PDF)))
                .isInstanceOf(IllegalStateException.class);
        // Sin contexto tampoco
        assertThatThrownBy(() -> almacen.leer(clave)).isInstanceOf(IllegalStateException.class);

        assertThat(conDespacho(propietario, () -> almacen.leer(clave))).isPresent();
    }

    @Test
    void guarda_contenido_binario_sin_alterarlo() throws Exception {
        DespachoId despacho = DespachoId.nuevo();
        ClaveArchivo clave = ClaveArchivo.nueva(despacho, "pruebas");
        byte[] binario = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1, 1, 0, 0, 1};
        conDespacho(despacho, () -> almacen.guardar(clave, binario, TipoArchivo.JPEG));
        byte[] leido = conDespacho(despacho, () -> {
            try (InputStream datos = almacen.leer(clave).orElseThrow().datos()) {
                return datos.readAllBytes();
            }
        });
        assertThat(leido).isEqualTo(binario);
    }

    @Test
    void un_archivo_inexistente_se_lee_como_vacio() throws Exception {
        DespachoId despacho = DespachoId.nuevo();
        assertThat(conDespacho(despacho, () -> almacen.leer(ClaveArchivo.nueva(despacho, "pruebas")))).isEmpty();
    }

    private static <T> T conDespacho(DespachoId despacho, ScopedValue.CallableOp<T, Exception> operacion)
            throws Exception {
        var datos = ContextoEjecucion.Datos.deUsuario(new UsuarioId(UUID.randomUUID()), despacho, Rol.TITULAR, false);
        return ContextoEjecucion.con(datos, operacion);
    }

    private static void conDespacho(DespachoId despacho, Runnable operacion) throws Exception {
        conDespacho(despacho, () -> {
            operacion.run();
            return null;
        });
    }
}
