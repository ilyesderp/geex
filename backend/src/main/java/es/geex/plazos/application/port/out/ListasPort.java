package es.geex.plazos.application.port.out;

import java.util.List;

/** Valores activos de las listas desplegables de régimen y de supuesto de nacionalidad (Configuración). */
public interface ListasPort {

    List<Valor> regimenes();

    List<Valor> supuestosNacionalidad();

    record Valor(String codigo, String etiqueta) {
    }
}
