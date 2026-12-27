import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, firstValueFrom, map } from 'rxjs';
import { ContactosService } from '../../../api/generated';
import { mensajeDeError, problemaDe } from '../../../core/errores';
import { ListaCargada, ListasDesplegables } from '../../../core/listas-desplegables.service';
import { SesionService } from '../../../core/sesion/sesion.service';
import { AvisosService } from '../../../core/ui/avisos.service';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { FichaActual } from './ficha-actual';
import { SECCIONES_FICHA } from './secciones';

/**
 * Ficha del contacto: cabecera con el nombre y el estado, índice de apartados siempre visible a la
 * izquierda (en el móvil, un selector) y el apartado elegido.
 */
@Component({
  selector: 'geex-ficha-contacto',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatButtonModule, MatIconModule, MatMenuModule,
    MatProgressBarModule, MatTooltipModule],
  providers: [FichaActual],
  templateUrl: './ficha-layout.html',
  styleUrl: './ficha-layout.scss',
})
export class FichaContactoLayout {
  private readonly contactosApi = inject(ContactosService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly sesion = inject(SesionService);
  protected readonly actual = inject(FichaActual);

  /** Identificador de la ruta (/contactos/:id). */
  readonly id = input.required<string>();

  protected readonly secciones = SECCIONES_FICHA;
  protected readonly tiposCliente = signal<ListaCargada | null>(null);
  protected readonly puedeBorrar = this.sesion.tienePermiso('CONTACTOS_BORRAR');
  protected readonly ficha = this.actual.ficha;
  protected readonly noEncontrado = computed(() => problemaDe(this.actual.error()).status === 404);
  protected readonly errorCarga = computed(() => (this.actual.error() ? mensajeDeError(this.actual.error()) : null));

  private readonly url = toSignal(
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd), map(() => this.router.url)),
    { initialValue: this.router.url },
  );

  protected readonly seccionActual = computed(() => {
    const segmento = this.url().split(/[?#]/)[0].split('/').pop();
    return this.secciones.find((s) => s.ruta === segmento) ?? this.secciones[0];
  });

  constructor() {
    // Solo se vigila el identificador de la ruta: la carga lee otras señales (p. ej. la sesión en el interceptor)
    // y no debe repetirse cuando cambian
    effect(() => {
      const id = this.id();
      untracked(() => void this.actual.cargar(id));
    });
    void inject(ListasDesplegables).cargar('TIPO_CLIENTE').then((l) => this.tiposCliente.set(l)).catch(() => undefined);
  }

  protected async enviarAPapelera(): Promise<void> {
    const ficha = this.ficha();
    if (!ficha) {
      return;
    }
    const confirmado = await this.confirmacion.confirmar({
      titulo: 'Enviar a la papelera',
      mensaje: `${ficha.nombreCompleto} dejará de aparecer en los listados. Podrás restaurarlo desde la papelera.`,
      aceptar: 'Enviar a la papelera',
      peligroso: true,
    });
    if (!confirmado) {
      return;
    }
    try {
      await firstValueFrom(this.contactosApi.enviarContactoAPapelera(ficha.id));
      this.avisos.exito(`${ficha.nombreCompleto} está en la papelera`);
      await this.router.navigate(['/contactos']);
    } catch (e) {
      this.avisos.error('No se pudo enviar a la papelera', e);
    }
  }

  protected async restaurar(): Promise<void> {
    const ficha = this.ficha();
    if (!ficha) {
      return;
    }
    try {
      this.actual.actualizar(await firstValueFrom(this.contactosApi.restaurarContacto(ficha.id)));
      this.avisos.exito(`${ficha.nombreCompleto} vuelve a estar activo`);
    } catch (e) {
      this.avisos.error('No se pudo restaurar', e);
    }
  }
}
