package es.geex.plazos.application.port.out;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.UsuarioId;
import es.geex.plazos.domain.ReglaNacionalidad;
import es.geex.plazos.domain.ReglaRenovacion;
import java.time.Instant;
import java.util.List;

/** Las reglas que el despacho ha cambiado; las demás son las de la norma ({@code ReglasPorDefecto}). */
public interface ReglaRepository {

    List<ReglaRenovacion> listarRenovacion(DespachoId despacho);

    List<ReglaNacionalidad> listarNacionalidad(DespachoId despacho);

    void guardar(DespachoId despacho, ReglaRenovacion regla, UsuarioId autor, Instant ahora);

    void guardar(DespachoId despacho, ReglaNacionalidad regla, UsuarioId autor, Instant ahora);

    void eliminarRenovacion(DespachoId despacho, String regimen);

    void eliminarNacionalidad(DespachoId despacho, String supuesto);
}
