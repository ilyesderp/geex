import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { firstValueFrom } from 'rxjs';
import { FichaContactoService } from '../../../api/generated';
import { NotaVista } from '../../../api/generated/model/notaVista';
import { SesionService } from '../../../core/sesion/sesion.service';
import { AvisosService } from '../../../core/ui/avisos.service';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { FichaActual } from './ficha-actual';

/** "Al apuntar cada nota se grabe automáticamente la fecha […] y el usuario que lo ha registrado" (pág. 13). */
@Component({
  selector: 'geex-contacto-notas',
  imports: [DatePipe, FormsModule, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule,
    MatProgressBarModule, MatTooltipModule],
  template: `
    <section class="geex-tarjeta">
      <h2 class="titulo">Notas</h2>
      @if (puedeEscribir()) {
        <form class="nueva" (ngSubmit)="anadir()">
          <mat-form-field>
            <mat-label>Nueva nota</mat-label>
            <textarea matInput name="texto" [(ngModel)]="texto" rows="3" maxlength="4000"
                      placeholder="Se guardará con la fecha y tu nombre"></textarea>
            <mat-hint align="end">{{ texto.length }} / 4000</mat-hint>
          </mat-form-field>
          <div class="geex-acciones">
            <button matButton="filled" type="submit" [disabled]="!texto.trim() || guardando()">
              <mat-icon>note_add</mat-icon> Añadir nota
            </button>
          </div>
        </form>
      }
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <ol class="notas" aria-label="Notas del contacto, de la más reciente a la más antigua">
        @for (n of notas(); track n.id) {
          <li class="nota">
            <div class="nota__cabecera">
              <span class="nota__autor"><mat-icon aria-hidden="true">person</mat-icon> {{ n.autor || 'Usuario' }}</span>
              <time class="nota__fecha" [attr.datetime]="n.creadaEn">{{ n.creadaEn | date: 'dd/MM/yyyy HH:mm' }}</time>
              @if (n.puedeBorrar && puedeEscribir()) {
                <button matIconButton type="button" (click)="borrar(n)" matTooltip="Borrar nota" aria-label="Borrar nota">
                  <mat-icon>delete</mat-icon>
                </button>
              }
            </div>
            <p class="nota__texto">{{ n.texto }}</p>
          </li>
        } @empty {
          @if (!cargando()) { <li class="geex-vacio">Aún no hay notas.</li> }
        }
      </ol>
    </section>
  `,
  styles: `
    .titulo { margin-bottom: 12px; }
    .nueva mat-form-field { width: 100%; }
    .nueva { margin-bottom: 16px; }
    .notas { list-style: none; margin: 0; padding: 0; }
    .nota { border-top: 1px solid var(--geex-borde); padding: 10px 0; }
    .nota__cabecera { display: flex; align-items: center; gap: 12px; min-height: 40px; }
    .nota__autor { display: flex; align-items: center; gap: 6px; font-weight: 600; min-width: 0; overflow: hidden;
      text-overflow: ellipsis; white-space: nowrap; }
    .nota__autor mat-icon { flex: none; font-size: 18px; width: 18px; height: 18px; color: var(--geex-texto-suave); }
    .nota__fecha { flex: none; margin-left: auto; font-size: 0.85rem; color: var(--geex-texto-suave); }
    .nota__texto { margin: 2px 0 0; white-space: pre-wrap; overflow-wrap: anywhere; line-height: 1.5; }
  `,
})
export class NotasContacto implements OnInit {
  private readonly api = inject(FichaContactoService);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly actual = inject(FichaActual);
  private readonly sesion = inject(SesionService);

  protected readonly notas = signal<NotaVista[]>([]);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected texto = '';
  protected readonly puedeEscribir = computed(() =>
    this.sesion.tienePermiso('CONTACTOS_EDITAR') && !this.actual.ficha()?.enPapelera);

  async ngOnInit(): Promise<void> {
    await this.cargar();
  }

  protected async anadir(): Promise<void> {
    const ficha = this.actual.ficha();
    if (!ficha || !this.texto.trim()) {
      return;
    }
    this.guardando.set(true);
    try {
      const nota = await firstValueFrom(this.api.anadirNotaContacto(ficha.id, { texto: this.texto.trim() }));
      this.notas.update((lista) => [nota, ...lista]);
      this.texto = '';
    } catch (e) {
      this.avisos.error('No se pudo guardar la nota', e);
    } finally {
      this.guardando.set(false);
    }
  }

  protected async borrar(nota: NotaVista): Promise<void> {
    const ficha = this.actual.ficha();
    const confirmado = await this.confirmacion.confirmar({
      titulo: 'Borrar nota', mensaje: 'La nota se borrará para todo el despacho.', aceptar: 'Borrar', peligroso: true,
    });
    if (!ficha || !confirmado) {
      return;
    }
    try {
      await firstValueFrom(this.api.eliminarNotaContacto(ficha.id, nota.id));
      this.notas.update((lista) => lista.filter((n) => n.id !== nota.id));
    } catch (e) {
      this.avisos.error('No se pudo borrar la nota', e);
    }
  }

  private async cargar(): Promise<void> {
    const ficha = this.actual.ficha();
    if (!ficha) {
      return;
    }
    try {
      this.notas.set(await firstValueFrom(this.api.listarNotasContacto(ficha.id)));
    } catch (e) {
      this.avisos.error('No se pudieron cargar las notas', e);
    } finally {
      this.cargando.set(false);
    }
  }
}
