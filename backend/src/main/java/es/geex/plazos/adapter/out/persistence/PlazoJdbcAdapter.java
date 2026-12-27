package es.geex.plazos.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.plazos.application.port.in.ConsultaPlazosUseCase.FiltroPlazos;
import es.geex.plazos.application.port.out.PlazoRepository;
import es.geex.plazos.domain.Plazo;
import es.geex.plazos.domain.Plazo.DatosContactoPlazo;
import es.geex.plazos.domain.TipoPlazo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class PlazoJdbcAdapter implements PlazoRepository {

    private static final String COLUMNAS = """
            p.id, p.contacto_id, p.tipo, p.contacto_codigo, p.contacto_nombre, p.contacto_documento,
            p.colaborador_id, p.en_papelera, p.clave_regla, p.tipo_residencia, p.siguiente_tipo, p.fecha_base,
            p.fecha_aviso, p.fecha_apertura, p.fecha_vencimiento, p.limite_sin_prorroga, p.fecha_limite,
            p.presentada_el, p.calendario_confirmado""";

    /**
     * El estado de hoy, igual que {@code PlazoRenovacion.estado} y {@code PlazoNacionalidad.estado} (una prueba
     * de integración comprueba que coinciden): se calcula aquí para poder filtrar y ordenar en la base de datos.
     */
    private static final String ESTADO = """
            case when p.tipo = 'NACIONALIDAD' then
                   case when :hoy < p.fecha_aviso then 'PROXIMA'
                        when :hoy < p.fecha_vencimiento then 'AVISAR'
                        else 'PUEDE_SOLICITARLA' end
                 when p.presentada_el is not null then 'PRESENTADA'
                 when :hoy < p.fecha_aviso and (p.fecha_apertura is null or :hoy < p.fecha_apertura) then 'PROXIMA'
                 when p.fecha_apertura is not null and :hoy < p.fecha_apertura then 'AVISAR'
                 when :hoy <= p.fecha_vencimiento then 'EN_PLAZO'
                 when :hoy <= p.fecha_limite then 'CADUCADA_CON_SANCION'
                 else 'FUERA_DE_PLAZO' end""";

    /** Fecha del siguiente paso según el estado ({@code null} si no queda ninguno). */
    private static final String HITO = """
            case b.estado
                 when 'PROXIMA' then least(b.fecha_aviso, coalesce(b.fecha_apertura, b.fecha_aviso))
                 when 'AVISAR' then case when b.tipo = 'NACIONALIDAD' then b.fecha_vencimiento else b.fecha_apertura end
                 when 'EN_PLAZO' then b.fecha_vencimiento
                 when 'CADUCADA_CON_SANCION' then b.fecha_limite
                 when 'FUERA_DE_PLAZO' then b.fecha_limite
                 else null end""";

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock reloj;

    PlazoJdbcAdapter(NamedParameterJdbcTemplate jdbc, Clock reloj) {
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    @Override
    public Optional<Plazo> buscar(DespachoId despacho, UUID contactoId, TipoPlazo tipo) {
        return jdbc.query("select " + COLUMNAS + " from plazos p where p.despacho_id = :d and p.contacto_id = :c "
                                + "and p.tipo = :t",
                        new MapSqlParameterSource("d", despacho.valor()).addValue("c", contactoId)
                                .addValue("t", tipo.name()),
                        PlazoJdbcAdapter::mapear)
                .stream().findFirst();
    }

    @Override
    public void guardar(DespachoId despacho, Plazo plazo) {
        guardarTodos(despacho, List.of(plazo));
    }

    @Override
    public void guardarTodos(DespachoId despacho, Collection<Plazo> plazos) {
        if (plazos.isEmpty()) {
            return;
        }
        var ahora = java.sql.Timestamp.from(reloj.instant());
        MapSqlParameterSource[] lotes = plazos.stream().map(p -> new MapSqlParameterSource()
                .addValue("id", p.id())
                .addValue("d", despacho.valor())
                .addValue("contacto", p.contactoId())
                .addValue("tipo", p.tipo().name())
                .addValue("codigo", p.contacto().codigo())
                .addValue("nombre", p.contacto().nombre())
                .addValue("documento", p.contacto().documento())
                .addValue("colaborador", p.contacto().colaboradorId())
                .addValue("papelera", p.contacto().enPapelera())
                .addValue("texto", textoBusqueda(p.contacto()))
                .addValue("regla", p.claveRegla())
                .addValue("tipoResidencia", p.tipoResidencia())
                .addValue("siguiente", p.siguienteTipo())
                .addValue("base", p.fechaBase())
                .addValue("aviso", p.aviso())
                .addValue("apertura", p.apertura())
                .addValue("vencimiento", p.vencimiento())
                .addValue("sinProrroga", p.limiteSinProrroga())
                .addValue("limite", p.limite())
                .addValue("presentada", p.presentadaEl())
                .addValue("confirmado", p.calendarioConfirmado())
                .addValue("ahora", ahora)).toArray(MapSqlParameterSource[]::new);
        jdbc.batchUpdate("""
                insert into plazos (id, despacho_id, contacto_id, tipo, contacto_codigo, contacto_nombre,
                    contacto_documento, colaborador_id, en_papelera, texto_busqueda, clave_regla, tipo_residencia,
                    siguiente_tipo, fecha_base, fecha_aviso, fecha_apertura, fecha_vencimiento, limite_sin_prorroga,
                    fecha_limite, presentada_el, calendario_confirmado, actualizado_en)
                values (:id, :d, :contacto, :tipo, :codigo, :nombre, :documento, :colaborador, :papelera, :texto,
                    :regla, :tipoResidencia, :siguiente, :base, :aviso, :apertura, :vencimiento, :sinProrroga,
                    :limite, :presentada, :confirmado, :ahora)
                on conflict (contacto_id, tipo) do update set
                    contacto_codigo = excluded.contacto_codigo, contacto_nombre = excluded.contacto_nombre,
                    contacto_documento = excluded.contacto_documento, colaborador_id = excluded.colaborador_id,
                    en_papelera = excluded.en_papelera, texto_busqueda = excluded.texto_busqueda,
                    clave_regla = excluded.clave_regla, tipo_residencia = excluded.tipo_residencia,
                    siguiente_tipo = excluded.siguiente_tipo, fecha_base = excluded.fecha_base,
                    fecha_aviso = excluded.fecha_aviso, fecha_apertura = excluded.fecha_apertura,
                    fecha_vencimiento = excluded.fecha_vencimiento,
                    limite_sin_prorroga = excluded.limite_sin_prorroga, fecha_limite = excluded.fecha_limite,
                    presentada_el = excluded.presentada_el, calendario_confirmado = excluded.calendario_confirmado,
                    actualizado_en = excluded.actualizado_en""", lotes);
    }

    @Override
    public void eliminar(DespachoId despacho, UUID contactoId, TipoPlazo tipo) {
        jdbc.update("delete from plazos where despacho_id = :d and contacto_id = :c and tipo = :t",
                new MapSqlParameterSource("d", despacho.valor()).addValue("c", contactoId).addValue("t", tipo.name()));
    }

    @Override
    public List<Plazo> listarDeContactos(DespachoId despacho, Collection<UUID> contactos) {
        if (contactos.isEmpty()) {
            return List.of();
        }
        return jdbc.query("select " + COLUMNAS + " from plazos p where p.despacho_id = :d and p.contacto_id in (:c)",
                new MapSqlParameterSource("d", despacho.valor()).addValue("c", contactos), PlazoJdbcAdapter::mapear);
    }

    @Override
    public List<Plazo> listarTodos(DespachoId despacho) {
        return jdbc.query("select " + COLUMNAS + " from plazos p where p.despacho_id = :d",
                new MapSqlParameterSource("d", despacho.valor()), PlazoJdbcAdapter::mapear);
    }

    @Override
    public Pagina buscar(DespachoId despacho, FiltroPlazos filtro, LocalDate hoy, UsuarioId soloColaborador,
                         int desde, int limite) {
        MapSqlParameterSource p = new MapSqlParameterSource("d", despacho.valor()).addValue("hoy", hoy);
        String base = base(filtro, soloColaborador, p);
        String estados = "";
        if (!filtro.estados().isEmpty()) {
            estados = " where b.estado in (:estados)";
            p.addValue("estados", filtro.estados());
        }
        long total = jdbc.queryForObject("with b as (" + base + ") select count(*) from b" + estados, p, Long.class);
        p.addValue("desde", desde).addValue("limite", limite);
        List<Plazo> filas = jdbc.query("with b as (" + base + ") select b.*, " + HITO + " as hito from b" + estados
                + " order by " + orden(filtro) + " offset :desde limit :limite", p, PlazoJdbcAdapter::mapear);
        return new Pagina(filas, total);
    }

    @Override
    public Map<String, Long> contarPorEstado(DespachoId despacho, LocalDate hoy, UsuarioId soloColaborador) {
        MapSqlParameterSource p = new MapSqlParameterSource("d", despacho.valor()).addValue("hoy", hoy);
        String base = base(new FiltroPlazos(null, null, null, null, null, null, null, false), soloColaborador, p);
        Map<String, Long> resultado = new HashMap<>();
        jdbc.query("with b as (" + base + ") select b.tipo, b.estado, count(*) as n from b group by b.tipo, b.estado",
                p, (ResultSet rs) -> {
                    resultado.put(rs.getString("tipo") + ":" + rs.getString("estado"), rs.getLong("n"));
                });
        return resultado;
    }

    @Override
    public List<DespachoId> despachosConPlazos() {
        return jdbc.query("select distinct despacho_id from plazos", Map.of(),
                (rs, i) -> new DespachoId(rs.getObject(1, UUID.class)));
    }

    /** Plazos del despacho fuera de la papelera, con los filtros (excepto el estado) y su estado de hoy. */
    private static String base(FiltroPlazos f, UsuarioId soloColaborador, MapSqlParameterSource p) {
        List<String> condiciones = new ArrayList<>(List.of("p.despacho_id = :d", "not p.en_papelera"));
        if (soloColaborador != null) {
            condiciones.add("p.colaborador_id = :colaborador");
            p.addValue("colaborador", soloColaborador.valor());
        }
        String busqueda = normalizar(f.busqueda());
        if (!busqueda.isEmpty()) {
            String[] palabras = busqueda.split(" ");
            for (int i = 0; i < Math.min(palabras.length, 8); i++) {
                condiciones.add("p.texto_busqueda like :palabra" + i + " escape '\\'");
                p.addValue("palabra" + i, "%" + palabras[i].replace("\\", "\\\\").replace("%", "\\%")
                        .replace("_", "\\_") + "%");
            }
        }
        if (!f.tipos().isEmpty()) {
            condiciones.add("p.tipo in (:tipos)");
            p.addValue("tipos", f.tipos().stream().map(Enum::name).collect(Collectors.toSet()));
        }
        if (!f.reglas().isEmpty()) {
            condiciones.add("p.clave_regla in (:reglas)");
            p.addValue("reglas", f.reglas());
        }
        if (!f.anios().isEmpty()) {
            condiciones.add("extract(year from p.fecha_vencimiento)::int in (:anios)");
            p.addValue("anios", f.anios());
        }
        if (!f.meses().isEmpty()) {
            condiciones.add("extract(month from p.fecha_vencimiento)::int in (:meses)");
            p.addValue("meses", f.meses());
        }
        return "select p.*, " + ESTADO + " as estado from plazos p where " + String.join(" and ", condiciones);
    }

    private static String orden(FiltroPlazos f) {
        String dir = f.descendente() ? " desc" : " asc";
        String nombre = "b.contacto_nombre collate \"es-x-icu\"" + dir + ", b.contacto_codigo" + dir;
        return switch (f.orden()) {
            case SIGUIENTE_HITO -> "hito" + dir + " nulls last, " + nombre;
            case VENCIMIENTO -> "b.fecha_vencimiento" + dir + ", " + nombre;
            case AVISO -> "b.fecha_aviso" + dir + ", " + nombre;
            case LIMITE -> "b.fecha_limite" + dir + " nulls last, " + nombre;
            case NOMBRE -> nombre;
            case CODIGO -> "b.contacto_codigo" + dir;
        };
    }

    private static String textoBusqueda(DatosContactoPlazo c) {
        return normalizar(c.nombre() + " " + (c.documento() == null ? "" : c.documento()) + " "
                + String.format("%05d", c.codigo()));
    }

    /** Sin tildes ni mayúsculas (como el buscador de contactos). */
    static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    private static Plazo mapear(ResultSet rs, int fila) throws SQLException {
        return new Plazo(
                rs.getObject("id", UUID.class),
                rs.getObject("contacto_id", UUID.class),
                TipoPlazo.valueOf(rs.getString("tipo")),
                new DatosContactoPlazo(rs.getInt("contacto_codigo"), rs.getString("contacto_nombre"),
                        rs.getString("contacto_documento"), rs.getObject("colaborador_id", UUID.class),
                        rs.getBoolean("en_papelera")),
                rs.getString("clave_regla"),
                rs.getString("tipo_residencia"),
                rs.getString("siguiente_tipo"),
                fecha(rs, "fecha_base"),
                fecha(rs, "fecha_aviso"),
                fecha(rs, "fecha_apertura"),
                fecha(rs, "fecha_vencimiento"),
                fecha(rs, "limite_sin_prorroga"),
                fecha(rs, "fecha_limite"),
                fecha(rs, "presentada_el"),
                rs.getBoolean("calendario_confirmado"));
    }

    private static LocalDate fecha(ResultSet rs, String columna) throws SQLException {
        return rs.getObject(columna, LocalDate.class);
    }
}
