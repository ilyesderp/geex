package es.geex.contactos.adapter.out.persistence;

import es.geex.compartido.domain.DespachoId;
import es.geex.contactos.application.port.out.ContadorRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Contador por despacho en una sola sentencia atómica: con altas simultáneas, PostgreSQL bloquea la fila
 * y cada transacción obtiene un número distinto.
 */
@Component
class ContadorJdbcAdapter implements ContadorRepository {

    private final NamedParameterJdbcTemplate jdbc;

    ContadorJdbcAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long siguiente(DespachoId despacho, String contador) {
        Long valor = jdbc.queryForObject("""
                        insert into contadores (despacho_id, nombre, ultimo) values (:d, :n, 1)
                        on conflict (despacho_id, nombre) do update set ultimo = contadores.ultimo + 1
                        returning ultimo""",
                new MapSqlParameterSource("d", despacho.valor()).addValue("n", contador), Long.class);
        if (valor == null) {
            throw new IllegalStateException("No se pudo obtener el siguiente número de " + contador);
        }
        return valor;
    }
}
