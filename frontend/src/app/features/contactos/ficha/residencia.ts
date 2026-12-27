import { Component, computed, inject, OnInit, signal, TemplateRef, viewChild } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ResidenciaYNacionalidadService } from '../../../api/generated';
import { PlazoVista } from '../../../api/generated/model/plazoVista';
import { ResidenciaVista } from '../../../api/generated/model/residenciaVista';
import { TarjetaVista } from '../../../api/generated/model/tarjetaVista';
import { desdeIso, fechaIso } from '../../../core/fechas';
import { ListaCargada, ListasDesplegables } from '../../../core/listas-desplegables.service';
import { AvisosService } from '../../../core/ui/avisos.service';
import { avisarAlCerrarPestana, ConCambiosSinGuardar } from '../../../core/ui/cambios-sin-guardar';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { BarraCambios } from '../../../shared/barra-cambios';
import { claseEstado, fechaCorta, siguientePaso } from '../../plazos/plazos-ui';
import { FichaActual } from './ficha-actual';

/** La caducidad debe ser posterior a la concesión (el error aparece bajo la caducidad). */
function caducidadPosterior(grupo: AbstractControl): ValidationErrors | null {
  const concesion = grupo.get('fechaConcesion')?.value as Date | null;
  const caducidad = grupo.get('fechaCaducidad')?.value as Date | null;
  return concesion && caducidad && caducidad <= concesion ? { caducidadAnterior: true } : null;
}

/**
 * «Residencia» (págs. 19-23): la tarjeta vigente, cuándo renovarla y el histórico. Al guardar la caducidad,
 * el programa calcula el aviso al cliente y el plazo de presentación, que aparecen en Renovaciones y Plazos.
 */
@Component({
  selector: 'geex-contacto-residencia',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatDatepickerModule, MatDialogModule,
    MatFormFieldModule, MatIconModule, MatInputModule, MatProgressBarModule, MatSelectModule, BarraCambios],
  host: { '(window:beforeunload)': 'alCerrarPestana($event)' },
  templateUrl: './residencia.html',
  styleUrl: './residencia.scss',
})
export class ResidenciaContacto implements OnInit, ConCambiosSinGuardar {
  private readonly api = inject(ResidenciaYNacionalidadService);
  private readonly listas = inject(ListasDesplegables);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly dialogo = inject(MatDialog);
  private readonly actual = inject(FichaActual);
  private readonly plantillaPresentada = viewChild.required<TemplateRef<unknown>>('dialogoPresentada');
  private readonly plantillaRenovacion = viewChild.required<TemplateRef<unknown>>('dialogoRenovacion');
  private dialogoAbierto: MatDialogRef<unknown> | null = null;

  protected readonly vista = signal<ResidenciaVista | null>(null);
  protected readonly tipos = signal<ListaCargada | null>(null);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected readonly renovacion = computed<PlazoVista | null>(() => this.vista()?.renovacion ?? null);
  /** La tarjeta vigente (el servidor envía null si aún no hay ninguna). */
  protected readonly tarjeta = computed<TarjetaVista | null>(() => this.vista()?.actual ?? null);
  protected readonly puedeEditar = computed(() => !!this.vista()?.puedeEditar && !!this.vista()?.residente);
  protected readonly hoy = new Date();

  protected readonly formulario = new FormGroup({
    tipo: new FormControl<string>('', { nonNullable: true }),
    fechaConcesion: new FormControl<Date | null>(null),
    fechaCaducidad: new FormControl<Date | null>(null),
    siguienteTipo: new FormControl<string>('', { nonNullable: true }),
    fechaResidenciaInicial: new FormControl<Date | null>(null),
  }, { validators: caducidadPosterior });

  protected readonly formularioPresentada = new FormGroup({
    fecha: new FormControl<Date | null>(null, Validators.required),
  });

  protected readonly formularioRenovacion = new FormGroup({
    tipo: new FormControl<string>('', { nonNullable: true, validators: Validators.required }),
    fechaConcesion: new FormControl<Date | null>(null),
    fechaCaducidad: new FormControl<Date | null>(null, Validators.required),
    siguienteTipo: new FormControl<string>('', { nonNullable: true }),
  }, { validators: caducidadPosterior });

  protected readonly claseEstado = claseEstado;
  protected readonly fecha = fechaCorta;

  async ngOnInit(): Promise<void> {
    try {
      this.tipos.set(await this.listas.cargar('TIPO_RESIDENCIA'));
    } catch (e) {
      this.avisos.error('No se pudo cargar la lista de tipos de residencia', e);
    }
    await this.cargar();
  }

  protected etiqueta(codigo: string | null | undefined): string {
    return this.tipos()?.etiqueta(codigo) ?? codigo ?? '';
  }

  protected opciones(actual: string | null | undefined) {
    return this.tipos()?.opciones(actual) ?? [];
  }

  protected paso(p: PlazoVista): string {
    return siguientePaso(p);
  }

  protected async cargar(): Promise<void> {
    const id = this.actual.ficha()?.id;
    if (!id) {
      return;
    }
    this.cargando.set(true);
    try {
      this.mostrar(await firstValueFrom(this.api.obtenerResidencia(id)));
    } catch (e) {
      this.avisos.error('No se pudo cargar la residencia', e);
    } finally {
      this.cargando.set(false);
    }
  }

  protected async guardar(): Promise<void> {
    const v = this.vista();
    this.formulario.markAllAsTouched();
    if (!v || this.formulario.invalid) {
      return;
    }
    const f = this.formulario.getRawValue();
    this.guardando.set(true);
    try {
      this.mostrar(await firstValueFrom(this.api.guardarResidencia(v.contactoId, {
        tipo: f.tipo || undefined,
        fechaConcesion: f.fechaConcesion ? fechaIso(f.fechaConcesion) : undefined,
        fechaCaducidad: f.fechaCaducidad ? fechaIso(f.fechaCaducidad) : undefined,
        siguienteTipo: f.siguienteTipo || undefined,
        fechaResidenciaInicial: f.fechaResidenciaInicial ? fechaIso(f.fechaResidenciaInicial) : undefined,
      })));
      this.avisos.exito('Residencia guardada');
    } catch (e) {
      this.avisos.error('No se pudo guardar la residencia', e);
    } finally {
      this.guardando.set(false);
    }
  }

  // ── Renovación presentada ─────────────────────────────────────────────────

  protected abrirPresentada(): void {
    this.formularioPresentada.reset({ fecha: new Date() });
    this.dialogoAbierto = this.dialogo.open(this.plantillaPresentada(), { width: '440px', autoFocus: 'dialog' });
  }

  protected async confirmarPresentada(): Promise<void> {
    const v = this.vista();
    const fecha = this.formularioPresentada.controls.fecha.value;
    this.formularioPresentada.markAllAsTouched();
    if (!v || !fecha || this.formularioPresentada.invalid) {
      return;
    }
    try {
      this.mostrar(await firstValueFrom(this.api.marcarRenovacionPresentada(v.contactoId, { fecha: fechaIso(fecha) })));
      this.dialogoAbierto?.close();
      this.avisos.exito('Renovación marcada como presentada');
    } catch (e) {
      this.avisos.error('No se pudo marcar la renovación', e);
    }
  }

  protected async anularPresentada(): Promise<void> {
    const v = this.vista();
    if (!v) {
      return;
    }
    const confirmado = await this.confirmacion.confirmar({
      titulo: 'Anular la presentación',
      mensaje: 'La renovación volverá a contar como pendiente de presentar y a mostrar sus avisos.',
      aceptar: 'Anular',
    });
    if (!confirmado) {
      return;
    }
    try {
      this.mostrar(await firstValueFrom(this.api.anularRenovacionPresentada(v.contactoId)));
    } catch (e) {
      this.avisos.error('No se pudo anular la presentación', e);
    }
  }

  // ── Renovación concedida ──────────────────────────────────────────────────

  protected abrirRenovacion(): void {
    const v = this.vista();
    this.formularioRenovacion.reset({
      tipo: v?.siguienteTipo || v?.actual?.tipo || '',
      fechaConcesion: null,
      fechaCaducidad: null,
      siguienteTipo: '',
    });
    this.dialogoAbierto = this.dialogo.open(this.plantillaRenovacion(), { width: '560px', autoFocus: 'dialog' });
  }

  protected async confirmarRenovacion(): Promise<void> {
    const v = this.vista();
    this.formularioRenovacion.markAllAsTouched();
    if (!v || this.formularioRenovacion.invalid) {
      return;
    }
    const f = this.formularioRenovacion.getRawValue();
    try {
      this.mostrar(await firstValueFrom(this.api.registrarRenovacionConcedida(v.contactoId, {
        tipo: f.tipo,
        fechaConcesion: f.fechaConcesion ? fechaIso(f.fechaConcesion) : undefined,
        fechaCaducidad: fechaIso(f.fechaCaducidad as Date),
        siguienteTipo: f.siguienteTipo || undefined,
      })));
      this.dialogoAbierto?.close();
      this.avisos.exito('Nueva tarjeta registrada; la anterior queda en el histórico');
    } catch (e) {
      this.avisos.error('No se pudo registrar la renovación', e);
    }
  }

  private mostrar(v: ResidenciaVista): void {
    this.vista.set(v);
    this.formulario.reset({
      tipo: v.actual?.tipo ?? '',
      fechaConcesion: desdeIso(v.actual?.fechaConcesion),
      fechaCaducidad: desdeIso(v.actual?.fechaCaducidad),
      siguienteTipo: v.siguienteTipo ?? '',
      fechaResidenciaInicial: desdeIso(v.fechaResidenciaInicial),
    });
    if (this.puedeEditar()) {
      this.formulario.enable();
    } else {
      this.formulario.disable();
    }
  }

  tieneCambiosSinGuardar(): boolean {
    return this.formulario.dirty && !this.guardando();
  }

  protected alCerrarPestana(evento: BeforeUnloadEvent): void {
    avisarAlCerrarPestana(evento, this.tieneCambiosSinGuardar());
  }
}
