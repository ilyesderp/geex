package es.geex.configuracion;

import static org.assertj.core.api.Assertions.assertThat;

import es.geex.soporte.PruebaIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Campos personalizados y vistas guardadas a través de la API: permisos, conflictos y privacidad. */
class CamposYVistasIntegracionTest extends PruebaIntegracion {

    private static final String CAMPOS = "/api/campos-personalizados/CONTACTO";
    private static final String CONFIGURACION = """
            {"columnas":["nombre","estado"],"orden":[{"campo":"nombre","direccion":"ASC"}],
             "filtros":{"estado":["ACTIVO"]},"busqueda":""}""";

    private Sesion titular;

    @BeforeEach
    void preparar() {
        reiniciarBaseDeDatos();
        titular = iniciarSesion(instalar("Despacho de pruebas"));
    }

    @Test
    void el_titular_crea_y_modifica_campos_y_todos_los_ven() {
        var creado = post(CAMPOS, titular.token(),
                "{\"etiqueta\":\"Idioma preferido\",\"tipo\":\"LISTA\",\"opciones\":[\"Árabe\",\"Inglés\"]}");
        assertThat(creado.estado()).isEqualTo(201);
        assertThat(creado.json().get("clave").asString()).isEqualTo("idioma_preferido");
        String id = creado.json().get("id").asString();

        var modificado = put(CAMPOS + "/" + id, titular.token(),
                "{\"etiqueta\":\"Idioma\",\"opciones\":[\"Árabe\",\"Inglés\",\"Ruso\"],\"activo\":true,\"version\":0}");
        assertThat(modificado.estado()).isEqualTo(200);
        assertThat(modificado.json().get("opciones").size()).isEqualTo(3);
        assertThat(modificado.json().get("clave").asString()).as("la clave no cambia").isEqualTo("idioma_preferido");

        Sesion gestor = altaUsuario(titular, "GESTOR");
        var lista = get(CAMPOS, gestor.token());
        assertThat(lista.estado()).isEqualTo(200);
        assertThat(lista.json().get(0).get("etiqueta").asString()).isEqualTo("Idioma");

        // La auditoría registra el cambio
        esperarA(() -> get("/api/auditoria?pagina=0&tamano=50", titular.token()).cuerpo()
                .contains("Campos personalizados de Contactos"));
    }

    @Test
    void solo_quien_gestiona_la_configuracion_puede_crear_campos() {
        Sesion gestor = altaUsuario(titular, "GESTOR");
        var intento = post(CAMPOS, gestor.token(), "{\"etiqueta\":\"Profesión\",\"tipo\":\"TEXTO\"}");
        assertThat(intento.estado()).isEqualTo(403);
    }

    @Test
    void dos_cambios_sobre_la_misma_version_dan_conflicto() {
        String id = post(CAMPOS, titular.token(), "{\"etiqueta\":\"Profesión\",\"tipo\":\"TEXTO\"}")
                .json().get("id").asString();
        String cambio = "{\"etiqueta\":\"%s\",\"opciones\":[],\"activo\":true,\"version\":0}";

        assertThat(put(CAMPOS + "/" + id, titular.token(), cambio.formatted("Oficio")).estado()).isEqualTo(200);
        var segundo = put(CAMPOS + "/" + id, titular.token(), cambio.formatted("Trabajo"));
        assertThat(segundo.estado()).isEqualTo(409);
        assertThat(segundo.codigoError()).isEqualTo("CONFLICTO_EDICION");
    }

    @Test
    void no_se_puede_cambiar_un_nombre_a_otro_existente_ni_crear_opciones_en_un_texto() {
        post(CAMPOS, titular.token(), "{\"etiqueta\":\"Profesión\",\"tipo\":\"TEXTO\"}");
        var duplicado = post(CAMPOS, titular.token(), "{\"etiqueta\":\"profesión\",\"tipo\":\"NUMERO\"}");
        assertThat(duplicado.estado()).isEqualTo(422);
        assertThat(duplicado.codigoError()).isEqualTo("CAMPO_DUPLICADO");

        var opciones = post(CAMPOS, titular.token(), "{\"etiqueta\":\"Otro\",\"tipo\":\"TEXTO\",\"opciones\":[\"a\"]}");
        assertThat(opciones.codigoError()).isEqualTo("OPCIONES_NO_PERMITIDAS");
    }

    @Test
    void las_vistas_son_personales_y_solo_hay_una_predeterminada() {
        var primera = post("/api/vistas/USUARIOS", titular.token(),
                "{\"nombre\":\"Activos\",\"predeterminada\":true,\"configuracion\":" + CONFIGURACION + "}");
        assertThat(primera.estado()).isEqualTo(201);
        assertThat(primera.json().get("configuracion").get("filtros").get("estado").get(0).asString())
                .isEqualTo("ACTIVO");
        var segunda = post("/api/vistas/USUARIOS", titular.token(),
                "{\"nombre\":\"Por rol\",\"predeterminada\":true,\"configuracion\":" + CONFIGURACION + "}");
        assertThat(segunda.estado()).isEqualTo(201);

        var mias = get("/api/vistas/USUARIOS", titular.token()).json();
        assertThat(mias.size()).isEqualTo(2);
        long predeterminadas = 0;
        for (var vista : mias) {
            if (vista.get("predeterminada").asBoolean()) {
                predeterminadas++;
                assertThat(vista.get("nombre").asString()).isEqualTo("Por rol");
            }
        }
        assertThat(predeterminadas).isEqualTo(1);

        var repetida = post("/api/vistas/USUARIOS", titular.token(),
                "{\"nombre\":\"activos\",\"predeterminada\":false,\"configuracion\":" + CONFIGURACION + "}");
        assertThat(repetida.codigoError()).isEqualTo("VISTA_DUPLICADA");

        // Otra persona del despacho no ve ni puede borrar mis vistas
        Sesion gestor = altaUsuario(titular, "GESTOR");
        assertThat(get("/api/vistas/USUARIOS", gestor.token()).json().size()).isZero();
        String idPrimera = primera.json().get("id").asString();
        assertThat(delete("/api/vistas/USUARIOS/" + idPrimera, gestor.token()).estado()).isEqualTo(404);
        assertThat(delete("/api/vistas/USUARIOS/" + idPrimera, titular.token()).estado()).isEqualTo(204);
    }

    @Test
    void una_configuracion_mal_formada_se_rechaza() {
        var sinColumnas = post("/api/vistas/USUARIOS", titular.token(),
                "{\"nombre\":\"Rota\",\"predeterminada\":false,\"configuracion\":{\"orden\":[],\"filtros\":{},\"busqueda\":\"\"}}");
        assertThat(sinColumnas.estado()).isEqualTo(400);
        var listaDesconocida = get("/api/vistas/INVENTADA", titular.token());
        assertThat(listaDesconocida.estado()).isEqualTo(400);
    }
}
