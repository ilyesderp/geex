package es.geex.configuracion.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.configuracion.application.port.out.VistaGuardadaRepository;
import es.geex.configuracion.domain.ListaConVistas;
import es.geex.configuracion.domain.VistaGuardada;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class VistaGuardadaJdbcAdapter implements VistaGuardadaRepository {

    private final NamedParameterJdbcTemplate jdbc;

    VistaGuardadaJdbcAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<VistaGuardada> listar(DespachoId despacho, UsuarioId usuario, ListaConVistas lista) {
        return jdbc.query("""
                        select id, despacho_id, usuario_id, lista, nombre, configuracion::text as configuracion,
                               predeterminada, creada_en
                        from vistas_guardadas where despacho_id = :d and usuario_id = :u and lista = :l""",
                new MapSqlParameterSource("d", despacho.valor()).addValue("u", usuario.valor())
                        .addValue("l", lista.name()),
                VistaGuardadaJdbcAdapter::mapear);
    }

    @Override
    public void guardar(VistaGuardada v) {
        var parametros = new MapSqlParameterSource()
                .addValue("id", v.id())
                .addValue("despacho", v.despachoId().valor())
                .addValue("usuario", v.usuarioId().valor())
                .addValue("lista", v.lista().name())
                .addValue("nombre", v.nombre())
                .addValue("configuracion", v.configuracion())
                .addValue("predeterminada", v.predeterminada())
                .addValue("creada", Timestamp.from(v.creadaEn()));
        jdbc.update("""
                insert into vistas_guardadas (id, despacho_id, usuario_id, lista, nombre, configuracion, predeterminada,
                                              creada_en)
                values (:id, :despacho, :usuario, :lista, :nombre, cast(:configuracion as jsonb), :predeterminada,
                        :creada)
                on conflict (id) do update set nombre = excluded.nombre, configuracion = excluded.configuracion,
                                               predeterminada = excluded.predeterminada""", parametros);
    }

    @Override
    public void eliminar(UUID id) {
        jdbc.update("delete from vistas_guardadas where id = :id", new MapSqlParameterSource("id", id));
    }

    private static VistaGuardada mapear(ResultSet rs, int fila) throws SQLException {
        return VistaGuardada.reconstruir(
                rs.getObject("id", UUID.class),
                new DespachoId(rs.getObject("despacho_id", UUID.class)),
                new UsuarioId(rs.getObject("usuario_id", UUID.class)),
                ListaConVistas.valueOf(rs.getString("lista")),
                rs.getString("nombre"),
                rs.getString("configuracion"),
                rs.getBoolean("predeterminada"),
                rs.getTimestamp("creada_en").toInstant());
    }
}
