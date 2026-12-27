package es.geex.contactos.adapter.out.persistence;

import es.geex.compartido.domain.ClaveArchivo;
import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.TipoArchivo;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.CampoOrden;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.ConsultaContactos;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.FilaContacto;
import es.geex.contactos.application.port.in.ListadoContactosUseCase.PaginaContactos;
import es.geex.contactos.application.port.out.ContactoRepository;
import es.geex.contactos.domain.ArchivoAdjunto;
import es.geex.contactos.domain.CaraDocumento;
import es.geex.contactos.domain.Contacto;
import es.geex.contactos.domain.DatosContacto;
import es.geex.contactos.domain.DocumentoIdentidad;
import es.geex.contactos.domain.MediosContacto;
import es.geex.contactos.domain.TextoBusqueda;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fichas de contacto con JDBC. Los medios de contacto, los campos personalizados y los archivos del
 * documento se guardan como JSONB en la misma fila: la ficha se lee y se guarda de una vez (con su
 * versión para detectar ediciones simultáneas).
 */
@Component
class ContactoJdbcAdapter implements ContactoRepository {

    private static final String COLUMNAS = """
            id, despacho_id, codigo, fecha_alta, tipo_persona, tipo_cliente, residente, genero, nombre, apellido1,
            apellido2, tipo_documento, numero_documento, regimen, nacionalidad, fecha_nacimiento, lugar_nacimiento,
            nombre_padre, nombre_madre, estado_civil, colaborador_id, numero_hijos, hijos_menores_nacidos_espana,
            medios::text as medios, otros_datos, campos::text as campos, documento_anverso::text as documento_anverso,
            documento_reverso::text as documento_reverso, creado_en, creado_por, actualizado_en, version, borrado_en,
            borrado_por""";

    /** La tarjeta vigente (como mucho una por contacto: índice único parcial). */
    private static final String RESIDENCIA_VIGENTE =
            "left join contacto_residencias r on r.contacto_id = c.id and r.vigente\n";

    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    ContactoJdbcAdapter(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<Contacto> buscar(DespachoId despacho, UUID id) {
        return jdbc.query("select " + COLUMNAS + " from contactos where despacho_id = :d and id = :id",
                new MapSqlParameterSource("d", despacho.valor()).addValue("id", id), this::mapear).stream().findFirst();
    }

    @Override
    public List<Contacto> buscarVarios(DespachoId despacho, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query("select " + COLUMNAS + " from contactos where despacho_id = :d and id in (:ids)",
                new MapSqlParameterSource("d", despacho.valor()).addValue("ids", ids), this::mapear);
    }

    @Override
    public void guardar(Contacto c) {
        MapSqlParameterSource p = parametros(c);
        int actualizadas = jdbc.update("""
                update contactos set tipo_persona = :tipoPersona, tipo_cliente = :tipoCliente, residente = :residente,
                       genero = :genero, nombre = :nombre, apellido1 = :apellido1, apellido2 = :apellido2,
                       tipo_documento = :tipoDocumento, numero_documento = :numeroDocumento, regimen = :regimen,
                       nacionalidad = :nacionalidad, fecha_nacimiento = :fechaNacimiento,
                       lugar_nacimiento = :lugarNacimiento, nombre_padre = :nombrePadre, nombre_madre = :nombreMadre,
                       estado_civil = :estadoCivil, colaborador_id = :colaborador, numero_hijos = :numeroHijos,
                       hijos_menores_nacidos_espana = :hijosEspana, medios = cast(:medios as jsonb),
                       telefono1 = :telefono1, telefono2 = :telefono2, email = :email, otros_datos = :otrosDatos,
                       campos = cast(:campos as jsonb), documento_anverso = cast(:anverso as jsonb),
                       documento_reverso = cast(:reverso as jsonb), texto_busqueda = :texto,
                       actualizado_en = :actualizado, borrado_en = :borrado, borrado_por = :borradoPor,
                       version = version + 1
                where id = :id and version = :version""", p);
        if (actualizadas == 0) {
            if (buscar(c.despachoId(), c.id()).isPresent()) {
                throw new ObjectOptimisticLockingFailureException(Contacto.class, c.id());
            }
            jdbc.update("""
                    insert into contactos (id, despacho_id, codigo, fecha_alta, tipo_persona, tipo_cliente, residente,
                        genero, nombre, apellido1, apellido2, tipo_documento, numero_documento, regimen, nacionalidad,
                        fecha_nacimiento, lugar_nacimiento, nombre_padre, nombre_madre, estado_civil, colaborador_id,
                        numero_hijos, hijos_menores_nacidos_espana, medios, telefono1, telefono2, email, otros_datos,
                        campos, documento_anverso, documento_reverso, texto_busqueda, creado_en, creado_por,
                        actualizado_en, version, borrado_en, borrado_por)
                    values (:id, :despacho, :codigo, :fechaAlta, :tipoPersona, :tipoCliente, :residente, :genero,
                        :nombre, :apellido1, :apellido2, :tipoDocumento, :numeroDocumento, :regimen, :nacionalidad,
                        :fechaNacimiento, :lugarNacimiento, :nombrePadre, :nombreMadre, :estadoCivil, :colaborador,
                        :numeroHijos, :hijosEspana, cast(:medios as jsonb), :telefono1, :telefono2, :email,
                        :otrosDatos, cast(:campos as jsonb), cast(:anverso as jsonb), cast(:reverso as jsonb), :texto,
                        :creado, :creadoPor, :actualizado, 0, :borrado, :borradoPor)""", p);
        }
    }

    @Override
    public void eliminar(UUID id) {
        jdbc.update("delete from contactos where id = :id", new MapSqlParameterSource("id", id));
    }

    @Override
    public boolean existeDocumento(DespachoId despacho, String tipo, String numero, UUID excepto) {
        Boolean existe = jdbc.queryForObject("""
                        select exists(select 1 from contactos where despacho_id = :d and tipo_documento = :t
                                      and numero_documento = :n and borrado_en is null
                                      and (cast(:excepto as uuid) is null or id <> :excepto))""",
                new MapSqlParameterSource("d", despacho.valor()).addValue("t", tipo).addValue("n", numero)
                        .addValue("excepto", excepto), Boolean.class);
        return Boolean.TRUE.equals(existe);
    }

    @Override
    public List<Contacto> listarPapelera(DespachoId despacho, UsuarioId soloColaborador) {
        var p = new MapSqlParameterSource("d", despacho.valor())
                .addValue("colaborador", soloColaborador == null ? null : soloColaborador.valor());
        return jdbc.query("select " + COLUMNAS + " from contactos where despacho_id = :d and borrado_en is not null"
                + " and (cast(:colaborador as uuid) is null or colaborador_id = :colaborador)"
                + " order by borrado_en desc", p, this::mapear);
    }

    // ── Listado ──────────────────────────────────────────────────────────────

    @Override
    public PaginaContactos listar(DespachoId despacho, ConsultaContactos consulta, UsuarioId soloColaborador,
                                  int desde, int limite) {
        MapSqlParameterSource p = new MapSqlParameterSource("d", despacho.valor());
        String filtro = filtro(consulta, soloColaborador, p);
        Long total = jdbc.queryForObject("select count(*) from contactos c " + RESIDENCIA_VIGENTE + " where "
                + filtro, p, Long.class);
        if (total == null || total == 0 || desde >= total) {
            return new PaginaContactos(List.of(), total == null ? 0 : total);
        }
        p.addValue("limite", limite).addValue("desde", desde);
        List<FilaContacto> filas = jdbc.query("""
                select c.id, c.codigo, c.fecha_alta, c.tipo_persona, c.tipo_cliente, c.nombre, c.apellido1,
                       c.apellido2, c.tipo_documento, c.numero_documento, c.telefono1, c.telefono2, c.email,
                       c.nacionalidad, c.regimen, c.residente, c.colaborador_id, c.campos::text as campos,
                       r.tipo as tipo_residencia, r.fecha_caducidad, c.siguiente_tipo_residencia
                from contactos c
                """ + RESIDENCIA_VIGENTE + uniones(consulta.orden()) + " where " + filtro + " order by " + orden(consulta)
                + " limit :limite offset :desde", p, this::mapearFila);
        return new PaginaContactos(filas, total);
    }

    /** Condiciones fijas con parámetros: ningún texto de la petición se concatena en el SQL. */
    private static String filtro(ConsultaContactos q, UsuarioId soloColaborador, MapSqlParameterSource p) {
        List<String> condiciones = new ArrayList<>(List.of("c.despacho_id = :d", "c.borrado_en is null"));
        if (soloColaborador != null) {
            condiciones.add("c.colaborador_id = :soloColaborador");
            p.addValue("soloColaborador", soloColaborador.valor());
        }
        String busqueda = TextoBusqueda.normalizar(q.busqueda());
        if (!busqueda.isEmpty()) {
            String[] palabras = busqueda.split(" ");
            for (int i = 0; i < Math.min(palabras.length, 8); i++) {
                condiciones.add("c.texto_busqueda like :palabra" + i + " escape '\\'");
                p.addValue("palabra" + i, "%" + palabras[i].replace("\\", "\\\\").replace("%", "\\%")
                        .replace("_", "\\_") + "%");
            }
        }
        enLista(condiciones, p, "c.tipo_cliente", "tiposCliente", q.tiposCliente());
        enLista(condiciones, p, "c.tipo_persona", "tiposPersona", q.tiposPersona());
        enLista(condiciones, p, "c.nacionalidad", "nacionalidades", q.nacionalidades());
        enLista(condiciones, p, "c.regimen", "regimenes", q.regimenes());
        if (!q.aniosCaducidad().isEmpty()) {
            condiciones.add("extract(year from r.fecha_caducidad)::int in (:aniosCaducidad)");
            p.addValue("aniosCaducidad", q.aniosCaducidad());
        }
        if (!q.mesesCaducidad().isEmpty()) {
            condiciones.add("extract(month from r.fecha_caducidad)::int in (:mesesCaducidad)");
            p.addValue("mesesCaducidad", q.mesesCaducidad());
        }
        if (q.residente() != null) {
            condiciones.add("c.residente = :residente");
            p.addValue("residente", q.residente());
        }
        if (!q.procedencias().isEmpty()) {
            List<String> opciones = new ArrayList<>();
            if (q.procedencias().contains(ConsultaContactos.PROCEDENCIA_DIRECTA)) {
                opciones.add("c.colaborador_id is null");
            }
            List<UUID> colaboradores = q.procedencias().stream()
                    .filter(v -> !ConsultaContactos.PROCEDENCIA_DIRECTA.equals(v))
                    .map(ContactoJdbcAdapter::uuidOVacio).flatMap(Optional::stream).toList();
            if (!colaboradores.isEmpty()) {
                opciones.add("c.colaborador_id in (:colaboradores)");
                p.addValue("colaboradores", colaboradores);
            }
            condiciones.add(opciones.isEmpty() ? "false" : "(" + String.join(" or ", opciones) + ")");
        }
        return String.join(" and ", condiciones);
    }

    private static void enLista(List<String> condiciones, MapSqlParameterSource p, String columna, String nombre,
                                Collection<String> valores) {
        if (!valores.isEmpty()) {
            condiciones.add(columna + " in (:" + nombre + ")");
            p.addValue(nombre, valores);
        }
    }

    /** Para ordenar por nacionalidad, régimen o tipo de cliente se usa su nombre en la lista del despacho. */
    private static String uniones(CampoOrden orden) {
        String lista = switch (orden) {
            case NACIONALIDAD -> "NACIONALIDAD";
            case REGIMEN -> "REGIMEN";
            case TIPO_CLIENTE -> "TIPO_CLIENTE";
            default -> null;
        };
        if (lista == null) {
            return "";
        }
        String columna = switch (orden) {
            case NACIONALIDAD -> "c.nacionalidad";
            case REGIMEN -> "c.regimen";
            default -> "c.tipo_cliente";
        };
        return "left join valores_catalogo v on v.despacho_id = c.despacho_id and v.catalogo_codigo = '" + lista
                + "' and v.codigo = " + columna + "\n";
    }

    private static String orden(ConsultaContactos q) {
        String dir = q.descendente() ? " desc" : " asc";
        String nombre = "coalesce(c.apellido1, c.nombre) collate \"es-x-icu\"" + dir
                + ", c.apellido2 collate \"es-x-icu\"" + dir + ", c.nombre collate \"es-x-icu\"" + dir;
        return switch (q.orden()) {
            case NOMBRE -> nombre + ", c.codigo" + dir;
            case CODIGO -> "c.codigo" + dir;
            case FECHA_ALTA -> "c.fecha_alta" + dir + ", c.codigo" + dir;
            // Los que no tienen tarjeta, al final
            case CADUCIDAD -> "r.fecha_caducidad" + dir + " nulls last, " + nombre + ", c.codigo";
            // Los que no tienen el dato, al final; después, por nombre
            case NACIONALIDAD, REGIMEN, TIPO_CLIENTE -> "v.etiqueta collate \"es-x-icu\"" + dir + " nulls last, "
                    + nombre + ", c.codigo";
        };
    }

    // ── Mapeo ────────────────────────────────────────────────────────────────

    private MapSqlParameterSource parametros(Contacto c) {
        DatosContacto d = c.datos();
        MediosContacto m = c.medios();
        Map<String, Object> medios = new LinkedHashMap<>();
        medios.put("telefonos", m.telefonos());
        medios.put("emails", m.emails());
        medios.put("direcciones", m.direcciones());
        return new MapSqlParameterSource()
                .addValue("id", c.id())
                .addValue("despacho", c.despachoId().valor())
                .addValue("codigo", c.codigo())
                .addValue("fechaAlta", Date.valueOf(c.fechaAlta()))
                .addValue("tipoPersona", d.tipoPersona())
                .addValue("tipoCliente", d.tipoCliente())
                .addValue("residente", d.residente())
                .addValue("genero", d.genero())
                .addValue("nombre", d.nombre())
                .addValue("apellido1", d.apellido1())
                .addValue("apellido2", d.apellido2())
                .addValue("tipoDocumento", d.documento() == null ? null : d.documento().tipo())
                .addValue("numeroDocumento", d.documento() == null ? null : d.documento().numero())
                .addValue("regimen", d.regimen())
                .addValue("nacionalidad", d.nacionalidad())
                .addValue("fechaNacimiento", d.fechaNacimiento() == null ? null : Date.valueOf(d.fechaNacimiento()))
                .addValue("lugarNacimiento", d.lugarNacimiento())
                .addValue("nombrePadre", d.nombrePadre())
                .addValue("nombreMadre", d.nombreMadre())
                .addValue("estadoCivil", d.estadoCivil())
                .addValue("colaborador", d.colaboradorId() == null ? null : d.colaboradorId().valor())
                .addValue("numeroHijos", d.numeroHijos())
                .addValue("hijosEspana", d.hijosMenoresNacidosEspana())
                .addValue("medios", json.writeValueAsString(medios))
                .addValue("telefono1", m.telefonos().isEmpty() ? null : m.telefonos().get(0).numero())
                .addValue("telefono2", m.telefonos().size() < 2 ? null : m.telefonos().get(1).numero())
                .addValue("email", m.emails().isEmpty() ? null : m.emails().get(0).direccion())
                .addValue("otrosDatos", c.otrosDatos())
                .addValue("campos", json.writeValueAsString(c.campos()))
                .addValue("anverso", archivoJson(c.documento().get(CaraDocumento.ANVERSO)))
                .addValue("reverso", archivoJson(c.documento().get(CaraDocumento.REVERSO)))
                .addValue("texto", c.textoBusqueda())
                .addValue("creado", Timestamp.from(c.creadoEn()))
                .addValue("creadoPor", c.creadoPor() == null ? null : c.creadoPor().valor())
                .addValue("actualizado", Timestamp.from(c.actualizadoEn()))
                .addValue("version", c.version())
                .addValue("borrado", c.borradoEn() == null ? null : Timestamp.from(c.borradoEn()))
                .addValue("borradoPor", c.borradoPor() == null ? null : c.borradoPor().valor());
    }

    private Contacto mapear(ResultSet rs, int fila) throws SQLException {
        String tipoDocumento = rs.getString("tipo_documento");
        String numeroDocumento = rs.getString("numero_documento");
        DatosContacto datos = new DatosContacto(
                rs.getString("tipo_persona"), rs.getString("tipo_cliente"), rs.getBoolean("residente"),
                rs.getString("genero"), rs.getString("nombre"), rs.getString("apellido1"), rs.getString("apellido2"),
                numeroDocumento == null ? null : new DocumentoIdentidad(tipoDocumento, numeroDocumento),
                rs.getString("regimen"), rs.getString("nacionalidad"), fecha(rs, "fecha_nacimiento"),
                rs.getString("lugar_nacimiento"), rs.getString("nombre_padre"), rs.getString("nombre_madre"),
                rs.getString("estado_civil"), usuario(rs, "colaborador_id"),
                rs.getObject("numero_hijos", Integer.class),
                rs.getObject("hijos_menores_nacidos_espana", Boolean.class));
        Map<CaraDocumento, ArchivoAdjunto> documento = new EnumMap<>(CaraDocumento.class);
        archivo(rs.getString("documento_anverso")).ifPresent(a -> documento.put(CaraDocumento.ANVERSO, a));
        archivo(rs.getString("documento_reverso")).ifPresent(a -> documento.put(CaraDocumento.REVERSO, a));
        return Contacto.reconstruir(
                rs.getObject("id", UUID.class), new DespachoId(rs.getObject("despacho_id", UUID.class)),
                rs.getInt("codigo"), rs.getDate("fecha_alta").toLocalDate(), datos,
                json.readValue(rs.getString("medios"), MediosJson.class).aDominio(),
                rs.getString("otros_datos"), json.readValue(rs.getString("campos"), MAPA), documento,
                rs.getTimestamp("creado_en").toInstant(), usuario(rs, "creado_por"),
                rs.getTimestamp("actualizado_en").toInstant(), rs.getLong("version"),
                instante(rs, "borrado_en"), usuario(rs, "borrado_por"));
    }

    private FilaContacto mapearFila(ResultSet rs, int fila) throws SQLException {
        String nombre = rs.getString("nombre");
        String apellido1 = rs.getString("apellido1");
        String apellido2 = rs.getString("apellido2");
        String completo = String.join(" ", Stream.of(nombre, apellido1, apellido2).filter(Objects::nonNull).toList());
        return new FilaContacto(rs.getObject("id", UUID.class), Contacto.codigoVisible(rs.getInt("codigo")),
                rs.getDate("fecha_alta").toLocalDate(), rs.getString("tipo_persona"), rs.getString("tipo_cliente"),
                nombre, apellido1, apellido2, completo, rs.getString("tipo_documento"),
                rs.getString("numero_documento"), rs.getString("telefono1"), rs.getString("telefono2"),
                rs.getString("email"), rs.getString("nacionalidad"), rs.getString("regimen"),
                rs.getBoolean("residente"), rs.getObject("colaborador_id", UUID.class),
                json.readValue(rs.getString("campos"), MAPA), rs.getString("tipo_residencia"),
                rs.getObject("fecha_caducidad", LocalDate.class), rs.getString("siguiente_tipo_residencia"),
                null, null, null);
    }

    private String archivoJson(ArchivoAdjunto a) {
        return a == null ? null : json.writeValueAsString(new ArchivoJson(a.clave().valor(), a.nombre(),
                a.tipo().name(), a.tamano(), a.subidoEn()));
    }

    private Optional<ArchivoAdjunto> archivo(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        ArchivoJson a = json.readValue(texto, ArchivoJson.class);
        return Optional.of(new ArchivoAdjunto(new ClaveArchivo(a.clave()), a.nombre(), TipoArchivo.valueOf(a.tipo()),
                a.tamano(), a.subidoEn()));
    }

    static LocalDate fecha(ResultSet rs, String columna) throws SQLException {
        Date valor = rs.getDate(columna);
        return valor == null ? null : valor.toLocalDate();
    }

    static Instant instante(ResultSet rs, String columna) throws SQLException {
        Timestamp valor = rs.getTimestamp(columna);
        return valor == null ? null : valor.toInstant();
    }

    static UsuarioId usuario(ResultSet rs, String columna) throws SQLException {
        UUID valor = rs.getObject(columna, UUID.class);
        return valor == null ? null : new UsuarioId(valor);
    }

    private static Optional<UUID> uuidOVacio(String texto) {
        try {
            return Optional.of(UUID.fromString(texto));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Forma JSON de un archivo adjunto (también la usa la tabla de consentimientos). */
    record ArchivoJson(String clave, String nombre, String tipo, long tamano, Instant subidoEn) {
    }

    record MediosJson(List<MediosContacto.Telefono> telefonos, List<MediosContacto.Email> emails,
                      List<MediosContacto.Direccion> direcciones) {

        MediosContacto aDominio() {
            return new MediosContacto(telefonos, emails, direcciones);
        }
    }
}
