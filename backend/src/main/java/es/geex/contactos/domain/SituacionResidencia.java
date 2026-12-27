package es.geex.contactos.domain;

import es.geex.compartido.domain.ReglaNegocioException;
import es.geex.compartido.domain.UsuarioId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Residencia y nacionalidad de un contacto (apartados 9 y 10 de la ficha, págs. 19-26).
 *
 * <ul>
 *   <li>La tarjeta vigente y el histórico: al registrar una renovación concedida, la vigente pasa al
 *       histórico ("histórico de residencias que le hayamos tramitado al cliente", pág. 23).</li>
 *   <li>"Si marcamos que el cliente no es residente [...] habrá campos que obligatoriamente no podremos
 *       rellenar" (pág. 19): sin residencia no se registran tarjetas.</li>
 *   <li>La fecha de concesión de la residencia inicial es el inicio de la residencia legal, del que se
 *       cuentan los años de la nacionalidad (pág. 24).</li>
 * </ul>
 */
public class SituacionResidencia {

    private static final LocalDate MINIMA = LocalDate.of(1950, 1, 1);

    private final UUID contactoId;
    private LocalDate fechaResidenciaInicial;
    private String siguienteTipo;
    private String supuestoNacionalidad;
    private String segundoApellidoNacionalidad;
    private final List<Residencia> tarjetas;

    public SituacionResidencia(UUID contactoId, LocalDate fechaResidenciaInicial, String siguienteTipo,
                               String supuestoNacionalidad, String segundoApellidoNacionalidad,
                               List<Residencia> tarjetas) {
        this.contactoId = Objects.requireNonNull(contactoId);
        this.fechaResidenciaInicial = fechaResidenciaInicial;
        this.siguienteTipo = siguienteTipo;
        this.supuestoNacionalidad = supuestoNacionalidad;
        this.segundoApellidoNacionalidad = segundoApellidoNacionalidad;
        this.tarjetas = new ArrayList<>(tarjetas == null ? List.of() : tarjetas);
        this.tarjetas.sort(Comparator.comparing(Residencia::creadoEn));
    }

    /**
     * Guarda la tarjeta vigente (la crea si no hay ninguna) y los datos generales de la residencia.
     * Corrige la vigente: para una tarjeta nueva tras una renovación, {@link #registrarRenovacion}.
     */
    public void guardar(boolean residente, String tipo, LocalDate concesion, LocalDate caducidad,
                        String siguiente, LocalDate inicioResidencia, UsuarioId autor, Instant ahora, LocalDate hoy) {
        tipo = vacioANulo(tipo);
        boolean hayTarjeta = tipo != null || concesion != null || caducidad != null;
        if (!residente && (hayTarjeta || inicioResidencia != null)) {
            throw noResidente();
        }
        comprobarFechas(concesion, caducidad, hoy);
        comprobarPasada(inicioResidencia, hoy, "La fecha de concesión de la residencia inicial");
        this.siguienteTipo = vacioANulo(siguiente);
        this.fechaResidenciaInicial = inicioResidencia;
        Optional<Residencia> actual = vigente();
        if (actual.isPresent()) {
            reemplazar(actual.get(), actual.get().conDatos(tipo, concesion, caducidad, ahora));
        } else if (hayTarjeta) {
            tarjetas.add(new Residencia(UUID.randomUUID(), tipo, concesion, caducidad, null, true, ahora, autor, ahora));
        }
    }

    /** La renovación se concedió: la tarjeta vigente pasa al histórico y la nueva queda como vigente. */
    public void registrarRenovacion(boolean residente, String tipo, LocalDate concesion, LocalDate caducidad,
                                    String siguiente, UsuarioId autor, Instant ahora, LocalDate hoy) {
        if (!residente) {
            throw noResidente();
        }
        tipo = vacioANulo(tipo);
        if (tipo == null || caducidad == null) {
            throw new ReglaNegocioException("TARJETA_INCOMPLETA",
                    "Indica el tipo de residencia y la fecha de caducidad de la nueva tarjeta");
        }
        comprobarFechas(concesion, caducidad, hoy);
        Optional<Residencia> actual = vigente();
        if (actual.isPresent()) {
            LocalDate anterior = actual.get().fechaCaducidad();
            if (anterior != null && !caducidad.isAfter(anterior)) {
                throw new ReglaNegocioException("CADUCIDAD_NO_POSTERIOR",
                        "La nueva tarjeta debe caducar después que la actual");
            }
            reemplazar(actual.get(), actual.get().archivada(ahora));
        }
        tarjetas.add(new Residencia(UUID.randomUUID(), tipo, concesion, caducidad, null, true, ahora, autor, ahora));
        this.siguienteTipo = vacioANulo(siguiente);
    }

    /** Se presentó la renovación de la tarjeta vigente (estado «Presentada» en Renovaciones). */
    public void marcarPresentada(LocalDate fecha, Instant ahora, LocalDate hoy) {
        Residencia actual = vigente().filter(r -> r.fechaCaducidad() != null)
                .orElseThrow(() -> new ReglaNegocioException("SIN_TARJETA_VIGENTE",
                        "Registra antes la tarjeta vigente con su fecha de caducidad"));
        Objects.requireNonNull(fecha);
        comprobarPasada(fecha, hoy, "La fecha de presentación");
        if (actual.fechaConcesion() != null && fecha.isBefore(actual.fechaConcesion())) {
            throw new ReglaNegocioException("FECHA_NO_VALIDA",
                    "La renovación no puede presentarse antes de la concesión de la tarjeta");
        }
        reemplazar(actual, actual.conPresentacion(fecha, ahora));
    }

    public void anularPresentacion(Instant ahora) {
        vigente().ifPresent(actual -> reemplazar(actual, actual.conPresentacion(null, ahora)));
    }

    public void guardarNacionalidad(String supuesto, String segundoApellido) {
        this.supuestoNacionalidad = vacioANulo(supuesto);
        String apellido = vacioANulo(segundoApellido);
        if (apellido != null && apellido.length() > 100) {
            throw new ReglaNegocioException("TEXTO_DEMASIADO_LARGO", "El segundo apellido es demasiado largo");
        }
        this.segundoApellidoNacionalidad = apellido;
    }

    public Optional<Residencia> vigente() {
        return tarjetas.stream().filter(Residencia::vigente).findFirst();
    }

    /** Las tarjetas anteriores, de la más reciente a la más antigua. */
    public List<Residencia> historico() {
        return tarjetas.stream().filter(r -> !r.vigente())
                .sorted(Comparator.comparing(Residencia::creadoEn).reversed()).toList();
    }

    private void reemplazar(Residencia antes, Residencia despues) {
        tarjetas.set(tarjetas.indexOf(antes), despues);
    }

    private static void comprobarFechas(LocalDate concesion, LocalDate caducidad, LocalDate hoy) {
        comprobarPasada(concesion, hoy, "La fecha de concesión");
        if (caducidad != null && (caducidad.isBefore(MINIMA) || caducidad.isAfter(hoy.plusYears(15)))) {
            throw new ReglaNegocioException("FECHA_NO_VALIDA", "La fecha de caducidad no es válida");
        }
        if (concesion != null && caducidad != null && !caducidad.isAfter(concesion)) {
            throw new ReglaNegocioException("FECHA_NO_VALIDA", "La tarjeta debe caducar después de su concesión");
        }
    }

    private static void comprobarPasada(LocalDate fecha, LocalDate hoy, String que) {
        if (fecha != null && (fecha.isBefore(MINIMA) || fecha.isAfter(hoy))) {
            throw new ReglaNegocioException("FECHA_NO_VALIDA", que + " no puede ser posterior a hoy");
        }
    }

    private static ReglaNegocioException noResidente() {
        return new ReglaNegocioException("CONTACTO_NO_RESIDENTE",
                "Marca el contacto como residente en España (Datos genéricos) para registrar su residencia");
    }

    private static String vacioANulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    public UUID contactoId() { return contactoId; }
    public LocalDate fechaResidenciaInicial() { return fechaResidenciaInicial; }
    public String siguienteTipo() { return siguienteTipo; }
    public String supuestoNacionalidad() { return supuestoNacionalidad; }
    public String segundoApellidoNacionalidad() { return segundoApellidoNacionalidad; }
    public List<Residencia> tarjetas() { return List.copyOf(tarjetas); }
}
