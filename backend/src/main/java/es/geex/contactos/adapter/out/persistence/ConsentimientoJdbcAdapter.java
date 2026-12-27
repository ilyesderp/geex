package es.geex.contactos.adapter.out.persistence;

import es.geex.compartido.domain.ClaveArchivo;
import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.TipoArchivo;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.adapter.out.persistence.ContactoJdbcAdapter.ArchivoJson;
import es.geex.contactos.application.port.out.ConsentimientoRepository;
import es.geex.contactos.domain.ArchivoAdjunto;
import es.geex.contactos.domain.Consentimiento;
import es.geex.contactos.domain.Consentimiento.TipoConsentimiento;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Historial de consentimientos: solo se insertan filas, nunca se modifican. */
@Component
class ConsentimientoJdbcAdapter implements ConsentimientoRepository {

    private static final String COLUMNAS = "id, despacho_id, contacto_id, tipo, otorgado, fecha,"
            + " documento::text as documento, registrado_por, registrado_en";

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    ConsentimientoJdbcAdapter(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public List<Consentimiento> listar(UUID contacto) {
        return jdbc.query("select " + COLUMNAS + " from contacto_consentimientos where contacto_id = :c"
                + " order by registrado_en desc", new MapSqlParameterSource("c", contacto), this::mapear);
    }

    @Override
    public Optional<Consentimiento> buscar(UUID id) {
        return jdbc.query("select " + COLUMNAS + " from contacto_consentimientos where id = :id",
                new MapSqlParameterSource("id", id), this::mapear).stream().findFirst();
    }

    @Override
    public void guardar(Consentimiento c) {
        ArchivoAdjunto a = c.documento();
        jdbc.update("""
                        insert into contacto_consentimientos (id, despacho_id, contacto_id, tipo, otorgado, fecha,
                                                              documento, registrado_por, registrado_en)
                        values (:id, :d, :c, :tipo, :otorgado, :fecha, cast(:documento as jsonb), :autor, :registrado)""",
                new MapSqlParameterSource("id", c.id()).addValue("d", c.despachoId().valor())
                        .addValue("c", c.contactoId()).addValue("tipo", c.tipo().name())
                        .addValue("otorgado", c.otorgado()).addValue("fecha", Date.valueOf(c.fecha()))
                        .addValue("documento", a == null ? null : json.writeValueAsString(new ArchivoJson(
                                a.clave().valor(), a.nombre(), a.tipo().name(), a.tamano(), a.subidoEn())))
                        .addValue("autor", c.registradoPor().valor())
                        .addValue("registrado", Timestamp.from(c.registradoEn())));
    }

    private Consentimiento mapear(ResultSet rs, int fila) throws SQLException {
        String documento = rs.getString("documento");
        ArchivoAdjunto adjunto = null;
        if (documento != null) {
            ArchivoJson a = json.readValue(documento, ArchivoJson.class);
            adjunto = new ArchivoAdjunto(new ClaveArchivo(a.clave()), a.nombre(), TipoArchivo.valueOf(a.tipo()),
                    a.tamano(), a.subidoEn());
        }
        return new Consentimiento(rs.getObject("id", UUID.class),
                new DespachoId(rs.getObject("despacho_id", UUID.class)), rs.getObject("contacto_id", UUID.class),
                TipoConsentimiento.valueOf(rs.getString("tipo")), rs.getBoolean("otorgado"),
                rs.getDate("fecha").toLocalDate(), adjunto, new UsuarioId(rs.getObject("registrado_por", UUID.class)),
                rs.getTimestamp("registrado_en").toInstant());
    }
}
