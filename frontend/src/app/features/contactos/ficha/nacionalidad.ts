import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ResidenciaYNacionalidadService } from '../../../api/generated';
import { ResidenciaVista } from '../../../api/generated/model/residenciaVista';
import { ListaCargada, ListasDesplegables } from '../../../core/listas-desplegables.service';
import { AvisosService } from '../../../core/ui/avisos.service';
import { avisarAlCerrarPestana, ConCambiosSinGuardar } from '../../../core/ui/cambios-sin-guardar';
import { BarraCambios } from '../../../shared/barra-cambios';
import { claseEstado, fechaCorta, siguientePaso } from '../../plazos/plazos-ui';
import { FichaActual } from './ficha-actual';

/**
 * «Nacionalidad» (págs. 23-26): el supuesto (10, 5, 2 o 1 año) y la fecha desde la que puede pedir la
 * nacionalidad por residencia, calculada desde el inicio de la residencia legal, que se indica una sola vez
 * en «Residencia» ("debería de volcarse aquí automáticamente").
 */
@Component({
  selector: 'geex-contacto-nacionalidad',
  imports: [ReactiveFormsModule, RouterLink, MatFormFieldModule, MatIconModule, MatInputModule, MatProgressBarModule,
    MatSelectModule, BarraCambios],
  host: { '(window:beforeunload)': 'alCerrarPestana($event)' },
  template: `
    @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
    @if (vista(); as v) {
      @if (v.personaJuridica) {
        <section class="geex-tarjeta"><p class="geex-texto-suave">Una persona jurídica no solicita la nacionalidad.</p></section>
      } @else {
        <div class="nacionalidad">
          <form class="geex-tarjeta" [formGroup]="formulario" (ngSubmit)="guardar()" aria-labelledby="titulo-nacionalidad">
            <h2 id="titulo-nacionalidad" class="titulo">Nacionalidad por residencia</h2>
            <div class="inicio">
              <span class="inicio__etiqueta">Inicio de la residencia legal</span>
              @if (v.fechaResidenciaInicial) {
                <strong>{{ fecha(v.fechaResidenciaInicial) }}</strong>
              } @else {
                <span class="geex-texto-suave">Sin indicar</span>
              }
              <a routerLink="../residencia" class="inicio__enlace">
                {{ v.fechaResidenciaInicial ? 'Cambiar en Residencia' : 'Indicarla en Residencia' }}
              </a>
            </div>
            <div class="geex-formulario">
              <mat-form-field>
                <mat-label>Supuesto</mat-label>
                <mat-select formControlName="supuesto">
                  <mat-option value="">Sin indicar</mat-option>
                  @for (o of opciones(v.supuestoNacionalidad); track o.codigo) {
                    <mat-option [value]="o.codigo">{{ o.etiqueta }}</mat-option>
                  }
                </mat-select>
                <mat-hint>Determina los años de residencia exigidos (art. 22 del Código Civil)</mat-hint>
              </mat-form-field>
              <mat-form-field>
                <mat-label>Nuevo segundo apellido</mat-label>
                <input matInput formControlName="segundoApellido" maxlength="100" autocomplete="off" />
                <mat-hint>{{ v.apellido2 ? 'Al adquirir la nacionalidad. Ya tiene segundo apellido: ' + v.apellido2
                  : 'Al adquirir la nacionalidad, con un solo apellido deberá añadir otro: el primero repetido, el de su madre u otro' }}</mat-hint>
                <mat-error>Como máximo 100 caracteres</mat-error>
              </mat-form-field>
            </div>
          </form>

          @if (v.nacionalidad; as n) {
            <section class="geex-tarjeta" aria-labelledby="titulo-fecha">
              <div class="cabecera">
                <h2 id="titulo-fecha" class="titulo">Fecha de solicitud</h2>
                <span class="geex-etiqueta" [class]="claseEstado(n.estado)">{{ n.estadoEtiqueta }}</span>
              </div>
              <p class="paso">{{ paso(n) }}</p>
              <dl class="fechas">
                <div><dt>Avisar al cliente desde</dt><dd>{{ fecha(n.aviso) }}</dd></div>
                <div><dt>Puede solicitarla desde</dt><dd>{{ fecha(n.vencimiento) }}</dd></div>
              </dl>
              <p class="fundamento"><mat-icon aria-hidden="true">gavel</mat-icon> {{ n.fundamento }}</p>
            </section>
          } @else {
            <p class="geex-texto-suave sin-fecha">
              @if (!v.residente) {
                No consta como residente en España: no se calcula la fecha de la nacionalidad.
              } @else {
                Con el inicio de la residencia legal y el supuesto, el programa calcula desde cuándo puede pedir la
                nacionalidad y avisa con antelación.
              }
            </p>
          }
        </div>
      }
    }
    @if (formulario.dirty && puedeEditar()) {
      <geex-barra-cambios [guardando]="guardando()" (guardar)="guardar()" (descartar)="mostrar(vista()!)" />
    }
  `,
  styles: `
    :host { display: block; padding-bottom: 88px; }
    .nacionalidad { display: flex; flex-direction: column; gap: 16px; }
    .titulo { font-size: 1.05rem; margin: 0 0 12px; }
    .inicio { display: flex; flex-wrap: wrap; align-items: baseline; gap: 4px 12px; margin-bottom: 16px; }
    .inicio__etiqueta { flex-basis: 100%; font-size: 0.8rem; color: var(--geex-texto-suave); }
    .inicio__enlace { font-size: 0.9rem; }
    .cabecera { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 12px; margin-bottom: 4px; }
    .cabecera .titulo { margin: 0; }
    .paso { margin: 0 0 12px; font-weight: 500; }
    .fechas { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px 24px; margin: 0 0 12px; }
    .fechas div { min-width: 0; }
    .fechas dt { font-size: 0.8rem; color: var(--geex-texto-suave); }
    .fechas dd { margin: 2px 0 0; font-weight: 500; }
    .fundamento { display: flex; gap: 8px; margin: 0; font-size: 0.82rem; color: var(--geex-texto-suave); }
    .fundamento mat-icon { flex: none; font-size: 18px; width: 18px; height: 18px; }
    .sin-fecha { margin: 0 4px; }
    @media (max-width: 600px) { .fechas { grid-template-columns: minmax(0, 1fr); } }
  `,
})
export class NacionalidadContacto implements OnInit, ConCambiosSinGuardar {
  private readonly api = inject(ResidenciaYNacionalidadService);
  private readonly listas = inject(ListasDesplegables);
  private readonly avisos = inject(AvisosService);
  private readonly actual = inject(FichaActual);

  protected readonly vista = signal<ResidenciaVista | null>(null);
  private readonly supuestos = signal<ListaCargada | null>(null);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected readonly puedeEditar = computed(() => !!this.vista()?.puedeEditar);
  protected readonly claseEstado = claseEstado;
  protected readonly fecha = fechaCorta;

  protected readonly formulario = new FormGroup({
    supuesto: new FormControl<string>('', { nonNullable: true }),
    segundoApellido: new FormControl<string>('', { nonNullable: true, validators: Validators.maxLength(100) }),
  });

  async ngOnInit(): Promise<void> {
    const id = this.actual.ficha()?.id;
    try {
      this.supuestos.set(await this.listas.cargar('SUPUESTO_NACIONALIDAD'));
      if (id) {
        this.mostrar(await firstValueFrom(this.api.obtenerResidencia(id)));
      }
    } catch (e) {
      this.avisos.error('No se pudieron cargar los datos de nacionalidad', e);
    } finally {
      this.cargando.set(false);
    }
  }

  protected opciones(actual: string | null | undefined) {
    return this.supuestos()?.opciones(actual) ?? [];
  }

  protected paso(n: { estado: string; dias: number }): string {
    return siguientePaso(n, true);
  }

  protected mostrar(v: ResidenciaVista): void {
    this.vista.set(v);
    this.formulario.reset({ supuesto: v.supuestoNacionalidad ?? '', segundoApellido: v.segundoApellidoNacionalidad ?? '' });
    if (v.puedeEditar) {
      this.formulario.enable();
    } else {
      this.formulario.disable();
    }
  }

  protected async guardar(): Promise<void> {
    const v = this.vista();
    if (!v || this.formulario.invalid) {
      return;
    }
    const f = this.formulario.getRawValue();
    this.guardando.set(true);
    try {
      this.mostrar(await firstValueFrom(this.api.guardarNacionalidad(v.contactoId, {
        supuesto: f.supuesto || undefined,
        segundoApellido: f.segundoApellido.trim() || undefined,
      })));
      this.avisos.exito('Datos de nacionalidad guardados');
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
