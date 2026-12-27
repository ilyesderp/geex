import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, FormRecord, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { CamposPersonalizadosService } from '../../../api/generated';
import { CampoVista } from '../../../api/generated/model/campoVista';
import { FichaContacto } from '../../../api/generated/model/fichaContacto';
import { desdeIso, fechaIso } from '../../../core/fechas';
import { SesionService } from '../../../core/sesion/sesion.service';
import { AvisosService } from '../../../core/ui/avisos.service';
import { avisarAlCerrarPestana, ConCambiosSinGuardar } from '../../../core/ui/cambios-sin-guardar';
import { BarraCambios } from '../../../shared/barra-cambios';
import { datosDeFicha, FichaActual } from './ficha-actual';

/**
 * «Otros datos»: "cualquier otro dato del cliente que pudiera ser relevante a modo de notas" (pág. 27) y
 * los campos propios del despacho (Configuración → Campos personalizados).
 */
@Component({
  selector: 'geex-contacto-otros-datos',
  imports: [ReactiveFormsModule, RouterLink, MatDatepickerModule, MatFormFieldModule, MatIconModule, MatInputModule,
    MatProgressBarModule, MatSelectModule, BarraCambios],
  host: { '(window:beforeunload)': 'alCerrarPestana($event)' },
  template: `
    @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
    <form [formGroup]="formulario" class="otros" (ngSubmit)="guardar()">
      <section class="geex-tarjeta">
        <h2 class="titulo">Campos del despacho</h2>
        @if (campos().length) {
          <div class="geex-formulario geex-formulario--2col" formGroupName="campos">
            @for (c of campos(); track c.id) {
              @switch (c.tipo) {
                @case ('LISTA') {
                  <mat-form-field>
                    <mat-label>{{ c.etiqueta }}</mat-label>
                    <mat-select [formControlName]="c.clave">
                      <mat-option [value]="''">Sin indicar</mat-option>
                      @for (o of opcionesDe(c); track o) { <mat-option [value]="o">{{ o }}</mat-option> }
                    </mat-select>
                  </mat-form-field>
                }
                @case ('SI_NO') {
                  <mat-form-field>
                    <mat-label>{{ c.etiqueta }}</mat-label>
                    <mat-select [formControlName]="c.clave">
                      <mat-option [value]="null">Sin indicar</mat-option>
                      <mat-option [value]="true">Sí</mat-option>
                      <mat-option [value]="false">No</mat-option>
                    </mat-select>
                  </mat-form-field>
                }
                @case ('FECHA') {
                  <mat-form-field>
                    <mat-label>{{ c.etiqueta }}</mat-label>
                    <input matInput [matDatepicker]="selector" [formControlName]="c.clave" placeholder="dd/mm/aaaa" />
                    <mat-datepicker-toggle matIconSuffix [for]="selector" />
                    <mat-datepicker #selector />
                  </mat-form-field>
                }
                @case ('NUMERO') {
                  <mat-form-field>
                    <mat-label>{{ c.etiqueta }}</mat-label>
                    <input matInput type="number" [formControlName]="c.clave" />
                  </mat-form-field>
                }
                @default {
                  <mat-form-field>
                    <mat-label>{{ c.etiqueta }}</mat-label>
                    <input matInput [formControlName]="c.clave" maxlength="500" />
                  </mat-form-field>
                }
              }
            }
          </div>
        } @else {
          <p class="geex-texto-suave">
            El despacho aún no ha creado campos propios.
            @if (puedeConfigurar) { Puedes crearlos en <a routerLink="/configuracion/campos">Configuración → Campos personalizados</a>. }
          </p>
        }
      </section>

      <section class="geex-tarjeta">
        <h2 class="titulo">Otros datos</h2>
        <mat-form-field class="texto">
          <mat-label>Otros datos relevantes</mat-label>
          <textarea matInput formControlName="otrosDatos" rows="6" maxlength="5000"></textarea>
          <mat-hint align="end">{{ formulario.controls.otrosDatos.value.length }} / 5000</mat-hint>
        </mat-form-field>
      </section>
    </form>

    @if (formulario.dirty && puedeEditar()) {
      <geex-barra-cambios [guardando]="guardando()" (guardar)="guardar()" (descartar)="cargar()" />
    }
  `,
  styles: `
    :host { display: block; padding-bottom: 88px; }
    .otros { display: flex; flex-direction: column; gap: 16px; }
    .titulo { font-size: 1.05rem; margin-bottom: 12px; }
    .texto { width: 100%; }
  `,
})
export class OtrosDatosContacto implements OnInit, ConCambiosSinGuardar {
  private readonly api = inject(CamposPersonalizadosService);
  private readonly avisos = inject(AvisosService);
  private readonly actual = inject(FichaActual);
  private readonly sesion = inject(SesionService);

  protected readonly campos = signal<CampoVista[]>([]);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected readonly puedeConfigurar = this.sesion.tienePermiso('CONFIGURACION_GESTIONAR');
  protected readonly puedeEditar = computed(() =>
    this.sesion.tienePermiso('CONTACTOS_EDITAR') && !this.actual.ficha()?.enPapelera);

  protected readonly formulario = new FormGroup({
    campos: new FormRecord<FormControl<unknown>>({}),
    otrosDatos: new FormControl('', { nonNullable: true, validators: Validators.maxLength(5000) }),
  });

  async ngOnInit(): Promise<void> {
    try {
      // Solo los campos activos se editan; los desactivados conservan su valor en el servidor
      this.campos.set(await firstValueFrom(this.api.listarCamposPersonalizados('CONTACTO', false)));
    } catch (e) {
      this.avisos.error('No se pudieron cargar los campos del despacho', e);
    } finally {
      this.cargando.set(false);
    }
    this.cargar();
  }

  /** Opciones de una lista y, si la ficha tiene un valor que ya no está entre ellas, también ese. */
  protected opcionesDe(campo: CampoVista): string[] {
    const actual = this.actual.ficha()?.campos[campo.clave];
    return typeof actual === 'string' && actual && !campo.opciones.includes(actual)
      ? [...campo.opciones, actual] : campo.opciones;
  }

  protected cargar(): void {
    const ficha = this.actual.ficha();
    if (!ficha) {
      return;
    }
    const grupo = this.formulario.controls.campos;
    Object.keys(grupo.controls).forEach((clave) => grupo.removeControl(clave));
    for (const campo of this.campos()) {
      grupo.addControl(campo.clave, new FormControl<unknown>(valorInicial(campo, ficha)));
    }
    this.formulario.controls.otrosDatos.setValue(ficha.otrosDatos ?? '');
    this.formulario.markAsPristine();
    if (!this.puedeEditar()) {
      this.formulario.disable();
    }
  }

  protected async guardar(): Promise<void> {
    const ficha = this.actual.ficha();
    if (!ficha || this.formulario.invalid) {
      return;
    }
    const valores: Record<string, unknown> = {};
    for (const campo of this.campos()) {
      const valor = this.formulario.controls.campos.controls[campo.clave]?.value;
      if (valor === null || valor === undefined || valor === '') {
        continue;
      }
      valores[campo.clave] = valor instanceof Date ? fechaIso(valor) : valor;
    }
    this.guardando.set(true);
    try {
      await this.actual.guardar({
        ...datosDeFicha(ficha),
        otrosDatos: this.formulario.controls.otrosDatos.value.trim() || undefined,
        campos: valores,
      });
      this.cargar();
      this.avisos.exito('Otros datos guardados');
    } catch (e) {
      this.avisos.error('No se pudo guardar', e);
    } finally {
      this.guardando.set(false);
    }
  }

  tieneCambiosSinGuardar(): boolean {
    return this.formulario.dirty && !this.guardando();
  }

  protected alCerrarPestana(evento: BeforeUnloadEvent): void {
    avisarAlCerrarPestana(evento, this.tieneCambiosSinGuardar());
  }
}

function valorInicial(campo: CampoVista, ficha: FichaContacto): unknown {
  const valor = ficha.campos[campo.clave];
  switch (campo.tipo) {
    case 'FECHA':
      return typeof valor === 'string' ? desdeIso(valor) : null;
    case 'SI_NO':
      return typeof valor === 'boolean' ? valor : null;
    case 'NUMERO':
      return typeof valor === 'number' ? valor : null;
    default:
      return typeof valor === 'string' ? valor : '';
  }
}
