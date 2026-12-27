package es.geex.contactos.application.port.out;

import java.util.Map;

/** Lo que la ficha necesita del módulo Configuración: listas desplegables y campos personalizados. */
public interface ConfiguracionPort {

    /** Códigos de una lista desplegable del despacho, con si están activos. */
    Map<String, Boolean> codigos(Lista lista);

    /** Valores de los campos personalizados, comprobados y normalizados (conserva los de campos desactivados). */
    Map<String, Object> validarCampos(Map<String, Object> valores, Map<String, Object> anteriores);

    enum Lista {
        TIPO_PERSONA, GENERO, TIPO_CLIENTE, TIPO_DOCUMENTO_IDENTIDAD, REGIMEN, NACIONALIDAD, ESTADO_CIVIL,
        PARENTESCO, TIPO_DIRECCION, TIPO_RESIDENCIA, SUPUESTO_NACIONALIDAD
    }
}
