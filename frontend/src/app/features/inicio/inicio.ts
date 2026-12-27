import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { PlazosService } from '../../api/generated';
import { ResumenPlazos } from '../../api/generated/model/resumenPlazos';
import { MODULOS } from '../../core/modulos';
import { SesionService } from '../../core/sesion/sesion.service';

/**
 * Pantalla de inicio: los 24 apartados "a golpe de vista" (pág. 3 del documento).
 * Primero, en grande, los que ya se pueden usar; después, compactos, los que
 * están en preparación.
 */
@Component({
  selector: 'geex-inicio',
  imports: [RouterLink, MatIconModule],
  templateUrl: './inicio.html',
  styleUrl: './inicio.scss',
})
export class Inicio implements OnInit {
  protected readonly sesion = inject(SesionService);
  private readonly plazos = inject(PlazosService);
  private readonly resumen = signal<ResumenPlazos | null>(null);
  protected readonly disponibles = MODULOS.filter((m) => m.ruta
    && (!m.permiso || this.sesion.tienePermiso(m.permiso))
    && (m.clave !== 'configuracion' || this.sesion.puedeVerConfiguracion()));
  protected readonly pendientes = MODULOS.filter((m) => !m.ruta);

  protected readonly saludo = computed(() => {
    const hora = new Date().getHours();
    const momento = hora < 14 ? 'Buenos días' : hora < 21 ? 'Buenas tardes' : 'Buenas noches';
    return `${momento}, ${this.sesion.perfil()?.nombre ?? ''}`;
  });

  /** Lo que pide atención en Renovaciones, Nacionalidades y Plazos (el resto de mosaicos no lleva recuento). */
  protected readonly avisos = computed<Record<string, { texto: string; urgente: boolean } | undefined>>(() => {
    const r = this.resumen();
    if (!r) {
      return {};
    }
    const partes = (lista: [number, string, string][]) =>
      lista.filter(([n]) => n > 0).map(([n, uno, varios]) => `${n} ${n === 1 ? uno : varios}`).join(' · ');
    const renovaciones = partes([[r.renovacionesCaducadas, 'caducada', 'caducadas'],
      [r.renovacionesAvisar, 'por avisar', 'por avisar'], [r.renovacionesEnPlazo, 'en plazo', 'en plazo']]);
    const nacionalidades = partes([[r.nacionalidadesAvisar, 'por avisar', 'por avisar'],
      [r.nacionalidadesPuedenSolicitarla, 'puede solicitarla', 'pueden solicitarla']]);
    const pendientes = r.renovacionesCaducadas + r.renovacionesAvisar + r.renovacionesEnPlazo + r.nacionalidadesAvisar;
    return {
      renovaciones: renovaciones ? { texto: renovaciones, urgente: r.renovacionesCaducadas > 0 } : undefined,
      nacionalidades: nacionalidades ? { texto: nacionalidades, urgente: false } : undefined,
      plazos: pendientes ? { texto: `${pendientes} ${pendientes === 1 ? 'requiere' : 'requieren'} atención`,
        urgente: r.renovacionesCaducadas > 0 } : undefined,
    };
  });

  async ngOnInit(): Promise<void> {
    if (!this.sesion.tienePermiso('PLAZOS_VER')) {
      return;
    }
    try {
      this.resumen.set(await firstValueFrom(this.plazos.obtenerResumenPlazos()));
    } catch {
      // Sin recuentos la pantalla de inicio sigue siendo útil: no se muestra ningún error
    }
  }

  protected readonly hoy = new Intl.DateTimeFormat('es-ES', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date());
}
