import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormArray, FormGroup, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ContactosService, FichaContactoService } from '../../../api/generated';
import { Colaborador } from '../../../api/generated/model/colaborador';
import { DatosFicha } from '../../../api/generated/model/datosFicha';
import { FichaContacto } from '../../../api/generated/model/fichaContacto';
import { ListaCargada, ListasDesplegables, TipoLista } from '../../../core/listas-desplegables.service';
import { fechaIso } from '../../../core/fechas';
import { SesionService } from '../../../core/sesion/sesion.service';
import { problemaDe } from '../../../core/errores';
import { AvisosService } from '../../../core/ui/avisos.service';
import { avisarAlCerrarPestana, ConCambiosSinGuardar } from '../../../core/ui/cambios-sin-guardar';
import { BarraCambios } from '../../../shared/barra-cambios';
import { documentoValido, mediosObligatorios, normalizarDocumento, PATRON_TELEFONO } from '../validadores-contacto';
import { DocumentoIdentidad } from './documento-identidad';
import { FichaActual } from './ficha-actual';

const LISTAS = ['TIPO_PERSONA', 'TIPO_CLIENTE', 'GENERO', 'TIPO_DOCUMENTO_IDENTIDAD', 'REGIMEN', 'NACIONALIDAD',
  'ESTADO_CIVIL', 'TIPO_DIRECCION', 'PARENTESCO'] as const satisfies readonly TipoLista[];
type Listas = Record<(typeof LISTAS)[number], ListaCargada>;

/**
 * Apartado «General» de la ficha: datos genéricos, medios de contacto y procedencia (págs. 7-11). Sirve
 * también para dar de alta un contacto nuevo (sin ficha cargada), incluido un contacto vinculado
 * (?vincularA=…): "se debe abrir la misma ficha cliente […] y poner obligatoriamente el parentesco".
 */
@Component({
  selector: 'geex-contacto-general',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatDatepickerModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatProgressBarModule, MatSelectModule, MatTooltipModule, BarraCambios, DocumentoIdentidad],
  templateUrl: './general.html',
  styleUrl: './general.scss',
  host: { '(window:beforeunload)': 'alCerrarPestana($event)' },
})
export class GeneralContacto implements OnInit, ConCambiosSinGuardar {
  private readonly api = inject(ContactosService);
  private readonly fichaApi = inject(FichaContactoService);
  private readonly listasApi = inject(ListasDesplegables);
  private readonly avisos = inject(AvisosService);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);
  private readonly sesion = inject(SesionService);
  private readonly fb = inject(NonNullableFormBuilder);
  /** Ficha abierta; ausente al crear un contacto nuevo. */
  protected readonly fichaActual = inject(FichaActual, { optional: true });

  protected readonly listas = signal<Listas | null>(null);
  protected readonly colaboradores = signal<Colaborador[]>([]);
  protected readonly guardando = signal(false);
  protected readonly esNuevo = !this.fichaActual;
  protected readonly hoy = new Date();
  protected readonly fechaMinima = new Date(1900, 0, 1);
  /** Al crear un contacto vinculado: la ficha del cliente principal. */
  protected readonly principal = signal<FichaContacto | null>(null);

  protected readonly ficha = computed(() => this.fichaActual?.ficha() ?? null);
  protected readonly puedeEditar = computed(() =>
    this.sesion.tienePermiso('CONTACTOS_EDITAR') && !this.ficha()?.enPapelera);
  protected readonly esColaborador = this.sesion.perfil()?.despachoActual.rol === 'COLABORADOR';

  protected readonly formulario = this.fb.group({
    tipoPersona: ['FISICA', Validators.required],
    tipoCliente: ['PRINCIPAL', Validators.required],
    residente: [false],
    genero: [''],
    nombre: ['', [Validators.required, Validators.maxLength(150)]],
    apellido1: ['', Validators.maxLength(100)],
    apellido2: ['', Validators.maxLength(100)],
    tipoDocumento: [''],
    numeroDocumento: ['', Validators.maxLength(30)],
    regimen: [''],
    nacionalidad: [''],
    fechaNacimiento: this.fb.control<Date | null>(null),
    lugarNacimiento: ['', Validators.maxLength(150)],
    nombrePadre: ['', Validators.maxLength(150)],
    nombreMadre: ['', Validators.maxLength(150)],
    estadoCivil: [''],
    colaboradorId: [''],
    numeroHijos: this.fb.control<number | null>(null, [Validators.min(0), Validators.max(30)]),
    hijosMenoresNacidosEspana: this.fb.control<boolean | null>(null),
    telefonos: this.fb.array<FormGroup>([]),
    emails: this.fb.array<FormGroup>([]),
    direcciones: this.fb.array<FormGroup>([]),
    parentesco: [''],
    detalleParentesco: ['', Validators.maxLength(150)],
  }, { validators: [documentoValido, mediosObligatorios((g) => g.get('tipoCliente')?.value === 'VINCULADO')] });

  private readonly valores = toSignal(this.formulario.valueChanges, { initialValue: this.formulario.getRawValue() });
  protected readonly esJuridica = computed(() => this.valores().tipoPersona === 'JURIDICA');

  get telefonos(): FormArray<FormGroup> {
    return this.formulario.controls.telefonos;
  }

  get emails(): FormArray<FormGroup> {
    return this.formulario.controls.emails;
  }

  get direcciones(): FormArray<FormGroup> {
    return this.formulario.controls.direcciones;
  }

  async ngOnInit(): Promise<void> {
    try {
      const [listas, colaboradores] = await Promise.all([
        this.listasApi.cargarVarias(LISTAS),
        firstValueFrom(this.api.listarColaboradoresContactos()),
      ]);
      this.listas.set(listas);
      this.colaboradores.set(colaboradores);
    } catch (e) {
      this.avisos.error('No se pudieron cargar las listas desplegables', e);
    }
    const ficha = this.ficha();
    if (ficha) {
      this.cargar(ficha);
    } else {
      await this.prepararNuevo();
    }
    if (!this.puedeEditar()) {
      this.formulario.disable();
    } else if (this.esColaborador) {
      // Un colaborador externo siempre figura como procedencia de lo que crea (el servidor lo impone)
      this.formulario.controls.colaboradorId.disable();
    }
  }

  // ── Medios de contacto ───────────────────────────────────────────────────

  protected anadirTelefono(numero = '', observaciones = ''): void {
    this.telefonos.push(this.fb.group({
      numero: [numero, [Validators.required, Validators.pattern(PATRON_TELEFONO)]],
      observaciones: [observaciones, Validators.maxLength(200)],
    }));
    this.formulario.markAsDirty();
  }

  protected anadirEmail(direccion = '', observaciones = ''): void {
    this.emails.push(this.fb.group({
      direccion: [direccion, [Validators.required, Validators.email, Validators.maxLength(254)]],
      observaciones: [observaciones, Validators.maxLength(200)],
    }));
    this.formulario.markAsDirty();
  }

  protected anadirDireccion(d?: Partial<Record<string, string | null>>): void {
    // La primera, de empadronamiento ("la dirección que por defecto siempre debe de cargarse")
    const tipo = d?.['tipo'] ?? (this.direcciones.length ? 'NOTIFICACION' : 'EMPADRONAMIENTO');
    this.direcciones.push(this.fb.group({
      tipo: [tipo, Validators.required],
      via: [d?.['via'] ?? '', [Validators.required, Validators.maxLength(200)]],
      codigoPostal: [d?.['codigoPostal'] ?? '', Validators.maxLength(10)],
      municipio: [d?.['municipio'] ?? '', Validators.maxLength(100)],
      provincia: [d?.['provincia'] ?? '', Validators.maxLength(100)],
      pais: [d?.['pais'] ?? '', Validators.maxLength(60)],
      observaciones: [d?.['observaciones'] ?? '', Validators.maxLength(200)],
    }));
    this.formulario.markAsDirty();
  }

  protected quitar(lista: FormArray, indice: number): void {
    lista.removeAt(indice);
    this.formulario.markAsDirty();
  }

  // ── Guardar ──────────────────────────────────────────────────────────────

  protected async guardar(): Promise<void> {
    this.quitarFilasVacias();
    const vinculando = this.esNuevo && !!this.principal();
    const parentesco = this.formulario.controls.parentesco;
    parentesco.setValidators(vinculando ? Validators.required : null);
    parentesco.updateValueAndValidity({ emitEvent: false });
    const detalle = this.formulario.controls.detalleParentesco;
    detalle.setValidators(vinculando && parentesco.value === 'OTROS_FAMILIARES'
      ? [Validators.required, Validators.maxLength(150)] : Validators.maxLength(150));
    detalle.updateValueAndValidity({ emitEvent: false });
    if (!this.formulario.controls.apellido1.value.trim() && !this.esJuridica()) {
      this.formulario.controls.apellido1.setErrors({ required: true });
    }
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      this.avisos.error('Revisa los campos marcados en rojo');
      return;
    }
    this.guardando.set(true);
    try {
      const datos = this.datos();
      if (this.esNuevo) {
        const creada = await firstValueFrom(this.api.crearContacto(datos));
        this.formulario.markAsPristine();
        const principal = this.principal();
        if (principal) {
          await firstValueFrom(this.fichaApi.vincularContacto(principal.id, {
            vinculadoId: creada.id,
            parentesco: parentesco.value,
            detalle: detalle.value.trim() || undefined,
          }));
          this.avisos.exito(`${creada.nombreCompleto} creado y vinculado a ${principal.nombreCompleto}`);
          await this.router.navigate(['/contactos', principal.id, 'vinculados']);
        } else {
          this.avisos.exito(`Contacto ${creada.codigo} creado`);
          await this.router.navigate(['/contactos', creada.id, 'general']);
        }
      } else {
        const guardada = await this.fichaActual!.guardar({ ...datos, otrosDatos: this.ficha()?.otrosDatos ?? undefined,
          campos: { ...(this.ficha()?.campos ?? {}) } });
        this.cargar(guardada);
        this.avisos.exito('Ficha guardada');
      }
    } catch (e) {
      this.marcarErrorDelServidor(e);
      this.avisos.error('No se pudo guardar', e);
    } finally {
      this.guardando.set(false);
    }
  }

  /** Los errores del servidor que corresponden a un campo se muestran también debajo de él. */
  private marcarErrorDelServidor(e: unknown): void {
    const problema = problemaDe(e);
    const campo = problema.codigo === 'DOCUMENTO_DUPLICADO' || problema.codigo === 'DOCUMENTO_NO_VALIDO'
      ? this.formulario.controls.numeroDocumento
      : problema.codigo === 'FECHA_NACIMIENTO_NO_VALIDA' ? this.formulario.controls.fechaNacimiento : null;
    if (campo && problema.detail) {
      campo.setErrors({ ...(campo.errors ?? {}), servidor: problema.detail });
      campo.markAsTouched();
    }
  }

  protected errorFechaNacimiento(): string {
    const errores = this.formulario.controls.fechaNacimiento.errors ?? {};
    if (errores['matDatepickerParse']) {
      return 'Fecha no válida: escríbela como dd/mm/aaaa';
    }
    if (errores['matDatepickerMax']) {
      return 'La fecha de nacimiento no puede ser posterior a hoy';
    }
    if (errores['matDatepickerMin']) {
      return 'La fecha de nacimiento no puede ser anterior a 1900';
    }
    return errores['servidor'] ?? 'Fecha no válida';
  }

  protected descartar(): void {
    const ficha = this.ficha();
    if (ficha) {
      this.cargar(ficha);
    }
  }

  tieneCambiosSinGuardar(): boolean {
    return this.formulario.dirty && !this.guardando();
  }

  protected alCerrarPestana(evento: BeforeUnloadEvent): void {
    avisarAlCerrarPestana(evento, this.tieneCambiosSinGuardar());
  }

  /** Opciones de una lista: las activas y el valor actual aunque esté desactivado. */
  protected opciones(lista: (typeof LISTAS)[number], actual: string | null | undefined) {
    return this.listas()?.[lista].opciones(actual) ?? [];
  }

  protected errorMedios(): string | null {
    return this.formulario.errors?.['medios'] ?? null;
  }

  protected errorDocumento(): string | null {
    const errores = this.formulario.controls.numeroDocumento.errors;
    return errores?.['documento'] ?? errores?.['servidor'] ?? null;
  }

  // ── Mapeo ────────────────────────────────────────────────────────────────

  private cargar(f: FichaContacto): void {
    this.telefonos.clear();
    this.emails.clear();
    this.direcciones.clear();
    f.telefonos.forEach((t) => this.anadirTelefono(t.numero, t.observaciones ?? ''));
    f.emails.forEach((e) => this.anadirEmail(e.direccion, e.observaciones ?? ''));
    f.direcciones.forEach((d) => this.anadirDireccion({ ...d }));
    this.formulario.patchValue({
      tipoPersona: f.tipoPersona,
      tipoCliente: f.tipoCliente,
      residente: f.residente,
      genero: f.genero ?? '',
      nombre: f.nombre,
      apellido1: f.apellido1 ?? '',
      apellido2: f.apellido2 ?? '',
      tipoDocumento: f.tipoDocumento ?? '',
      numeroDocumento: f.numeroDocumento ?? '',
      regimen: f.regimen ?? '',
      nacionalidad: f.nacionalidad ?? '',
      fechaNacimiento: f.fechaNacimiento ? new Date(f.fechaNacimiento + 'T00:00:00') : null,
      lugarNacimiento: f.lugarNacimiento ?? '',
      nombrePadre: f.nombrePadre ?? '',
      nombreMadre: f.nombreMadre ?? '',
      estadoCivil: f.estadoCivil ?? '',
      colaboradorId: f.colaborador?.id ?? '',
      numeroHijos: f.numeroHijos ?? null,
      hijosMenoresNacidosEspana: f.hijosMenoresNacidosEspana ?? null,
    });
    this.formulario.markAsPristine();
    this.formulario.markAsUntouched();
  }

  private async prepararNuevo(): Promise<void> {
    const vincularA = this.ruta.snapshot.queryParamMap.get('vincularA');
    if (vincularA) {
      try {
        this.principal.set(await firstValueFrom(this.api.obtenerContacto(vincularA)));
        this.formulario.controls.tipoCliente.setValue('VINCULADO');
      } catch (e) {
        this.avisos.error('No se encontró el contacto al que vincular', e);
      }
    }
    this.anadirTelefono();
    this.anadirEmail();
    this.formulario.markAsPristine();
  }

  /**
   * Filas de teléfono o correo sin rellenar: se quitan antes de comprobar el formulario, salvo la que es
   * obligatoria (un cliente necesita teléfono y correo): esa se queda y muestra su error debajo.
   */
  private quitarFilasVacias(): void {
    for (const [lista, campo] of [[this.telefonos, 'numero'], [this.emails, 'direccion']] as const) {
      for (let i = lista.length - 1; i >= 0; i--) {
        const fila = lista.at(i);
        if (!String(fila.value[campo] ?? '').trim() && !String(fila.value['observaciones'] ?? '').trim()) {
          lista.removeAt(i);
        }
      }
    }
    if (this.formulario.controls.tipoCliente.value !== 'VINCULADO') {
      if (!this.telefonos.length) {
        this.anadirTelefono();
      }
      if (!this.emails.length) {
        this.anadirEmail();
      }
    }
    this.formulario.updateValueAndValidity();
  }

  private datos(): DatosFicha {
    const v = this.formulario.getRawValue();
    const texto = (valor: string) => valor.trim() || undefined;
    const juridica = v.tipoPersona === 'JURIDICA';
    return {
      tipoPersona: v.tipoPersona,
      tipoCliente: v.tipoCliente,
      residente: v.residente,
      genero: juridica ? undefined : texto(v.genero),
      nombre: v.nombre.trim(),
      apellido1: juridica ? undefined : texto(v.apellido1),
      apellido2: juridica ? undefined : texto(v.apellido2),
      tipoDocumento: normalizarDocumento(v.numeroDocumento) ? texto(v.tipoDocumento) : undefined,
      numeroDocumento: normalizarDocumento(v.numeroDocumento) || undefined,
      regimen: texto(v.regimen),
      nacionalidad: texto(v.nacionalidad),
      fechaNacimiento: !juridica && v.fechaNacimiento ? fechaIso(v.fechaNacimiento) : undefined,
      lugarNacimiento: texto(v.lugarNacimiento),
      nombrePadre: juridica ? undefined : texto(v.nombrePadre),
      nombreMadre: juridica ? undefined : texto(v.nombreMadre),
      estadoCivil: juridica ? undefined : texto(v.estadoCivil),
      colaboradorId: texto(v.colaboradorId),
      numeroHijos: juridica || v.numeroHijos === null ? undefined : v.numeroHijos,
      hijosMenoresNacidosEspana: juridica || v.hijosMenoresNacidosEspana === null ? undefined : v.hijosMenoresNacidosEspana,
      telefonos: v.telefonos.map((t) => ({ numero: t['numero'].trim(), observaciones: texto(t['observaciones']) })),
      emails: v.emails.map((e) => ({ direccion: e['direccion'].trim(), observaciones: texto(e['observaciones']) })),
      direcciones: v.direcciones.map((d) => ({
        tipo: d['tipo'], via: d['via'].trim(), codigoPostal: texto(d['codigoPostal']), municipio: texto(d['municipio']),
        provincia: texto(d['provincia']), pais: texto(d['pais']), observaciones: texto(d['observaciones']),
      })),
      campos: {},
    };
  }
}
