package es.geex.contactos.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.out.NotaRepository;
import es.geex.contactos.domain.Nota;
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
class NotaJdbcAdapter implements NotaRepository {

    private static final String COLUMNAS = "id, despacho_id, contacto_id, texto, autor_id, creada_en";

    private final NamedParameterJdbcTemplate jdbc;

    NotaJdbcAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Nota> listar(UUID contacto) {
        return jdbc.query("select " + COLUMNAS + " from contacto_notas where contacto_id = :c order by creada_en desc",
                new MapSqlParameterSource("c", contacto), NotaJdbcAdapter::mapear);
    }

    @Override
    public Optional<Nota> buscar(UUID id) {
        return jdbc.query("select " + COLUMNAS + " from contacto_notas where id = :id",
                new MapSqlParameterSource("id", id), NotaJdbcAdapter::mapear).stream().findFirst();
    }

    @Override
    public void guardar(Nota n) {
        jdbc.update("insert into contacto_notas (" + COLUMNAS + ") values (:id, :d, :c, :texto, :autor, :creada)",
                new MapSqlParameterSource("id", n.id()).addValue("d", n.despachoId().valor())
                        .addValue("c", n.contactoId()).addValue("texto", n.texto())
                        .addValue("autor", n.autorId().valor()).addValue("creada", Timestamp.from(n.creadaEn())));
    }

    @Override
    public void eliminar(UUID id) {
        jdbc.update("delete from contacto_notas where id = :id", new MapSqlParameterSource("id", id));
    }

    private static Nota mapear(ResultSet rs, int fila) throws SQLException {
        return new Nota(rs.getObject("id", UUID.class), new DespachoId(rs.getObject("despacho_id", UUID.class)),
                rs.getObject("contacto_id", UUID.class), rs.getString("texto"),
                new UsuarioId(rs.getObject("autor_id", UUID.class)), rs.getTimestamp("creada_en").toInstant());
    }
}
