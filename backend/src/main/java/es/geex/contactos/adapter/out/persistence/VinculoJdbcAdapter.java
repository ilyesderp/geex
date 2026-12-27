package es.geex.contactos.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.contactos.application.port.out.VinculoRepository;
import es.geex.contactos.domain.Vinculo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class VinculoJdbcAdapter implements VinculoRepository {

    private static final String COLUMNAS =
            "id, despacho_id, contacto_id, vinculado_id, parentesco, detalle, creado_en, creado_por";

    private final NamedParameterJdbcTemplate jdbc;

    VinculoJdbcAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Vinculo> listar(UUID contacto) {
        return jdbc.query("select " + COLUMNAS + " from contacto_vinculos where contacto_id = :c or vinculado_id = :c"
                + " order by creado_en", new MapSqlParameterSource("c", contacto), VinculoJdbcAdapter::mapear);
    }

    @Override
    public Optional<Vinculo> buscar(UUID id) {
        return jdbc.query("select " + COLUMNAS + " from contacto_vinculos where id = :id",
                new MapSqlParameterSource("id", id), VinculoJdbcAdapter::mapear).stream().findFirst();
    }

    @Override
    public boolean existe(UUID uno, UUID otro) {
        Boolean existe = jdbc.queryForObject("""
                        select exists(select 1 from contacto_vinculos
                                      where (contacto_id = :a and vinculado_id = :b)
                                         or (contacto_id = :b and vinculado_id = :a))""",
                new MapSqlParameterSource("a", uno).addValue("b", otro), Boolean.class);
        return Boolean.TRUE.equals(existe);
    }

    @Override
    public void guardar(Vinculo v) {
        jdbc.update("insert into contacto_vinculos (" + COLUMNAS + ") values (:id, :d, :c, :v, :parentesco, :detalle,"
                        + " :creado, :autor)",
                new MapSqlParameterSource("id", v.id()).addValue("d", v.despachoId().valor())
                        .addValue("c", v.contactoId()).addValue("v", v.vinculadoId())
                        .addValue("parentesco", v.parentesco()).addValue("detalle", v.detalle())
                        .addValue("creado", Timestamp.from(v.creadoEn()))
                        .addValue("autor", v.creadoPor() == null ? null : v.creadoPor().valor()));
    }

    @Override
    public void eliminar(UUID id) {
        jdbc.update("delete from contacto_vinculos where id = :id", new MapSqlParameterSource("id", id));
    }

    private static Vinculo mapear(ResultSet rs, int fila) throws SQLException {
        return new Vinculo(rs.getObject("id", UUID.class), new DespachoId(rs.getObject("despacho_id", UUID.class)),
                rs.getObject("contacto_id", UUID.class), rs.getObject("vinculado_id", UUID.class),
                rs.getString("parentesco"), rs.getString("detalle"), rs.getTimestamp("creado_en").toInstant(),
                ContactoJdbcAdapter.usuario(rs, "creado_por"));
    }
}
