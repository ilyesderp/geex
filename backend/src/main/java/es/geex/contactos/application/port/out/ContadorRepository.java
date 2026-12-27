package es.geex.contactos.application.port.out;

import es.geex.compartido.domain.DespachoId;

/** Numeración correlativa por despacho, sin huecos por altas simultáneas (cada número se usa una vez). */
public interface ContadorRepository {

    long siguiente(DespachoId despacho, String contador);
}
