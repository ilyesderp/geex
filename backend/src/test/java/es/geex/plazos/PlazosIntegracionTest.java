package es.geex.plazos;

import static org.assertj.core.api.Assertions.assertThat;

import es.geex.soporte.PruebaIntegracion;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Residencia, nacionalidad y plazos a través de la API: el cálculo llega al listado en la misma operación,
 * las reglas y los festivos lo recalculan, y cada despacho (y cada colaborador) ve solo lo suyo.
 */
class PlazosIntegracionTest extends PruebaIntegracion {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("Europe/Madrid"));

    private Sesion titular;

    @BeforeEach
    void preparar() {
        reiniciarBaseDeDatos();
        titular = iniciarSesion(instalar("Despacho de plazos"));
    }

    private static String ficha(String nombre, String regimen, String extra) {
        return """
                {"tipoPersona":"FISICA","tipoCliente":"PRINCIPAL","residente":true,"nombre":"%s","apellido1":"Prueba",
                 "nacionalidad":"MAR","regimen":"%s",
                 "telefonos":[{"numero":"600 11 22 33"}],"emails":[{"direccion":"%s@correo.test"}],
                 "direcciones":[],"campos":{}%s}""".formatted(nombre, regimen, nombre.toLowerCase(),
                extra == null ? "" : "," + extra);
    }

    private String crear(Sesion sesion, String nombre, String regimen, String extra) {
        var r = post("/api/contactos", sesion.token(), ficha(nombre, regimen, extra));
        assertThat(r.estado()).as(r.cuerpo()).isEqualTo(201);
        return r.json().get("id").asString();
    }

    private Respuesta guardarTarjeta(Sesion sesion, String contacto, LocalDate caducidad) {
        return put("/api/contactos/" + contacto + "/residencia", sesion.token(), """
                {"tipo":"CUENTA_AJENA","fechaConcesion":"%s","fechaCaducidad":"%s","siguienteTipo":"LARGA_DURACION"}"""
                .formatted(caducidad.minusYears(2).isAfter(HOY) ? HOY : caducidad.minusYears(2), caducidad));
    }

    private List<JsonNode> plazos(Sesion sesion, String consulta) {
        var r = get("/api/plazos?" + consulta, sesion.token());
        assertThat(r.estado()).as(r.cuerpo()).isEqualTo(200);
        List<JsonNode> filas = new ArrayList<>();
        r.json().get("filas").forEach(filas::add);
        return filas;
    }

    private JsonNode renovacion(Sesion sesion, String contacto) {
        return get("/api/contactos/" + contacto + "/residencia", sesion.token()).json().get("renovacion");
    }

    // ── Cálculo y modelo de lectura ──────────────────────────────────────────

    @Test
    void ejemplo_del_documento_comunitario_aviso_el_26_01_2027() {
        String id = crear(titular, "Lucia", "COMUNITARIO", null);
        var r = put("/api/contactos/" + id + "/residencia", titular.token(), """
                {"tipo":"FAMILIAR_UE","fechaConcesion":"2022-03-28","fechaCaducidad":"2027-03-27",
                 "siguienteTipo":"FAMILIAR_UE_PERMANENTE","fechaResidenciaInicial":"2022-03-28"}""");
        assertThat(r.estado()).as(r.cuerpo()).isEqualTo(200);
        assertThat(r.json().get("actual").get("fechaCaducidad").asString()).isEqualTo("2027-03-27");

        List<JsonNode> filas = plazos(titular, "tipo=RENOVACION_RESIDENCIA");
        assertThat(filas).hasSize(1);
        JsonNode fila = filas.getFirst();
        assertThat(fila.get("aviso").asString()).isEqualTo("2027-01-26");
        assertThat(fila.get("apertura").asString()).isEqualTo("2027-02-27");
        assertThat(fila.get("limiteSinProrroga").asString()).isEqualTo("2027-06-27");
        assertThat(fila.get("limite").asString()).as("domingo: pasa al lunes").isEqualTo("2027-06-28");
        assertThat(fila.get("calendarioConfirmado").asBoolean()).as("2027 aún es provisional").isFalse();
        assertThat(fila.get("siguienteTipo").asString()).isEqualTo("FAMILIAR_UE_PERMANENTE");
        assertThat(fila.get("fundamento").asString()).contains("RD 240/2007");

        // Lo mismo en la pestaña de residencia de la ficha
        assertThat(renovacion(titular, id).get("aviso").asString()).isEqualTo("2027-01-26");
    }

    @Test
    void cambiar_una_regla_recalcula_y_restablecer_vuelve_a_la_norma() {
        String id = crear(titular, "Lucia", "COMUNITARIO", null);
        guardarTarjeta(titular, id, LocalDate.of(2027, 3, 27));

        var cambio = put("/api/plazos/reglas/renovacion/COMUNITARIO", titular.token(), """
                {"aviso":{"cantidad":30,"unidad":"DIAS_NATURALES"},"apertura":{"cantidad":1,"unidad":"MESES"},
                 "posterior":{"cantidad":3,"unidad":"MESES"},"fundamento":"Criterio del despacho"}""");
        assertThat(cambio.estado()).as(cambio.cuerpo()).isEqualTo(200);
        JsonNode comunitario = null;
        for (JsonNode regla : cambio.json().get("renovacion")) {
            if (regla.get("regimen").asString().equals("COMUNITARIO")) {
                comunitario = regla;
            }
        }
        assertThat(comunitario).isNotNull();
        assertThat(comunitario.get("modificada").asBoolean()).isTrue();
        assertThat(renovacion(titular, id).get("aviso").asString()).isEqualTo("2027-02-25");

        var restablecer = delete("/api/plazos/reglas/renovacion/COMUNITARIO", titular.token());
        assertThat(restablecer.estado()).isEqualTo(200);
        assertThat(renovacion(titular, id).get("aviso").asString()).isEqualTo("2027-01-26");

        // Solo quien gestiona la configuración cambia reglas
        Sesion gestor = altaUsuario(titular, "GESTOR");
        assertThat(put("/api/plazos/reglas/renovacion/GENERAL", gestor.token(), """
                {"aviso":{"cantidad":10,"unidad":"DIAS_NATURALES"}}""").estado()).isEqualTo(403);
        assertThat(get("/api/plazos/reglas", gestor.token()).json().get("puedeEditar").asBoolean()).isFalse();

        // Queda en la auditoría
        assertThat(get("/api/auditoria?accion=REGLA_PLAZO_MODIFICADA", titular.token()).cuerpo())
                .contains("restablecida");
    }

    @Test
    void un_festivo_local_o_nacional_mueve_el_limite_al_siguiente_habil() {
        String id = crear(titular, "Omar", "GENERAL", null);
        // Caduca el 20/11/2026: tres meses después es el sábado 20/02/2027 → lunes 22/02/2027
        guardarTarjeta(titular, id, LocalDate.of(2026, 11, 20));
        assertThat(renovacion(titular, id).get("limite").asString()).isEqualTo("2027-02-22");

        var local = post("/api/calendario/festivos-locales", titular.token(),
                "{\"fecha\":\"2027-02-22\",\"descripcion\":\"Fiesta local de prueba\"}");
        assertThat(local.estado()).as(local.cuerpo()).isEqualTo(201);
        assertThat(renovacion(titular, id).get("limite").asString()).isEqualTo("2027-02-23");

        delete("/api/calendario/festivos-locales/" + local.json().get("id").asString(), titular.token());
        assertThat(renovacion(titular, id).get("limite").asString()).isEqualTo("2027-02-22");

        // Un festivo nacional (lo añade el administrador de la plataforma) recalcula todos los despachos
        Sesion otro = sesionEnNuevoDespacho(titular, "Otro despacho");
        String deOtro = crear(otro, "Ana", "GENERAL", null);
        guardarTarjeta(otro, deOtro, LocalDate.of(2026, 11, 20));
        var nacional = post("/api/calendario/festivos-globales", titular.token(), """
                {"ambito":"NACIONAL","fecha":"2027-02-22","descripcion":"Prueba nacional","provisional":true}""");
        assertThat(nacional.estado()).as(nacional.cuerpo()).isEqualTo(201);
        assertThat(renovacion(titular, id).get("limite").asString()).isEqualTo("2027-02-23");
        assertThat(renovacion(otro, deOtro).get("limite").asString()).isEqualTo("2027-02-23");
    }

    @Test
    void el_estado_filtrado_en_la_base_de_datos_coincide_con_el_calculado() {
        Map<String, LocalDate> casos = new LinkedHashMap<>();
        casos.put("PROXIMA", HOY.plusDays(200));
        casos.put("AVISAR", HOY.plusDays(75));          // aviso hace 15 días; se presenta dentro de unas dos semanas
        casos.put("EN_PLAZO", HOY.plusDays(20));
        casos.put("CADUCADA_CON_SANCION", HOY.minusDays(10));
        casos.put("FUERA_DE_PLAZO", HOY.minusDays(120));
        Map<String, String> contactos = new LinkedHashMap<>();
        casos.forEach((estado, caducidad) -> {
            String id = crear(titular, "Caso" + contactos.size(), "GENERAL", null);
            var r = guardarTarjeta(titular, id, caducidad);
            assertThat(r.estado()).as(r.cuerpo()).isEqualTo(200);
            contactos.put(estado, id);
        });
        String presentada = crear(titular, "Presentada", "GENERAL", null);
        guardarTarjeta(titular, presentada, HOY.plusDays(20));
        var marca = put("/api/contactos/" + presentada + "/residencia/presentacion", titular.token(),
                "{\"fecha\":\"" + HOY + "\"}");
        assertThat(marca.estado()).as(marca.cuerpo()).isEqualTo(200);
        contactos.put("PRESENTADA", presentada);

        contactos.forEach((estado, id) -> {
            List<JsonNode> filas = plazos(titular, "tipo=RENOVACION_RESIDENCIA&estado=" + estado);
            assertThat(filas).as(estado).hasSize(1);
            assertThat(filas.getFirst().get("contactoId").asString()).as(estado).isEqualTo(id);
            assertThat(filas.getFirst().get("estado").asString()).as("estado calculado en Java").isEqualTo(estado);
        });

        var resumen = get("/api/plazos/resumen", titular.token()).json();
        assertThat(resumen.get("renovacionesAvisar").asLong()).isEqualTo(1);
        assertThat(resumen.get("renovacionesEnPlazo").asLong()).isEqualTo(1);
        assertThat(resumen.get("renovacionesCaducadas").asLong()).isEqualTo(2);

        // Orden por el siguiente paso: lo más urgente (lo vencido) primero
        List<JsonNode> todas = plazos(titular, "tipo=RENOVACION_RESIDENCIA&orden=SIGUIENTE_HITO");
        assertThat(todas.getFirst().get("estado").asString()).isEqualTo("FUERA_DE_PLAZO");
        assertThat(todas.getLast().get("estado").asString()).isEqualTo("PRESENTADA");
    }

    @Test
    void nacionalidad_por_supuesto_desde_el_inicio_de_la_residencia_legal() {
        String id = crear(titular, "Karim", "GENERAL", null);
        var residencia = put("/api/contactos/" + id + "/residencia", titular.token(),
                "{\"fechaResidenciaInicial\":\"2016-02-29\"}");
        assertThat(residencia.estado()).as(residencia.cuerpo()).isEqualTo(200);
        var nacionalidad = put("/api/contactos/" + id + "/nacionalidad", titular.token(),
                "{\"supuesto\":\"GENERAL_10\",\"segundoApellido\":\"Prueba\"}");
        assertThat(nacionalidad.estado()).as(nacionalidad.cuerpo()).isEqualTo(200);
        JsonNode plazo = nacionalidad.json().get("nacionalidad");
        assertThat(plazo.get("vencimiento").asString()).as("sin 29 de febrero, el 28").isEqualTo("2026-02-28");
        assertThat(plazo.get("aviso").asString()).isEqualTo("2025-11-28");
        assertThat(plazo.get("estado").asString()).isEqualTo("PUEDE_SOLICITARLA");

        // Por matrimonio, 1 año
        put("/api/contactos/" + id + "/nacionalidad", titular.token(), "{\"supuesto\":\"MATRIMONIO_1\"}");
        List<JsonNode> filas = plazos(titular, "tipo=NACIONALIDAD&anio=2017&mes=2");
        assertThat(filas).hasSize(1);
        assertThat(filas.getFirst().get("vencimiento").asString()).isEqualTo("2017-02-28");

        // Un supuesto que no está en la lista
        assertThat(put("/api/contactos/" + id + "/nacionalidad", titular.token(), "{\"supuesto\":\"INVENTADO\"}")
                .codigoError()).isEqualTo("VALOR_NO_VALIDO");
    }

    // ── Ficha de residencia ──────────────────────────────────────────────────

    @Test
    void renovacion_concedida_pasa_la_tarjeta_al_historico() {
        String id = crear(titular, "Ion", "GENERAL", null);
        guardarTarjeta(titular, id, HOY.plusDays(20));
        put("/api/contactos/" + id + "/residencia/presentacion", titular.token(), "{\"fecha\":\"" + HOY + "\"}");
        assertThat(renovacion(titular, id).get("estado").asString()).isEqualTo("PRESENTADA");

        var nueva = post("/api/contactos/" + id + "/residencia/renovaciones", titular.token(), """
                {"tipo":"LARGA_DURACION","fechaConcesion":"%s","fechaCaducidad":"%s"}"""
                .formatted(HOY, HOY.plusYears(5)));
        assertThat(nueva.estado()).as(nueva.cuerpo()).isEqualTo(200);
        assertThat(nueva.json().get("historico")).hasSize(1);
        assertThat(nueva.json().get("historico").get(0).get("presentadaEl").asString()).isEqualTo(HOY.toString());
        assertThat(nueva.json().get("actual").get("tipo").asString()).isEqualTo("LARGA_DURACION");
        assertThat(nueva.json().get("renovacion").get("estado").asString()).isEqualTo("PROXIMA");

        // La nueva tarjeta tiene que caducar después
        var anterior = post("/api/contactos/" + id + "/residencia/renovaciones", titular.token(), """
                {"tipo":"LARGA_DURACION","fechaCaducidad":"%s"}""".formatted(HOY.plusYears(1)));
        assertThat(anterior.codigoError()).isEqualTo("CADUCIDAD_NO_POSTERIOR");
    }

    @Test
    void sin_residencia_o_en_la_papelera_no_hay_plazos() {
        String id = crear(titular, "Sara", "GENERAL", "\"residente\":false");
        assertThat(guardarTarjeta(titular, id, HOY.plusYears(1)).codigoError()).isEqualTo("CONTACTO_NO_RESIDENTE");

        String otro = crear(titular, "Pablo", "GENERAL", null);
        guardarTarjeta(titular, otro, HOY.plusYears(1));
        assertThat(plazos(titular, "")).hasSize(1);

        assertThat(delete("/api/contactos/" + otro, titular.token()).estado()).isEqualTo(204);
        assertThat(plazos(titular, "")).isEmpty();
        post("/api/contactos/" + otro + "/restaurar", titular.token(), "{}");
        assertThat(plazos(titular, "")).hasSize(1);

        // Pasa a no residente desde los datos genéricos: su renovación desaparece
        var ficha = get("/api/contactos/" + otro, titular.token()).json();
        var cambio = put("/api/contactos/" + otro, titular.token(),
                ficha("Pablo", "GENERAL", "\"residente\":false,\"version\":" + ficha.get("version").asLong()));
        assertThat(cambio.estado()).as(cambio.cuerpo()).isEqualTo(200);
        assertThat(plazos(titular, "")).isEmpty();
    }

    @Test
    void el_listado_de_contactos_muestra_y_filtra_la_caducidad() {
        String id = crear(titular, "Lucia", "COMUNITARIO", null);
        guardarTarjeta(titular, id, LocalDate.of(2027, 3, 27));
        crear(titular, "Sin", "GENERAL", null);

        var marzo = get("/api/contactos?anioCaducidad=2027&mesCaducidad=3", titular.token()).json();
        assertThat(marzo.get("total").asLong()).isEqualTo(1);
        JsonNode fila = marzo.get("filas").get(0);
        assertThat(fila.get("caducidadTarjeta").asString()).isEqualTo("2027-03-27");
        assertThat(fila.get("tipoResidencia").asString()).isEqualTo("CUENTA_AJENA");
        assertThat(fila.get("estadoRenovacion").asString()).isNotBlank();

        var orden = get("/api/contactos?orden=CADUCIDAD", titular.token()).json();
        assertThat(orden.get("filas").get(0).get("id").asString()).as("sin tarjeta, al final").isEqualTo(id);
    }

    // ── Quién ve qué ─────────────────────────────────────────────────────────

    @Test
    void cada_despacho_y_cada_colaborador_ve_solo_sus_plazos() {
        Sesion colaborador = altaUsuario(titular, "COLABORADOR");
        String suyo = crear(titular, "Suyo", "GENERAL", "\"colaboradorId\":\"" + usuarioId(colaborador) + "\"");
        String ajeno = crear(titular, "Ajeno", "GENERAL", null);
        guardarTarjeta(titular, suyo, HOY.plusYears(1));
        guardarTarjeta(titular, ajeno, HOY.plusYears(1));

        assertThat(plazos(titular, "")).hasSize(2);

        // Ver plazos es un permiso propio: por defecto, ni el colaborador externo ni Facturación lo tienen
        Sesion facturacion = altaUsuario(titular, "FACTURACION");
        assertThat(get("/api/plazos", colaborador.token()).estado()).isEqualTo(403);
        assertThat(get("/api/plazos", facturacion.token()).estado()).isEqualTo(403);
        assertThat(get("/api/plazos/resumen", facturacion.token()).estado()).isEqualTo(403);
        // La ficha de su propio cliente (con su renovación) sí la ve
        assertThat(get("/api/contactos/" + suyo + "/residencia", colaborador.token()).estado()).isEqualTo(200);

        // Si el despacho se lo concede, el colaborador ve solo los plazos de los clientes que aportó
        var permiso = put("/api/roles/COLABORADOR/permisos", titular.token(),
                "{\"permisos\":[\"CONTACTOS_VER\",\"EXPEDIENTES_VER\",\"DOCUMENTOS_VER\",\"PLAZOS_VER\"]}");
        assertThat(permiso.estado()).as(permiso.cuerpo()).isEqualTo(200);
        List<JsonNode> delColaborador = plazos(colaborador, "");
        assertThat(delColaborador).hasSize(1);
        assertThat(delColaborador.getFirst().get("contactoId").asString()).isEqualTo(suyo);
        assertThat(get("/api/contactos/" + ajeno + "/residencia", colaborador.token()).estado()).isEqualTo(404);

        Sesion otro = sesionEnNuevoDespacho(titular, "Despacho ajeno");
        assertThat(plazos(otro, "")).isEmpty();
        assertThat(get("/api/contactos/" + suyo + "/residencia", otro.token()).estado()).isEqualTo(404);
    }
}
