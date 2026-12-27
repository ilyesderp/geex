package es.geex.configuracion.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.configuracion.application.port.out.CampoPersonalizadoRepository;
import es.geex.configuracion.domain.CampoPersonalizado;
import es.geex.configuracion.domain.EntidadPersonalizable;
import es.geex.configuracion.domain.TipoCampo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
class CampoPersonalizadoJdbcAdapter implements CampoPersonalizadoRepository {

    private static final String COLUMNAS =
            "id, despacho_id, entidad, clave, etiqueta, tipo, opciones, orden, activo, version";
    private static final TypeReference<List<String>> LISTA_TEXTOS = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    CampoPersonalizadoJdbcAdapter(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public List<CampoPersonalizado> listar(DespachoId despacho, EntidadPersonalizable entidad) {
        return jdbc.query("select " + COLUMNAS + " from campos_personalizados where despacho_id = :d and entidad = :e"
                        + " order by orden, etiqueta",
                new MapSqlParameterSource("d", despacho.valor()).addValue("e", entidad.name()), this::mapear);
    }

    @Override
    public Optional<CampoPersonalizado> buscar(DespachoId despacho, UUID id) {
        return jdbc.query("select " + COLUMNAS + " from campos_personalizados where despacho_id = :d and id = :id",
                new MapSqlParameterSource("d", despacho.valor()).addValue("id", id), this::mapear).stream().findFirst();
    }

    @Override
    public void guardar(CampoPersonalizado campo) {
        int actualizadas = jdbc.update("""
                update campos_personalizados set etiqueta = :etiqueta, opciones = cast(:opciones as jsonb),
                       orden = :orden, activo = :activo, version = version + 1
                where id = :id and version = :version""", parametros(campo));
        if (actualizadas == 0) {
            if (buscar(campo.despachoId(), campo.id()).isPresent()) {
                throw new ObjectOptimisticLockingFailureException(CampoPersonalizado.class, campo.id());
            }
            jdbc.update("insert into campos_personalizados (" + COLUMNAS + ") values (:id, :despacho, :entidad,"
                    + " :clave, :etiqueta, :tipo, cast(:opciones as jsonb), :orden, :activo, 0)", parametros(campo));
        }
    }

    @Override
    public void guardarTodos(Collection<CampoPersonalizado> campos) {
        campos.forEach(this::guardar);
    }

    private MapSqlParameterSource parametros(CampoPersonalizado c) {
        return new MapSqlParameterSource()
                .addValue("id", c.id())
                .addValue("despacho", c.despachoId().valor())
                .addValue("entidad", c.entidad().name())
                .addValue("clave", c.clave())
                .addValue("etiqueta", c.etiqueta())
                .addValue("tipo", c.tipo().name())
                .addValue("opciones", json.writeValueAsString(c.opciones()))
                .addValue("orden", c.orden())
                .addValue("activo", c.activo())
                .addValue("version", c.version());
    }

    private CampoPersonalizado mapear(ResultSet rs, int fila) throws SQLException {
        return CampoPersonalizado.reconstruir(
                rs.getObject("id", UUID.class),
                new DespachoId(rs.getObject("despacho_id", UUID.class)),
                EntidadPersonalizable.valueOf(rs.getString("entidad")),
                rs.getString("clave"),
                TipoCampo.valueOf(rs.getString("tipo")),
                rs.getString("etiqueta"),
                json.readValue(rs.getString("opciones"), LISTA_TEXTOS),
                rs.getInt("orden"),
                rs.getBoolean("activo"),
                rs.getLong("version"));
    }
}
