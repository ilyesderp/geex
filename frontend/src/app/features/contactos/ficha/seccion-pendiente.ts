import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { ActivatedRoute } from '@angular/router';
import { map } from 'rxjs';
import { SECCIONES_FICHA } from './secciones';

/** Apartado de la ficha que se construye en una fase posterior: se explica qué tendrá. */
@Component({
  selector: 'geex-seccion-pendiente',
  imports: [MatIconModule],
  template: `
    @if (seccion(); as s) {
      <section class="geex-tarjeta pendiente">
        <mat-icon class="pendiente__icono" aria-hidden="true">{{ s.icono }}</mat-icon>
        <h2>{{ s.nombre }}</h2>
        <p>{{ s.descripcion }}</p>
        <p class="geex-etiqueta geex-etiqueta--info">
          {{ s.fase === 1 ? 'Disponible en la próxima entrega de esta fase' : 'Disponible en la fase ' + s.fase + ' del proyecto' }}
        </p>
      </section>
    }
  `,
  styles: `
    .pendiente { display: flex; flex-direction: column; align-items: center; text-align: center; gap: 8px; padding: 40px 24px; }
    .pendiente p { margin: 0; color: var(--geex-texto-suave); max-width: 520px; line-height: 1.5; }
    .pendiente .geex-etiqueta { margin-top: 8px; }
    .pendiente__icono { font-size: 44px; width: 44px; height: 44px; color: #b6c0d0; }
  `,
})
export class SeccionPendiente {
  private readonly ruta = toSignal(inject(ActivatedRoute).url.pipe(map((u) => u[0]?.path)));
  protected readonly seccion = computed(() => SECCIONES_FICHA.find((s) => s.ruta === this.ruta()));
}
