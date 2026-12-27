package es.geex.contactos.domain;

import es.geex.compartido.domain.DespachoId;
import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Ficha de un contacto (cliente principal, vinculado o referido; persona física o jurídica).
 *
 * <p>Reglas:
 * <ul>
 *   <li>Código de cliente y fecha de alta automáticos (pág. 7).</li>
 *   <li>"Que no se pueda guardar la ficha del cliente si no están" teléfono y correo (pág. 10): ambos para
 *       los clientes; al menos uno de los dos para un contacto vinculado (un menor o un familiar puede no
 *       tener correo propio).</li>
 *   <li>Borrar la envía a la papelera; desde allí se restaura o se elimina definitivamente.</li>
 * </ul>
 */
public class Contacto {

    public static final int LONGITUD_MAXIMA_OTROS_DATOS = 5000;

    private final UUID id;
    private final DespachoId despachoId;
    private final int codigo;
    private final LocalDate fechaAlta;
    private DatosContacto datos;
    private MediosContacto medios;
    private String otrosDatos;
    private Map<String, Object> campos;
    private final Map<CaraDocumento, ArchivoAdjunto> documento;
    private final Instant creadoEn;
    private final UsuarioId creadoPor;
    private Instant actualizadoEn;
    private final long version;
    private Instant borradoEn;
    private UsuarioId borradoPor;

    private Contacto(UUID id, DespachoId despachoId, int codigo, LocalDate fechaAlta, DatosContacto datos,
                     MediosContacto medios, String otrosDatos, Map<String, Object> campos,
                     Map<CaraDocumento, ArchivoAdjunto> documento, Instant creadoEn, UsuarioId creadoPor,
                     Instant actualizadoEn, long version, Instant borradoEn, UsuarioId borradoPor) {
        this.id = Objects.requireNonNull(id);
        this.despachoId = Objects.requireNonNull(despachoId);
        this.codigo = codigo;
        this.fechaAlta = Objects.requireNonNull(fechaAlta);
        this.datos = Objects.requireNonNull(datos);
        this.medios = Objects.requireNonNull(medios);
        this.otrosDatos = otrosDatos;
        this.campos = new LinkedHashMap<>(campos == null ? Map.of() : campos);
        this.documento = new EnumMap<>(CaraDocumento.class);
        if (documento != null) {
            this.documento.putAll(documento);
        }
        this.creadoEn = Objects.requireNonNull(creadoEn);
        this.creadoPor = creadoPor;
        this.actualizadoEn = Objects.requireNonNull(actualizadoEn);
        this.version = version;
        this.borradoEn = borradoEn;
        this.borradoPor = borradoPor;
    }

    public static Contacto nuevo(DespachoId despacho, int codigo, DatosContacto datos, MediosContacto medios,
                                 String otrosDatos, Map<String, Object> campos, UsuarioId autor, Instant ahora,
                                 LocalDate hoy) {
        Contacto contacto = new Contacto(UUID.randomUUID(), despacho, codigo, hoy, datos, medios,
                limpiarOtrosDatos(otrosDatos), campos, null, ahora, autor, ahora, 0, null, null);
        contacto.validar(hoy);
        return contacto;
    }

    public static Contacto reconstruir(UUID id, DespachoId despacho, int codigo, LocalDate fechaAlta,
                                       DatosContacto datos, MediosContacto medios, String otrosDatos,
                                       Map<String, Object> campos, Map<CaraDocumento, ArchivoAdjunto> documento,
                                       Instant creadoEn, UsuarioId creadoPor, Instant actualizadoEn, long version,
                                       Instant borradoEn, UsuarioId borradoPor) {
        return new Contacto(id, despacho, codigo, fechaAlta, datos, medios, otrosDatos, campos, documento, creadoEn,
                creadoPor, actualizadoEn, version, borradoEn, borradoPor);
    }

    public void modificar(DatosContacto nuevosDatos, MediosContacto nuevosMedios, String nuevosOtrosDatos,
                          Map<String, Object> nuevosCampos, Instant ahora, LocalDate hoy) {
        comprobarQueNoEstaEnPapelera();
        this.datos = Objects.requireNonNull(nuevosDatos);
        this.medios = Objects.requireNonNull(nuevosMedios);
        this.otrosDatos = limpiarOtrosDatos(nuevosOtrosDatos);
        this.campos = new LinkedHashMap<>(nuevosCampos == null ? Map.of() : nuevosCampos);
        this.actualizadoEn = ahora;
        validar(hoy);
    }

    /** Sustituye una cara del documento; devuelve la anterior para borrarla del almacén. */
    public Optional<ArchivoAdjunto> adjuntarDocumento(CaraDocumento cara, ArchivoAdjunto archivo, Instant ahora) {
        comprobarQueNoEstaEnPapelera();
        this.actualizadoEn = ahora;
        return Optional.ofNullable(documento.put(cara, Objects.requireNonNull(archivo)));
    }

    public Optional<ArchivoAdjunto> quitarDocumento(CaraDocumento cara, Instant ahora) {
        comprobarQueNoEstaEnPapelera();
        this.actualizadoEn = ahora;
        return Optional.ofNullable(documento.remove(cara));
    }

    public void enviarAPapelera(UsuarioId quien, Instant ahora) {
        comprobarQueNoEstaEnPapelera();
        this.borradoEn = ahora;
        this.borradoPor = quien;
        this.actualizadoEn = ahora;
    }

    public void restaurar(Instant ahora) {
        if (!estaEnPapelera()) {
            throw new ReglaNegocioException("CONTACTO_NO_BORRADO", "El contacto no está en la papelera");
        }
        this.borradoEn = null;
        this.borradoPor = null;
        this.actualizadoEn = ahora;
    }

    public void comprobarQueEstaEnPapelera() {
        if (!estaEnPapelera()) {
            throw new ReglaNegocioException("CONTACTO_NO_BORRADO",
                    "Solo se eliminan definitivamente los contactos que están en la papelera");
        }
    }

    public boolean estaEnPapelera() {
        return borradoEn != null;
    }

    /** Código visible del cliente, con ceros a la izquierda (00042). */
    public String codigoVisible() {
        return codigoVisible(codigo);
    }

    public static String codigoVisible(int codigo) {
        return String.format("%05d", codigo);
    }

    public String nombreCompleto() {
        return datos.nombreCompleto();
    }

    /** Lo que encuentra el buscador del listado: código, nombre, documento, teléfonos y correos. */
    public String textoBusqueda() {
        Stream<String> partes = Stream.of(
                Stream.of(codigoVisible(), datos.nombreCompleto(),
                        datos.documento() == null ? null : datos.documento().numero()),
                medios.telefonos().stream().flatMap(t -> Stream.of(t.numero(), t.cifras())),
                medios.emails().stream().map(MediosContacto.Email::direccion)).flatMap(s -> s);
        return TextoBusqueda.normalizar(partes.filter(Objects::nonNull).collect(Collectors.joining(" ")));
    }

    private void validar(LocalDate hoy) {
        datos.comprobarFechas(hoy);
        boolean hayTelefono = !medios.telefonos().isEmpty();
        boolean hayEmail = !medios.emails().isEmpty();
        if (datos.esVinculado()) {
            if (!hayTelefono && !hayEmail) {
                throw new ReglaNegocioException("MEDIO_CONTACTO_OBLIGATORIO",
                        "Añade al menos un teléfono o un correo electrónico");
            }
        } else if (!hayTelefono || !hayEmail) {
            throw new ReglaNegocioException("MEDIO_CONTACTO_OBLIGATORIO", !hayTelefono && !hayEmail
                    ? "Para guardar la ficha hacen falta al menos un teléfono y un correo electrónico"
                    : !hayTelefono ? "Falta el teléfono: un cliente necesita al menos un teléfono y un correo electrónico"
                    : "Falta el correo electrónico: un cliente necesita al menos un teléfono y un correo electrónico");
        }
    }

    private void comprobarQueNoEstaEnPapelera() {
        if (estaEnPapelera()) {
            throw new ReglaNegocioException("CONTACTO_EN_PAPELERA",
                    "El contacto está en la papelera: restáuralo antes de modificarlo");
        }
    }

    private static String limpiarOtrosDatos(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpio = texto.strip();
        if (limpio.length() > LONGITUD_MAXIMA_OTROS_DATOS) {
            throw new ReglaNegocioException("TEXTO_DEMASIADO_LARGO",
                    "«Otros datos» no puede superar los " + LONGITUD_MAXIMA_OTROS_DATOS + " caracteres");
        }
        return limpio;
    }

    public UUID id() { return id; }
    public DespachoId despachoId() { return despachoId; }
    public int codigo() { return codigo; }
    public LocalDate fechaAlta() { return fechaAlta; }
    public DatosContacto datos() { return datos; }
    public MediosContacto medios() { return medios; }
    public String otrosDatos() { return otrosDatos; }
    public Map<String, Object> campos() { return Map.copyOf(campos); }
    public Map<CaraDocumento, ArchivoAdjunto> documento() { return Map.copyOf(documento); }
    public Instant creadoEn() { return creadoEn; }
    public UsuarioId creadoPor() { return creadoPor; }
    public Instant actualizadoEn() { return actualizadoEn; }
    public long version() { return version; }
    public Instant borradoEn() { return borradoEn; }
    public UsuarioId borradoPor() { return borradoPor; }
}
