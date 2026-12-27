package es.geex.contactos.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.contactos.application.port.out.ResidenciaRepository;
import es.geex.contactos.domain.Residencia;
import es.geex.contactos.domain.SituacionResidencia;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class ResidenciaJdbcAdapter implements ResidenciaRepository {

    private final NamedParameterJdbcTemplate jdbc;

    ResidenciaJdbcAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SituacionResidencia cargarParaModificar(DespachoId despacho, UUID contactoId) {
        return cargar(despacho, contactoId, " for update");
    }

    @Override
    public SituacionResidencia cargar(DespachoId despacho, UUID contactoId) {
        return cargar(despacho, contactoId, "");
    }

    private SituacionResidencia cargar(DespachoId despacho, UUID contactoId, String bloqueo) {
        MapSqlParameterSource p = new MapSqlParameterSource("d", despacho.valor()).addValue("c", contactoId);
        // Primero la fila del contacto (y su bloqueo, si se pide); después sus tarjetas
        Object[] datos = jdbc.queryForObject("""
                        select fecha_residencia_inicial, siguiente_tipo_residencia, supuesto_nacionalidad,
                               segundo_apellido_nacionalidad
                        from contactos where despacho_id = :d and id = :c""" + bloqueo, p,
                (rs, i) -> new Object[] {rs.getObject("fecha_residencia_inicial", LocalDate.class),
                        rs.getString("siguiente_tipo_residencia"), rs.getString("supuesto_nacionalidad"),
                        rs.getString("segundo_apellido_nacionalidad")});
        List<Residencia> tarjetas = jdbc.query("""
                        select id, tipo, fecha_concesion, fecha_caducidad, presentada_el, vigente, creado_en, creado_por,
                               actualizado_en
                        from contacto_residencias where despacho_id = :d and contacto_id = :c order by creado_en""", p,
                (rs, i) -> new Residencia(
                        rs.getObject("id", UUID.class),
                        rs.getString("tipo"),
                        rs.getObject("fecha_concesion", LocalDate.class),
                        rs.getObject("fecha_caducidad", LocalDate.class),
                        rs.getObject("presentada_el", LocalDate.class),
                        rs.getBoolean("vigente"),
                        rs.getTimestamp("creado_en").toInstant(),
                        rs.getObject("creado_por", UUID.class) == null ? null
                                : new UsuarioId(rs.getObject("creado_por", UUID.class)),
                        rs.getTimestamp("actualizado_en").toInstant()));
        return new SituacionResidencia(contactoId, (LocalDate) datos[0], (String) datos[1], (String) datos[2],
                (String) datos[3], tarjetas);
    }

    @Override
    public void guardar(DespachoId despacho, SituacionResidencia s) {
        jdbc.update("""
                        update contactos set fecha_residencia_inicial = :inicio, siguiente_tipo_residencia = :siguiente,
                               supuesto_nacionalidad = :supuesto, segundo_apellido_nacionalidad = :apellido
                        where despacho_id = :d and id = :c""",
                new MapSqlParameterSource("d", despacho.valor())
                        .addValue("c", s.contactoId())
                        .addValue("inicio", s.fechaResidenciaInicial())
                        .addValue("siguiente", s.siguienteTipo())
                        .addValue("supuesto", s.supuestoNacionalidad())
                        .addValue("apellido", s.segundoApellidoNacionalidad()));
        // Primero se archiva la que deja de estar vigente: el índice único admite una sola vigente
        List<Residencia> ordenadas = s.tarjetas().stream()
                .sorted((a, b) -> Boolean.compare(a.vigente(), b.vigente())).toList();
        for (Residencia r : ordenadas) {
            jdbc.update("""
                            insert into contacto_residencias (id, despacho_id, contacto_id, tipo, fecha_concesion,
                                fecha_caducidad, presentada_el, vigente, creado_en, creado_por, actualizado_en)
                            values (:id, :d, :c, :tipo, :concesion, :caducidad, :presentada, :vigente, :creado,
                                :creadoPor, :actualizado)
                            on conflict (id) do update set tipo = excluded.tipo,
                                fecha_concesion = excluded.fecha_concesion, fecha_caducidad = excluded.fecha_caducidad,
                                presentada_el = excluded.presentada_el, vigente = excluded.vigente,
                                actualizado_en = excluded.actualizado_en""",
                    new MapSqlParameterSource("id", r.id())
                            .addValue("d", despacho.valor())
                            .addValue("c", s.contactoId())
                            .addValue("tipo", r.tipo())
                            .addValue("concesion", r.fechaConcesion())
                            .addValue("caducidad", r.fechaCaducidad())
                            .addValue("presentada", r.presentadaEl())
                            .addValue("vigente", r.vigente())
                            .addValue("creado", Timestamp.from(r.creadoEn()))
                            .addValue("creadoPor", r.creadoPor() == null ? null : r.creadoPor().valor())
                            .addValue("actualizado", Timestamp.from(r.actualizadoEn())));
        }
    }
}
