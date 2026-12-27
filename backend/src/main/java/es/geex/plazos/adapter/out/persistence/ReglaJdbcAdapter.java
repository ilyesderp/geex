package es.geex.plazos.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.plazos.application.port.out.ReglaRepository;
import es.geex.plazos.domain.Duracion;
import es.geex.plazos.domain.ReglaNacionalidad;
import es.geex.plazos.domain.ReglaRenovacion;
import es.geex.plazos.domain.UnidadPlazo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class ReglaJdbcAdapter implements ReglaRepository {

    private final NamedParameterJdbcTemplate jdbc;

    ReglaJdbcAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ReglaRenovacion> listarRenovacion(DespachoId despacho) {
        return jdbc.query("select * from reglas_renovacion where despacho_id = :d",
                new MapSqlParameterSource("d", despacho.valor()), (rs, i) -> new ReglaRenovacion(
                        rs.getString("regimen"),
                        duracion(rs, "aviso"),
                        duracion(rs, "apertura"),
                        duracion(rs, "posterior"),
                        rs.getString("fundamento")));
    }

    @Override
    public List<ReglaNacionalidad> listarNacionalidad(DespachoId despacho) {
        return jdbc.query("select * from reglas_nacionalidad where despacho_id = :d",
                new MapSqlParameterSource("d", despacho.valor()), (rs, i) -> new ReglaNacionalidad(
                        rs.getString("supuesto"),
                        duracion(rs, "requisito"),
                        duracion(rs, "aviso"),
                        rs.getString("fundamento")));
    }

    @Override
    public void guardar(DespachoId despacho, ReglaRenovacion r, UsuarioId autor, Instant ahora) {
        MapSqlParameterSource p = new MapSqlParameterSource("d", despacho.valor())
                .addValue("regimen", r.regimen())
                .addValue("fundamento", r.fundamento())
                .addValue("ahora", Timestamp.from(ahora))
                .addValue("autor", autor == null ? null : autor.valor());
        parametros(p, "aviso", r.aviso());
        parametros(p, "apertura", r.apertura());
        parametros(p, "posterior", r.posterior());
        jdbc.update("""
                insert into reglas_renovacion (despacho_id, regimen, aviso_cantidad, aviso_unidad, apertura_cantidad,
                    apertura_unidad, posterior_cantidad, posterior_unidad, fundamento, actualizado_en, actualizado_por)
                values (:d, :regimen, :avisoCantidad, :avisoUnidad, :aperturaCantidad, :aperturaUnidad,
                    :posteriorCantidad, :posteriorUnidad, :fundamento, :ahora, :autor)
                on conflict (despacho_id, regimen) do update set
                    aviso_cantidad = excluded.aviso_cantidad, aviso_unidad = excluded.aviso_unidad,
                    apertura_cantidad = excluded.apertura_cantidad, apertura_unidad = excluded.apertura_unidad,
                    posterior_cantidad = excluded.posterior_cantidad, posterior_unidad = excluded.posterior_unidad,
                    fundamento = excluded.fundamento, actualizado_en = excluded.actualizado_en,
                    actualizado_por = excluded.actualizado_por""", p);
    }

    @Override
    public void guardar(DespachoId despacho, ReglaNacionalidad r, UsuarioId autor, Instant ahora) {
        MapSqlParameterSource p = new MapSqlParameterSource("d", despacho.valor())
                .addValue("supuesto", r.supuesto())
                .addValue("fundamento", r.fundamento())
                .addValue("ahora", Timestamp.from(ahora))
                .addValue("autor", autor == null ? null : autor.valor());
        parametros(p, "requisito", r.requisito());
        parametros(p, "aviso", r.aviso());
        jdbc.update("""
                insert into reglas_nacionalidad (despacho_id, supuesto, requisito_cantidad, requisito_unidad,
                    aviso_cantidad, aviso_unidad, fundamento, actualizado_en, actualizado_por)
                values (:d, :supuesto, :requisitoCantidad, :requisitoUnidad, :avisoCantidad, :avisoUnidad,
                    :fundamento, :ahora, :autor)
                on conflict (despacho_id, supuesto) do update set
                    requisito_cantidad = excluded.requisito_cantidad, requisito_unidad = excluded.requisito_unidad,
                    aviso_cantidad = excluded.aviso_cantidad, aviso_unidad = excluded.aviso_unidad,
                    fundamento = excluded.fundamento, actualizado_en = excluded.actualizado_en,
                    actualizado_por = excluded.actualizado_por""", p);
    }

    @Override
    public void eliminarRenovacion(DespachoId despacho, String regimen) {
        jdbc.update("delete from reglas_renovacion where despacho_id = :d and regimen = :r",
                new MapSqlParameterSource("d", despacho.valor()).addValue("r", regimen));
    }

    @Override
    public void eliminarNacionalidad(DespachoId despacho, String supuesto) {
        jdbc.update("delete from reglas_nacionalidad where despacho_id = :d and supuesto = :s",
                new MapSqlParameterSource("d", despacho.valor()).addValue("s", supuesto));
    }

    private static void parametros(MapSqlParameterSource p, String nombre, Duracion duracion) {
        p.addValue(nombre + "Cantidad", duracion == null ? null : duracion.cantidad());
        p.addValue(nombre + "Unidad", duracion == null ? null : duracion.unidad().name());
    }

    private static Duracion duracion(ResultSet rs, String prefijo) throws SQLException {
        String unidad = rs.getString(prefijo + "_unidad");
        return unidad == null ? null : new Duracion(rs.getInt(prefijo + "_cantidad"), UnidadPlazo.valueOf(unidad));
    }
}
