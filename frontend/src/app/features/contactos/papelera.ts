import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ContactosService } from '../../api/generated';
import { ContactoEnPapelera } from '../../api/generated/model/contactoEnPapelera';
import { SesionService } from '../../core/sesion/sesion.service';
import { AvisosService } from '../../core/ui/avisos.service';
import { ConfirmacionService } from '../../core/ui/confirmacion.service';

/** Contactos borrados: se restauran o, solo el titular, se eliminan para siempre (con todos sus datos y archivos). */
@Component({
  selector: 'geex-contactos-papelera',
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule, MatProgressBarModule, MatTooltipModule],
  template: `
    <section class="geex-pagina">
      <div class="geex-pagina__cabecera">
        <div>
          <a class="volver" routerLink="/contactos"><mat-icon aria-hidden="true">arrow_back</mat-icon> Contactos</a>
          <h1>Papelera de contactos</h1>
          <p>Los contactos de la papelera no aparecen en los listados. Puedes restaurarlos;
            @if (esTitular) { eliminarlos definitivamente borra también sus notas, vínculos, consentimientos y archivos. }
            @else { solo un titular puede eliminarlos definitivamente. }
          </p>
        </div>
      </div>
      <div class="geex-tarjeta">
        @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
        <ul class="borrados">
          @for (c of borrados(); track c.id) {
            <li class="borrado">
              <div class="borrado__textos">
                <a class="borrado__nombre" [routerLink]="['/contactos', c.id, 'general']">{{ c.nombreCompleto }}</a>
                <span class="borrado__detalle">{{ c.codigo }} · borrado el {{ c.borradoEn | date: 'dd/MM/yyyy HH:mm' }}
                  {{ c.borradoPor ? 'por ' + c.borradoPor : '' }}</span>
              </div>
              <div class="borrado__acciones">
                <button matButton type="button" (click)="restaurar(c)"><mat-icon>restore_from_trash</mat-icon> Restaurar</button>
                @if (esTitular) {
                  <button matIconButton type="button" class="peligro" (click)="eliminar(c)" matTooltip="Eliminar definitivamente"
                          [attr.aria-label]="'Eliminar definitivamente a ' + c.nombreCompleto">
                    <mat-icon>delete_forever</mat-icon>
                  </button>
                }
              </div>
            </li>
          } @empty {
            @if (!cargando()) { <li class="geex-vacio">La papelera está vacía.</li> }
          }
        </ul>
      </div>
    </section>
  `,
  styles: `
    .volver { display: inline-flex; align-items: center; gap: 6px; margin-bottom: 6px; font-weight: 600; text-decoration: none; }
    .volver mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .borrados { list-style: none; margin: 0; padding: 0; }
    .borrado { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 12px; padding: 10px 0; border-top: 1px solid var(--geex-borde); }
    .borrado:first-child { border-top: 0; }
    .borrado__textos { flex: 1 1 240px; min-width: 0; display: flex; flex-direction: column; }
    .borrado__nombre { font-weight: 650; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .borrado__detalle { font-size: 0.85rem; color: var(--geex-texto-suave); }
    .borrado__acciones { flex: none; display: flex; align-items: center; gap: 4px; margin-left: auto; }
    .peligro { color: #a12a1f; }
  `,
})
export class PapeleraContactos implements OnInit {
  private readonly api = inject(ContactosService);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);

  protected readonly esTitular = inject(SesionService).perfil()?.despachoActual.rol === 'TITULAR';
  protected readonly borrados = signal<ContactoEnPapelera[]>([]);
  protected readonly cargando = signal(true);

  async ngOnInit(): Promise<void> {
    await this.cargar();
  }

  protected async restaurar(c: ContactoEnPapelera): Promise<void> {
    try {
      await firstValueFrom(this.api.restaurarContacto(c.id));
      this.borrados.update((lista) => lista.filter((x) => x.id !== c.id));
      this.avisos.exito(`${c.nombreCompleto} vuelve a estar en Contactos`);
    } catch (e) {
      this.avisos.error('No se pudo restaurar', e);
    }
  }

  protected async eliminar(c: ContactoEnPapelera): Promise<void> {
    const confirmado = await this.confirmacion.confirmar({
      titulo: 'Eliminar definitivamente',
      mensaje: `Se borrarán para siempre la ficha de ${c.nombreCompleto}, sus notas, vínculos, consentimientos y `
        + 'documentos. No se puede deshacer.',
      aceptar: 'Eliminar para siempre',
      peligroso: true,
    });
    if (!confirmado) {
      return;
    }
    try {
      await firstValueFrom(this.api.eliminarContactoDefinitivamente(c.id));
      this.borrados.update((lista) => lista.filter((x) => x.id !== c.id));
      this.avisos.exito(`${c.nombreCompleto} eliminado definitivamente`);
    } catch (e) {
      this.avisos.error('No se pudo eliminar', e);
    }
  }

  private async cargar(): Promise<void> {
    try {
      this.borrados.set(await firstValueFrom(this.api.listarPapeleraContactos()));
    } catch (e) {
      this.avisos.error('No se pudo cargar la papelera', e);
    } finally {
      this.cargando.set(false);
    }
  }
}
