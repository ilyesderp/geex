import { Component, inject, OnInit, signal, TemplateRef, viewChild } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { PlazosService } from '../../../api/generated';
import { Duracion } from '../../../api/generated/model/duracion';
import { ReglaNacionalidadVista } from '../../../api/generated/model/reglaNacionalidadVista';
import { ReglaRenovacionVista } from '../../../api/generated/model/reglaRenovacionVista';
import { ReglasVista } from '../../../api/generated/model/reglasVista';
import { AvisosService } from '../../../core/ui/avisos.service';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';

type Unidad = Duracion['unidad'];

const UNIDADES: { valor: Unidad; singular: string; plural: string }[] = [
  { valor: 'DIAS_NATURALES', singular: 'día natural', plural: 'días naturales' },
  { valor: 'DIAS_HABILES', singular: 'día hábil', plural: 'días hábiles' },
  { valor: 'MESES', singular: 'mes', plural: 'meses' },
  { valor: 'ANIOS', singular: 'año', plural: 'años' },
];

function grupoDuracion(requerida: boolean) {
  return new FormGroup({
    cantidad: new FormControl<number | null>(null, requerida
      ? [Validators.required, Validators.min(0), Validators.max(3650)] : [Validators.min(0), Validators.max(3650)]),
    unidad: new FormControl<Unidad>('DIAS_NATURALES', { nonNullable: true }),
  });
}

/**
 * Configuración → Reglas de plazos: con cuánta antelación se avisa y cuándo se puede presentar cada renovación,
 * y los años de residencia de cada supuesto de nacionalidad. Vienen de la norma (con su artículo) y el despacho
 * puede ajustarlas; al guardar se recalculan todos sus plazos.
 */
@Component({
  selector: 'geex-reglas-plazos',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatCheckboxModule, MatDialogModule, MatFormFieldModule,
    MatIconModule, MatInputModule, MatProgressBarModule, MatSelectModule],
  templateUrl: './reglas-plazos.html',
  styleUrl: './reglas-plazos.scss',
})
export class ReglasPlazos implements OnInit {
  private readonly api = inject(PlazosService);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly dialogo = inject(MatDialog);
  private readonly plantillaRenovacion = viewChild.required<TemplateRef<unknown>>('dialogoRenovacion');
  private readonly plantillaNacionalidad = viewChild.required<TemplateRef<unknown>>('dialogoNacionalidad');
  private dialogoAbierto: MatDialogRef<unknown> | null = null;

  protected readonly reglas = signal<ReglasVista | null>(null);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected readonly editandoRenovacion = signal<ReglaRenovacionVista | null>(null);
  protected readonly editandoNacionalidad = signal<ReglaNacionalidadVista | null>(null);
  protected readonly unidadesDias = UNIDADES.filter((u) => u.valor !== 'ANIOS');
  protected readonly unidadesNacionalidad = UNIDADES;

  protected readonly formularioRenovacion = new FormGroup({
    aviso: grupoDuracion(true),
    conApertura: new FormControl(true, { nonNullable: true }),
    apertura: grupoDuracion(false),
    conPosterior: new FormControl(true, { nonNullable: true }),
    posterior: grupoDuracion(false),
    fundamento: new FormControl('', { nonNullable: true, validators: Validators.maxLength(500) }),
  });

  protected readonly formularioNacionalidad = new FormGroup({
    requisito: grupoDuracion(true),
    aviso: grupoDuracion(true),
    fundamento: new FormControl('', { nonNullable: true, validators: Validators.maxLength(500) }),
  });

  async ngOnInit(): Promise<void> {
    try {
      this.reglas.set(await firstValueFrom(this.api.obtenerReglasPlazos()));
    } catch (e) {
      this.avisos.error('No se pudieron cargar las reglas', e);
    } finally {
      this.cargando.set(false);
    }
  }

  /** «90 días naturales». */
  protected texto(d: Duracion | null | undefined): string {
    if (!d) {
      return '';
    }
    const u = UNIDADES.find((x) => x.valor === d.unidad);
    return `${d.cantidad} ${d.cantidad === 1 ? u?.singular : u?.plural}`;
  }

  protected etiquetaHeredada(codigo: string): string {
    const r = this.reglas();
    return r?.renovacion.find((x) => x.regimen === codigo)?.etiqueta
      ?? r?.nacionalidad.find((x) => x.supuesto === codigo)?.etiqueta ?? codigo;
  }

  // ── Renovación ────────────────────────────────────────────────────────────

  protected editarRenovacion(r: ReglaRenovacionVista): void {
    this.editandoRenovacion.set(r);
    this.formularioRenovacion.reset({
      aviso: { cantidad: r.aviso.cantidad, unidad: r.aviso.unidad },
      conApertura: !!r.apertura,
      apertura: { cantidad: r.apertura?.cantidad ?? 2, unidad: r.apertura?.unidad ?? 'MESES' },
      conPosterior: !!r.posterior,
      posterior: { cantidad: r.posterior?.cantidad ?? 3, unidad: r.posterior?.unidad ?? 'MESES' },
      fundamento: r.fundamento ?? '',
    });
    this.dialogoAbierto = this.dialogo.open(this.plantillaRenovacion(), { width: '600px', autoFocus: 'dialog' });
  }

  protected async guardarRenovacion(): Promise<void> {
    const r = this.editandoRenovacion();
    const f = this.formularioRenovacion.getRawValue();
    this.formularioRenovacion.markAllAsTouched();
    const incompleta = (con: boolean, d: { cantidad: number | null }) => con && d.cantidad === null;
    if (!r || this.formularioRenovacion.invalid || incompleta(f.conApertura, f.apertura)
      || incompleta(f.conPosterior, f.posterior)) {
      return;
    }
    await this.guardar(() => this.api.guardarReglaRenovacion(r.regimen, {
      aviso: { cantidad: f.aviso.cantidad ?? 0, unidad: f.aviso.unidad },
      apertura: f.conApertura ? { cantidad: f.apertura.cantidad ?? 0, unidad: f.apertura.unidad } : undefined,
      posterior: f.conPosterior ? { cantidad: f.posterior.cantidad ?? 0, unidad: f.posterior.unidad } : undefined,
      fundamento: f.fundamento.trim() || undefined,
    }), `Regla de «${r.etiqueta}» guardada; plazos recalculados`);
  }

  protected async restablecerRenovacion(r: ReglaRenovacionVista): Promise<void> {
    if (await this.confirmarRestablecer(r.etiqueta)) {
      await this.guardar(() => this.api.restablecerReglaRenovacion(r.regimen), `«${r.etiqueta}» vuelve a la norma`);
    }
  }

  // ── Nacionalidad ──────────────────────────────────────────────────────────

  protected editarNacionalidad(r: ReglaNacionalidadVista): void {
    this.editandoNacionalidad.set(r);
    this.formularioNacionalidad.reset({
      requisito: { cantidad: r.requisito.cantidad, unidad: r.requisito.unidad },
      aviso: { cantidad: r.aviso.cantidad, unidad: r.aviso.unidad },
      fundamento: r.fundamento ?? '',
    });
    this.dialogoAbierto = this.dialogo.open(this.plantillaNacionalidad(), { width: '600px', autoFocus: 'dialog' });
  }

  protected async guardarNacionalidad(): Promise<void> {
    const r = this.editandoNacionalidad();
    const f = this.formularioNacionalidad.getRawValue();
    this.formularioNacionalidad.markAllAsTouched();
    if (!r || this.formularioNacionalidad.invalid) {
      return;
    }
    await this.guardar(() => this.api.guardarReglaNacionalidad(r.supuesto, {
      requisito: { cantidad: f.requisito.cantidad ?? 0, unidad: f.requisito.unidad },
      aviso: { cantidad: f.aviso.cantidad ?? 0, unidad: f.aviso.unidad },
      fundamento: f.fundamento.trim() || undefined,
    }), `Regla de «${r.etiqueta}» guardada; plazos recalculados`);
  }

  protected async restablecerNacionalidad(r: ReglaNacionalidadVista): Promise<void> {
    if (await this.confirmarRestablecer(r.etiqueta)) {
      await this.guardar(() => this.api.restablecerReglaNacionalidad(r.supuesto), `«${r.etiqueta}» vuelve a la norma`);
    }
  }

  private confirmarRestablecer(etiqueta: string): Promise<boolean> {
    return this.confirmacion.confirmar({
      titulo: 'Volver a los valores de la norma',
      mensaje: `La regla de «${etiqueta}» recupera los valores de la norma y se recalculan los plazos del despacho.`,
      aceptar: 'Restablecer',
    });
  }

  private async guardar(llamada: () => Observable<ReglasVista>, mensaje: string): Promise<void> {
    this.guardando.set(true);
    try {
      this.reglas.set(await firstValueFrom(llamada()));
      this.dialogoAbierto?.close();
      this.avisos.exito(mensaje);
    } catch (e) {
      this.avisos.error('No se pudo guardar la regla', e);
    } finally {
      this.guardando.set(false);
    }
  }
}
