import { DatePipe } from '@angular/common';
import { Component, computed, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelect, MatSelectModule } from '@angular/material/select';
import { firstValueFrom } from 'rxjs';
import { FichaContactoService } from '../../../api/generated';
import { ConsentimientoVista } from '../../../api/generated/model/consentimientoVista';
import { fechaIso } from '../../../core/fechas';
import { SesionService } from '../../../core/sesion/sesion.service';
import { abrirArchivo, errorDeDescarga, tamanoLegible } from '../../../core/ui/archivos';
import { AvisosService } from '../../../core/ui/avisos.service';
import { FichaActual } from './ficha-actual';

type Tipo = ConsentimientoVista['tipo'];

/**
 * LOPD: "quiero que conste la firma del cliente de consentimiento de tratamiento de sus datos y del envío
 * de comunicaciones comerciales" (págs. 16 y 27). Cada cambio queda en el historial (RGPD art. 7.1:
 * el responsable debe poder demostrar el consentimiento).
 */
@Component({
  selector: 'geex-contacto-lopd',
  imports: [DatePipe, FormsModule, MatButtonModule, MatDatepickerModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatProgressBarModule, MatSelectModule],
  template: `
    <div class="estado">
      @for (t of tipos; track t.valor) {
        @let vigente = vigenteDe(t.valor);
        <section class="geex-tarjeta tarjeta" [class.tarjeta--ok]="vigente?.otorgado" [class.tarjeta--falta]="t.obligatorio && !vigente?.otorgado">
          <!-- Iconos de estado, no de selección: un círculo vacío parecía un botón de opción -->
          <mat-icon class="tarjeta__icono" aria-hidden="true">
            {{ vigente?.otorgado ? 'check_circle' : t.obligatorio ? 'warning' : vigente ? 'block' : 'pending' }}
          </mat-icon>
          <div class="tarjeta__textos">
            <h2>{{ t.nombre }}</h2>
            <p>
              @if (!vigente) {
                {{ t.obligatorio ? 'Pendiente: el cliente aún no lo ha firmado' : 'Sin registrar' }}
              } @else {
                {{ vigente.otorgado ? 'Otorgado' : 'Retirado' }} el {{ vigente.fecha | date: 'dd/MM/yyyy' }}
                @if (vigente.documento) { · con impreso firmado }
              }
            </p>
            <p class="tarjeta__ayuda">{{ t.ayuda }}</p>
            @if (puedeRegistrar()) {
              <button matButton type="button" class="tarjeta__accion" (click)="prepararRegistro(t.valor)"
                      [attr.aria-label]="'Registrar ' + t.nombre.toLowerCase()">
                <mat-icon>edit_note</mat-icon> {{ vigente ? 'Registrar un cambio' : 'Registrar' }}
              </button>
            }
          </div>
        </section>
      }
    </div>

    @if (puedeRegistrar()) {
      <section class="geex-tarjeta" #registro>
        <h2 class="titulo">Registrar un consentimiento</h2>
        <form class="geex-formulario geex-formulario--2col" (ngSubmit)="registrar()">
          <mat-form-field>
            <mat-label>Consentimiento</mat-label>
            <mat-select #selectorTipo name="tipo" [(ngModel)]="tipo" required>
              @for (t of tipos; track t.valor) { <mat-option [value]="t.valor">{{ t.nombre }}</mat-option> }
            </mat-select>
          </mat-form-field>
          <mat-form-field>
            <mat-label>El cliente…</mat-label>
            <mat-select name="otorgado" [(ngModel)]="otorgado" required>
              <mat-option [value]="true">Lo otorga</mat-option>
              <mat-option [value]="false">Lo retira</mat-option>
            </mat-select>
          </mat-form-field>
          <mat-form-field>
            <mat-label>Fecha</mat-label>
            <input matInput name="fecha" [matDatepicker]="selectorFecha" [(ngModel)]="fecha" [max]="hoy" required />
            <mat-datepicker-toggle matIconSuffix [for]="selectorFecha" />
            <mat-datepicker #selectorFecha />
            <mat-hint>Día en que lo firmó o lo comunicó</mat-hint>
          </mat-form-field>
          <div class="archivo">
            <label class="archivo__boton" tabindex="0" (keydown.enter)="selector.click()">
              <mat-icon aria-hidden="true">attach_file</mat-icon>
              {{ documento() ? 'Cambiar impreso' : 'Adjuntar impreso firmado (opcional)' }}
              <input #selector type="file" accept=".pdf,.jpg,.jpeg,.png,.webp,application/pdf,image/*" (change)="elegir($event)" />
            </label>
            @if (documento(); as d) {
              <span class="archivo__nombre">{{ d.name }} · {{ tamano(d.size) }}</span>
              <button matButton type="button" (click)="documento.set(null)">Quitar</button>
            }
          </div>
          <div class="geex-acciones geex-col-completa">
            <button matButton="filled" type="submit" [disabled]="!tipo || otorgado === null || !fecha || guardando()">
              <mat-icon>verified_user</mat-icon> Registrar
            </button>
          </div>
        </form>
      </section>
    }

    <section class="geex-tarjeta">
      <h2 class="titulo">Historial</h2>
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <ol class="historial">
        @for (c of historial(); track c.id) {
          <li class="registro">
            <mat-icon aria-hidden="true" [class.registro--ok]="c.otorgado">{{ c.otorgado ? 'check' : 'block' }}</mat-icon>
            <div class="registro__textos">
              <span class="registro__titulo">{{ c.tipoEtiqueta }}: {{ c.otorgado ? 'otorgado' : 'retirado' }}
                el {{ c.fecha | date: 'dd/MM/yyyy' }}</span>
              <span class="registro__detalle">Registrado por {{ c.registradoPor || 'usuario' }} el
                {{ c.registradoEn | date: 'dd/MM/yyyy HH:mm' }}</span>
            </div>
            @if (c.documento) {
              <button matButton type="button" (click)="abrir(c)"><mat-icon>description</mat-icon> Impreso</button>
            }
          </li>
        } @empty {
          @if (!cargando()) { <li class="geex-vacio">Sin registros.</li> }
        }
      </ol>
    </section>
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: 16px; }
    .estado { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
    .tarjeta { display: flex; gap: 12px; align-items: flex-start; border-left: 4px solid var(--geex-borde); }
    .tarjeta--ok { border-left-color: #1d7a6f; }
    .tarjeta--falta { border-left-color: #c77700; }
    .tarjeta__icono { flex: none; color: var(--geex-texto-suave); }
    .tarjeta--ok .tarjeta__icono { color: #1d7a6f; }
    .tarjeta--falta .tarjeta__icono { color: #c77700; }
    .tarjeta__textos { min-width: 0; }
    .tarjeta h2 { font-size: 1rem; }
    .tarjeta p { margin: 4px 0 0; }
    .tarjeta__ayuda { font-size: 0.82rem; color: var(--geex-texto-suave); }
    .tarjeta__accion { margin: 8px 0 0 -12px; }
    .titulo { font-size: 1.05rem; margin-bottom: 12px; }
    .archivo { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; min-width: 0; }
    .archivo__boton { position: relative; display: inline-flex; align-items: center; gap: 6px; padding: 8px 14px; border-radius: 999px;
      border: 1px solid var(--mat-sys-outline); color: var(--geex-azul); font-weight: 600; cursor: pointer; }
    .archivo__boton:focus-visible { outline: 2px solid var(--geex-azul); outline-offset: 2px; }
    .archivo__boton input { position: absolute; width: 1px; height: 1px; opacity: 0; pointer-events: none; }
    .archivo__nombre { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 0.85rem; }
    .historial { list-style: none; margin: 0; padding: 0; }
    .registro { display: flex; align-items: center; gap: 12px; padding: 10px 0; border-top: 1px solid var(--geex-borde); }
    .registro mat-icon { flex: none; color: #a12a1f; }
    .registro mat-icon.registro--ok { color: #1d7a6f; }
    .registro__textos { flex: 1; min-width: 0; display: flex; flex-direction: column; }
    .registro__titulo { font-weight: 600; }
    .registro__detalle { font-size: 0.82rem; color: var(--geex-texto-suave); }
    @media (max-width: 700px) { .estado { grid-template-columns: minmax(0, 1fr); } }
  `,
})
export class LopdContacto implements OnInit {
  private readonly api = inject(FichaContactoService);
  private readonly avisos = inject(AvisosService);
  private readonly actual = inject(FichaActual);
  private readonly sesion = inject(SesionService);

  protected readonly tipos: { valor: Tipo; nombre: string; obligatorio: boolean; ayuda: string }[] = [
    { valor: 'TRATAMIENTO_DATOS', nombre: 'Tratamiento de datos personales', obligatorio: true,
      ayuda: 'Necesario para tramitar sus expedientes.' },
    { valor: 'COMUNICACIONES_COMERCIALES', nombre: 'Comunicaciones comerciales y campañas', obligatorio: false,
      ayuda: 'Voluntario: permiso para enviarle boletines, novedades y campañas. Sin él no se le incluye en '
        + 'los envíos masivos.' },
  ];
  protected readonly historial = signal<ConsentimientoVista[]>([]);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected readonly documento = signal<File | null>(null);
  protected readonly hoy = new Date();
  protected tipo: Tipo = 'TRATAMIENTO_DATOS';
  private readonly registro = viewChild<ElementRef<HTMLElement>>('registro');
  private readonly selectorTipo = viewChild<MatSelect>('selectorTipo');

  /** Desde la tarjeta de un consentimiento: lo deja elegido en el formulario y lleva hasta él. */
  protected prepararRegistro(tipo: Tipo): void {
    this.tipo = tipo;
    this.registro()?.nativeElement.scrollIntoView({ behavior: 'smooth', block: 'center' });
    this.selectorTipo()?.focus();
  }
  protected otorgado: boolean | null = true;
  protected fecha: Date | null = new Date();

  protected readonly puedeRegistrar = computed(() =>
    this.sesion.tienePermiso('CONTACTOS_EDITAR') && !this.actual.ficha()?.enPapelera);

  async ngOnInit(): Promise<void> {
    await this.cargar();
  }

  /** El último registro de cada tipo es el vigente (el historial llega del más reciente al más antiguo). */
  protected vigenteDe(tipo: Tipo): ConsentimientoVista | undefined {
    return this.historial().find((c) => c.tipo === tipo);
  }

  protected tamano(bytes: number): string {
    return tamanoLegible(bytes);
  }

  protected elegir(evento: Event): void {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0] ?? null;
    entrada.value = '';
    if (archivo && archivo.size > 10 * 1024 * 1024) {
      this.avisos.error('El archivo supera los 10 MB');
      return;
    }
    this.documento.set(archivo);
  }

  protected async registrar(): Promise<void> {
    const ficha = this.actual.ficha();
    if (!ficha || !this.fecha || this.otorgado === null) {
      return;
    }
    this.guardando.set(true);
    try {
      await firstValueFrom(this.api.registrarConsentimientoContacto(ficha.id, this.tipo, this.otorgado,
        fechaIso(this.fecha), this.documento() ?? undefined));
      this.documento.set(null);
      await Promise.all([this.cargar(), this.actual.cargar(ficha.id)]);
      this.avisos.exito('Consentimiento registrado');
    } catch (e) {
      this.avisos.error('No se pudo registrar', e);
    } finally {
      this.guardando.set(false);
    }
  }

  protected async abrir(c: ConsentimientoVista): Promise<void> {
    const ficha = this.actual.ficha();
    if (!ficha) {
      return;
    }
    try {
      abrirArchivo(await firstValueFrom(this.api.descargarDocumentoConsentimiento(ficha.id, c.id)));
    } catch (e) {
      this.avisos.error('No se pudo abrir el impreso', await errorDeDescarga(e));
    }
  }

  private async cargar(): Promise<void> {
    const ficha = this.actual.ficha();
    if (!ficha) {
      return;
    }
    try {
      this.historial.set(await firstValueFrom(this.api.listarConsentimientosContacto(ficha.id)));
    } catch (e) {
      this.avisos.error('No se pudo cargar el historial', e);
    } finally {
      this.cargando.set(false);
    }
  }
}
