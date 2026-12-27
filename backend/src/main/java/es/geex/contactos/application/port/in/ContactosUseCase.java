package es.geex.contactos.application.port.in;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Alta, consulta, modificación y borrado (papelera) de la ficha de un contacto. */
public interface ContactosUseCase {

    FichaContacto crearContacto(EntradaContacto entrada);

    FichaContacto obtenerContacto(UUID id);

    FichaContacto modificarContacto(UUID id, EntradaContacto entrada, long version);

    void enviarAPapelera(UUID id);

    FichaContacto restaurarContacto(UUID id);

    /** Solo el titular, y solo desde la papelera. Borra también notas, vínculos, consentimientos y archivos. */
    void eliminarDefinitivamente(UUID id);

    List<ContactoEnPapelera> listarPapelera();

    /** Colaboradores externos que se pueden elegir como procedencia del cliente. */
    List<Colaborador> listarColaboradores();

    /** Datos de la ficha tal como llegan del formulario (códigos de las listas desplegables). */
    record EntradaContacto(
            String tipoPersona, String tipoCliente, boolean residente, String genero,
            String nombre, String apellido1, String apellido2,
            String tipoDocumento, String numeroDocumento,
            String regimen, String nacionalidad, LocalDate fechaNacimiento, String lugarNacimiento,
            String nombrePadre, String nombreMadre, String estadoCivil,
            UUID colaboradorId, Integer numeroHijos, Boolean hijosMenoresNacidosEspana,
            List<TelefonoDto> telefonos, List<EmailDto> emails, List<DireccionDto> direcciones,
            String otrosDatos, Map<String, Object> campos) {
    }

    record TelefonoDto(String numero, String observaciones) {
    }

    record EmailDto(String direccion, String observaciones) {
    }

    record DireccionDto(String tipo, String via, String codigoPostal, String municipio, String provincia, String pais,
                        String observaciones) {
    }

    record FichaContacto(
            UUID id, String codigo, LocalDate fechaAlta,
            String tipoPersona, String tipoCliente, boolean residente, String genero,
            String nombre, String apellido1, String apellido2, String nombreCompleto,
            String tipoDocumento, String numeroDocumento,
            String regimen, String nacionalidad, LocalDate fechaNacimiento, String lugarNacimiento,
            String nombrePadre, String nombreMadre, String estadoCivil,
            Colaborador colaborador, Integer numeroHijos, Boolean hijosMenoresNacidosEspana,
            List<TelefonoDto> telefonos, List<EmailDto> emails, List<DireccionDto> direcciones,
            String otrosDatos, Map<String, Object> campos,
            ArchivoVista documentoAnverso, ArchivoVista documentoReverso,
            EstadoLopd lopd,
            Instant creadoEn, Instant actualizadoEn, long version, boolean enPapelera) {
    }

    record ArchivoVista(String nombre, String tipo, long tamano, Instant subidoEn) {
    }

    /**
     * Consentimientos vigentes: {@code null} si nunca se ha registrado.
     *
     * @param pendiente falta el consentimiento de tratamiento de datos (obligatorio)
     */
    record EstadoLopd(Boolean tratamientoDatos, Boolean comunicacionesComerciales, boolean pendiente) {
    }

    record Colaborador(UUID id, String nombre, boolean activo) {
    }

    record ContactoEnPapelera(UUID id, String codigo, String nombreCompleto, String tipoCliente, Instant borradoEn,
                              String borradoPor) {
    }
}
