package es.geex.contactos.domain;

import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.UsuarioId;
import java.time.LocalDate;

/**
 * Datos genéricos de un contacto ("normalmente son invariables", pág. 7), iguales para el cliente
 * principal y sus contactos vinculados. Los valores de las listas desplegables son sus códigos.
 *
 * <p>En una persona jurídica el nombre es la razón social y no hay apellidos, género, estado civil,
 * padres ni hijos: esos datos se descartan.
 *
 * @param colaboradorId procedencia: el colaborador externo que aportó el cliente, o {@code null} si es
 *                      cliente directo del despacho
 */
public record DatosContacto(
        String tipoPersona,
        String tipoCliente,
        boolean residente,
        String genero,
        String nombre,
        String apellido1,
        String apellido2,
        DocumentoIdentidad documento,
        String regimen,
        String nacionalidad,
        LocalDate fechaNacimiento,
        String lugarNacimiento,
        String nombrePadre,
        String nombreMadre,
        String estadoCivil,
        UsuarioId colaboradorId,
        Integer numeroHijos,
        Boolean hijosMenoresNacidosEspana) {

    public DatosContacto {
        tipoPersona = obligatorio(tipoPersona, "TIPO_PERSONA_OBLIGATORIO", "Indica si es persona física o jurídica");
        tipoCliente = obligatorio(tipoCliente, "TIPO_CLIENTE_OBLIGATORIO", "Indica el tipo de cliente");
        nombre = MediosContacto.texto(nombre, 150);
        if (nombre == null) {
            throw new ReglaNegocioException("NOMBRE_OBLIGATORIO", esJuridica(tipoPersona)
                    ? "La razón social es obligatoria" : "El nombre es obligatorio");
        }
        lugarNacimiento = MediosContacto.texto(lugarNacimiento, 150);
        regimen = vacioANulo(regimen);
        nacionalidad = vacioANulo(nacionalidad);
        if (esJuridica(tipoPersona)) {
            apellido1 = null;
            apellido2 = null;
            genero = null;
            estadoCivil = null;
            nombrePadre = null;
            nombreMadre = null;
            fechaNacimiento = null;
            numeroHijos = null;
            hijosMenoresNacidosEspana = null;
        } else {
            apellido1 = MediosContacto.texto(apellido1, 100);
            if (apellido1 == null) {
                throw new ReglaNegocioException("APELLIDO_OBLIGATORIO", "El primer apellido es obligatorio");
            }
            apellido2 = MediosContacto.texto(apellido2, 100);
            genero = vacioANulo(genero);
            estadoCivil = vacioANulo(estadoCivil);
            nombrePadre = MediosContacto.texto(nombrePadre, 150);
            nombreMadre = MediosContacto.texto(nombreMadre, 150);
            if (numeroHijos != null && (numeroHijos < 0 || numeroHijos > 30)) {
                throw new ReglaNegocioException("NUMERO_HIJOS_NO_VALIDO", "El número de hijos debe estar entre 0 y 30");
            }
        }
    }

    public boolean esPersonaJuridica() {
        return esJuridica(tipoPersona);
    }

    public boolean esVinculado() {
        return Codigos.CLIENTE_VINCULADO.equals(tipoCliente);
    }

    /** «Nombre Apellido1 Apellido2», o la razón social. */
    public String nombreCompleto() {
        StringBuilder texto = new StringBuilder(nombre);
        if (apellido1 != null) {
            texto.append(' ').append(apellido1);
        }
        if (apellido2 != null) {
            texto.append(' ').append(apellido2);
        }
        return texto.toString();
    }

    void comprobarFechas(LocalDate hoy) {
        if (fechaNacimiento != null && (fechaNacimiento.isAfter(hoy) || fechaNacimiento.getYear() < 1900)) {
            throw new ReglaNegocioException("FECHA_NACIMIENTO_NO_VALIDA", "La fecha de nacimiento no es válida");
        }
    }

    private static boolean esJuridica(String tipoPersona) {
        return Codigos.PERSONA_JURIDICA.equals(tipoPersona);
    }

    private static String obligatorio(String codigo, String error, String mensaje) {
        String limpio = vacioANulo(codigo);
        if (limpio == null) {
            throw new ReglaNegocioException(error, mensaje);
        }
        return limpio;
    }

    private static String vacioANulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
