import { Component, computed, inject, OnInit, signal, TemplateRef, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ContactosService, FichaContactoService } from '../../../api/generated';
import { FilaContacto } from '../../../api/generated/model/filaContacto';
import { VinculoVista } from '../../../api/generated/model/vinculoVista';
import { ListaCargada, ListasDesplegables } from '../../../core/listas-desplegables.service';
import { SesionService } from '../../../core/sesion/sesion.service';
import { AvisosService } from '../../../core/ui/avisos.service';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { FichaActual } from './ficha-actual';

/**
 * Contactos vinculados: "muchos clientes obtienen la residencia a través de otro familiar residente legal
 * en España […] tenemos que relacionarlos entre sí" con el parentesco a efectos de extranjería (pág. 12).
 */
@Component({
  selector: 'geex-contacto-vinculados',
  imports: [FormsModule, RouterLink, MatButtonModule, MatDialogModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatProgressBarModule, MatSelectModule, MatTooltipModule],
  template: `
    <section class="geex-tarjeta">
      <div class="cabecera">
        <h2>Contactos vinculados</h2>
        @if (puedeEditar()) {
          <div class="geex-acciones">
            <button matButton="outlined" type="button" (click)="abrirVincular()">
              <mat-icon>link</mat-icon> Vincular un contacto existente
            </button>
            <a matButton="filled" [routerLink]="['/contactos/nuevo']" [queryParams]="{ vincularA: actual.ficha()?.id }">
              <mat-icon>person_add</mat-icon> Nuevo familiar
            </a>
          </div>
        }
      </div>
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <ul class="vinculos">
        @for (v of vinculos(); track v.id) {
          <li class="vinculo">
            <mat-icon class="vinculo__icono" aria-hidden="true">{{ v.esPrincipal ? 'subdirectory_arrow_right' : 'north_west' }}</mat-icon>
            <div class="vinculo__textos">
              <a class="vinculo__nombre" [routerLink]="['/contactos', v.contactoId, 'general']">{{ v.nombreCompleto }}</a>
              <span class="vinculo__detalle">
                {{ parentesco(v) }}
                @if (!v.esPrincipal) { · este contacto es su familiar vinculado }
                · {{ v.codigo }}
              </span>
            </div>
            @if (puedeEditar()) {
              <button matIconButton type="button" (click)="desvincular(v)" matTooltip="Desvincular"
                      [attr.aria-label]="'Desvincular a ' + v.nombreCompleto">
                <mat-icon>link_off</mat-icon>
              </button>
            }
          </li>
        } @empty {
          @if (!cargando()) {
            <li class="geex-vacio">Sin contactos vinculados. Vincula aquí al cónyuge, los hijos o los familiares que
              intervienen en sus trámites.</li>
          }
        }
      </ul>
    </section>

    <ng-template #dialogoVincular>
      <h2 mat-dialog-title>Vincular un contacto</h2>
      <mat-dialog-content>
        <div class="geex-formulario">
          <mat-form-field class="geex-buscador buscador">
            <mat-icon matPrefix aria-hidden="true">search</mat-icon>
            <input matInput type="search" placeholder="Nombre, documento o teléfono" aria-label="Buscar el contacto"
                   [ngModel]="busqueda()" (ngModelChange)="buscar($event)" cdkFocusInitial />
          </mat-form-field>
          <div class="resultados" role="listbox" aria-label="Contactos encontrados">
            @for (c of resultados(); track c.id) {
              <button type="button" role="option" class="resultado" [class.resultado--elegido]="elegido()?.id === c.id"
                      [attr.aria-selected]="elegido()?.id === c.id" (click)="elegido.set(c)">
                <span class="resultado__nombre">{{ c.nombreCompleto }}</span>
                <span class="resultado__detalle">{{ c.codigo }}{{ c.numeroDocumento ? ' · ' + c.numeroDocumento : '' }}</span>
              </button>
            } @empty {
              @if (busqueda().trim().length >= 2 && !buscando()) { <p class="geex-texto-suave">Ningún contacto coincide.</p> }
            }
          </div>
          <mat-form-field>
            <mat-label>Parentesco</mat-label>
            <mat-select [(ngModel)]="parentescoElegido">
              @for (o of parentescos()?.opciones() ?? []; track o.codigo) {
                <mat-option [value]="o.codigo">{{ o.etiqueta }}</mat-option>
              }
            </mat-select>
            <mat-hint>De {{ elegido()?.nombreCompleto ?? 'el familiar' }} respecto a {{ actual.ficha()?.nombreCompleto }}</mat-hint>
          </mat-form-field>
          @if (parentescoElegido === 'OTROS_FAMILIARES') {
            <mat-form-field>
              <mat-label>¿Qué familiar es?</mat-label>
              <input matInput [(ngModel)]="detalle" maxlength="150" placeholder="p. ej. hermano, sobrina" />
            </mat-form-field>
          }
        </div>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" mat-dialog-close>Cancelar</button>
        <button matButton="filled" type="button" (click)="vincular()"
                [disabled]="!elegido() || !parentescoElegido || (parentescoElegido === 'OTROS_FAMILIARES' && !detalle.trim())">
          <mat-icon>link</mat-icon> Vincular
        </button>
      </mat-dialog-actions>
    </ng-template>
  `,
  styles: `
    .cabecera { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 12px; }
    .vinculos { list-style: none; margin: 0; padding: 0; }
    .vinculo { display: flex; align-items: center; gap: 12px; padding: 10px 0; border-top: 1px solid var(--geex-borde); }
    .vinculo__icono { flex: none; color: var(--geex-turquesa); }
    .vinculo__textos { flex: 1; min-width: 0; display: flex; flex-direction: column; }
    .vinculo__nombre { font-weight: 650; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .vinculo__detalle { font-size: 0.85rem; color: var(--geex-texto-suave); }
    .buscador { margin-bottom: 0; }
    .resultados { display: flex; flex-direction: column; gap: 4px; max-height: 220px; overflow-y: auto; }
    .resultado { display: flex; flex-direction: column; align-items: flex-start; padding: 8px 12px; border: 1px solid var(--geex-borde);
      border-radius: 8px; background: #fff; font: inherit; text-align: left; cursor: pointer; min-width: 0; }
    .resultado:hover, .resultado:focus-visible { border-color: var(--geex-azul); outline: none; }
    .resultado--elegido { border-color: var(--geex-azul); background: #e8f0fb; }
    .resultado__nombre { font-weight: 600; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .resultado__detalle { font-size: 0.8rem; color: var(--geex-texto-suave); }
  `,
})
export class VinculadosContacto implements OnInit {
  private readonly api = inject(FichaContactoService);
  private readonly contactosApi = inject(ContactosService);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly dialogo = inject(MatDialog);
  private readonly sesion = inject(SesionService);
  private readonly listasApi = inject(ListasDesplegables);
  private readonly plantilla = viewChild.required<TemplateRef<unknown>>('dialogoVincular');
  private dialogoAbierto: MatDialogRef<unknown> | null = null;
  protected readonly actual = inject(FichaActual);

  protected readonly vinculos = signal<VinculoVista[]>([]);
  protected readonly cargando = signal(true);
  protected readonly parentescos = signal<ListaCargada | null>(null);
  protected readonly busqueda = signal('');
  protected readonly buscando = signal(false);
  protected readonly resultados = signal<FilaContacto[]>([]);
  protected readonly elegido = signal<FilaContacto | null>(null);
  protected parentescoElegido = '';
  protected detalle = '';
  private temporizador: ReturnType<typeof setTimeout> | undefined;

  protected readonly puedeEditar = computed(() =>
    this.sesion.tienePermiso('CONTACTOS_EDITAR') && !this.actual.ficha()?.enPapelera);

  async ngOnInit(): Promise<void> {
    void this.listasApi.cargar('PARENTESCO').then((l) => this.parentescos.set(l)).catch(() => undefined);
    await this.cargar();
  }

  protected parentesco(v: VinculoVista): string {
    const etiqueta = this.parentescos()?.etiqueta(v.parentesco) ?? v.parentesco;
    return v.detalle ? `${etiqueta} (${v.detalle})` : etiqueta;
  }

  protected abrirVincular(): void {
    this.busqueda.set('');
    this.resultados.set([]);
    this.elegido.set(null);
    this.parentescoElegido = '';
    this.detalle = '';
    this.dialogoAbierto = this.dialogo.open(this.plantilla(), { width: '520px' });
  }

  protected buscar(texto: string): void {
    this.busqueda.set(texto);
    clearTimeout(this.temporizador);
    if (texto.trim().length < 2) {
      this.resultados.set([]);
      return;
    }
    this.temporizador = setTimeout(async () => {
      this.buscando.set(true);
      try {
        const pagina = await firstValueFrom(this.contactosApi.listarContactos(texto, undefined, undefined, undefined,
          undefined, undefined, undefined, undefined, undefined, 'NOMBRE', false, 0, 10));
        const propio = this.actual.ficha()?.id;
        const yaVinculados = new Set(this.vinculos().map((v) => v.contactoId));
        this.resultados.set(pagina.filas.filter((f) => f.id !== propio && !yaVinculados.has(f.id)));
      } catch (e) {
        this.avisos.error('No se pudo buscar', e);
      } finally {
        this.buscando.set(false);
      }
    }, 250);
  }

  protected async vincular(): Promise<void> {
    const ficha = this.actual.ficha();
    const elegido = this.elegido();
    if (!ficha || !elegido) {
      return;
    }
    try {
      const vinculo = await firstValueFrom(this.api.vincularContacto(ficha.id, {
        vinculadoId: elegido.id, parentesco: this.parentescoElegido, detalle: this.detalle.trim() || undefined,
      }));
      this.vinculos.update((lista) => [...lista, vinculo]);
      this.dialogoAbierto?.close();
      this.avisos.exito(`${elegido.nombreCompleto} vinculado`);
    } catch (e) {
      this.avisos.error('No se pudo vincular', e);
    }
  }

  protected async desvincular(v: VinculoVista): Promise<void> {
    const ficha = this.actual.ficha();
    const confirmado = await this.confirmacion.confirmar({
      titulo: 'Desvincular',
      mensaje: `Se quitará el vínculo con ${v.nombreCompleto}. Las dos fichas se conservan.`,
      aceptar: 'Desvincular',
    });
    if (!ficha || !confirmado) {
      return;
    }
    try {
      await firstValueFrom(this.api.desvincularContacto(ficha.id, v.id));
      this.vinculos.update((lista) => lista.filter((x) => x.id !== v.id));
    } catch (e) {
      this.avisos.error('No se pudo desvincular', e);
    }
  }

  private async cargar(): Promise<void> {
    const ficha = this.actual.ficha();
    if (!ficha) {
      return;
    }
    try {
      this.vinculos.set(await firstValueFrom(this.api.listarVinculosContacto(ficha.id)));
    } catch (e) {
      this.avisos.error('No se pudieron cargar los vínculos', e);
    } finally {
      this.cargando.set(false);
    }
  }
}
