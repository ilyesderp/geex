import { Component, computed, effect, inject, input, OnDestroy, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { firstValueFrom } from 'rxjs';
import { FichaContactoService } from '../../../api/generated';
import { ArchivoVista } from '../../../api/generated/model/archivoVista';
import { FichaContacto } from '../../../api/generated/model/fichaContacto';
import { SesionService } from '../../../core/sesion/sesion.service';
import { abrirArchivo, errorDeDescarga, tamanoLegible } from '../../../core/ui/archivos';
import { AvisosService } from '../../../core/ui/avisos.service';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { FichaActual } from './ficha-actual';

type Cara = 'ANVERSO' | 'REVERSO';

const TAMANO_MAXIMO = 10 * 1024 * 1024;
const EXTENSIONES = /\.(jpe?g|png|webp|pdf)$/i;

/**
 * "Dos recuadros para subir el anverso y el reverso de la tarjeta de residencia del cliente en formato
 * jpg o pdf o el pasaporte" (pág. 7). Las imágenes se ven en miniatura; el archivo se pide a la API con la
 * sesión del usuario y se muestra desde memoria.
 */
@Component({
  selector: 'geex-documento-identidad',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, MatTooltipModule],
  template: `
    <div class="caras">
      @for (cara of caras; track cara.valor) {
        @let archivo = archivoDe(cara.valor);
        <div class="cara" [class.cara--arrastrando]="arrastrando() === cara.valor"
             (dragover)="alArrastrar($event, cara.valor)" (dragleave)="arrastrando.set(null)"
             (drop)="alSoltar($event, cara.valor)">
          <span class="cara__titulo">{{ cara.nombre }}</span>
          @if (subiendo() === cara.valor) { <mat-progress-bar mode="indeterminate" /> }
          @if (archivo) {
            <button type="button" class="cara__vista" (click)="abrir(cara.valor)" [disabled]="!puedeVer"
                    [attr.aria-label]="'Ver el ' + cara.nombre.toLowerCase() + ': ' + archivo.nombre">
              @if (miniaturas()[cara.valor]; as url) {
                <img [src]="url" [alt]="''" />
              } @else {
                <mat-icon aria-hidden="true">{{ archivo.tipo === 'application/pdf' ? 'picture_as_pdf' : 'image' }}</mat-icon>
              }
            </button>
            <span class="cara__nombre" [title]="archivo.nombre">{{ archivo.nombre }}</span>
            <span class="cara__detalle">{{ tamano(archivo.tamano) }}</span>
            <div class="cara__acciones">
              @if (puedeSubir()) {
                <label class="cara__boton" tabindex="0" (keydown.enter)="selector.click()" (keydown.space)="selector.click(); $event.preventDefault()">
                  <mat-icon aria-hidden="true">sync</mat-icon> Sustituir
                  <input #selector type="file" accept=".jpg,.jpeg,.png,.webp,.pdf,image/*,application/pdf"
                         (change)="alElegir($event, cara.valor)" />
                </label>
              }
              @if (puedeBorrar()) {
                <button matIconButton type="button" (click)="quitar(cara.valor)" matTooltip="Quitar"
                        [attr.aria-label]="'Quitar el ' + cara.nombre.toLowerCase()">
                  <mat-icon>delete</mat-icon>
                </button>
              }
            </div>
          } @else {
            <mat-icon class="cara__vacia" aria-hidden="true">add_photo_alternate</mat-icon>
            @if (puedeSubir()) {
              <label class="cara__boton cara__boton--principal" tabindex="0" (keydown.enter)="selector.click()"
                     (keydown.space)="selector.click(); $event.preventDefault()">
                <mat-icon aria-hidden="true">upload</mat-icon> Subir {{ cara.nombre.toLowerCase() }}
                <input #selector type="file" accept=".jpg,.jpeg,.png,.webp,.pdf,image/*,application/pdf"
                       (change)="alElegir($event, cara.valor)" />
              </label>
              <span class="cara__detalle cara__ayuda">o arrastra aquí la foto o el PDF</span>
            } @else {
              <span class="cara__detalle">Sin subir</span>
            }
          }
        </div>
      }
    </div>
  `,
  styles: `
    .caras { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
    .cara { position: relative; display: flex; flex-direction: column; align-items: center; gap: 6px; min-width: 0;
      padding: 14px; border: 2px dashed var(--geex-borde); border-radius: 12px; background: #fafbfd; text-align: center; }
    .cara--arrastrando { border-color: var(--geex-azul); background: #e8f0fb; }
    .cara mat-progress-bar { position: absolute; left: 0; right: 0; top: 0; }
    .cara__titulo { font-weight: 650; font-size: 0.9rem; }
    .cara__vista { display: grid; place-items: center; width: 100%; max-width: 260px; aspect-ratio: 85.6 / 54;
      border: 1px solid var(--geex-borde); border-radius: 8px; background: #fff; overflow: hidden; cursor: zoom-in; padding: 0; }
    .cara__vista:focus-visible { outline: 2px solid var(--geex-azul); outline-offset: 2px; }
    .cara__vista img { width: 100%; height: 100%; object-fit: cover; }
    .cara__vista mat-icon { font-size: 40px; width: 40px; height: 40px; color: var(--geex-texto-suave); }
    .cara__nombre { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 0.85rem; }
    .cara__detalle { font-size: 0.8rem; color: var(--geex-texto-suave); }
    .cara__vacia { font-size: 36px; width: 36px; height: 36px; color: #b6c0d0; }
    .cara__acciones { display: flex; align-items: center; gap: 4px; }
    .cara__boton { display: inline-flex; align-items: center; gap: 6px; padding: 6px 12px; border-radius: 999px;
      color: var(--geex-azul); font-weight: 600; font-size: 0.875rem; cursor: pointer; }
    .cara__boton:hover, .cara__boton:focus-visible { background: #e8f0fb; outline: none; }
    .cara__boton--principal { border: 1px solid var(--mat-sys-outline); }
    .cara__boton input { position: absolute; width: 1px; height: 1px; opacity: 0; pointer-events: none; }
    .cara__boton mat-icon { font-size: 18px; width: 18px; height: 18px; }
    @media (max-width: 600px) { .caras { grid-template-columns: minmax(0, 1fr); } .cara__ayuda { display: none; } }
  `,
})
export class DocumentoIdentidad implements OnDestroy {
  private readonly api = inject(FichaContactoService);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly fichaActual = inject(FichaActual);
  private readonly sesion = inject(SesionService);

  readonly ficha = input.required<FichaContacto>();

  protected readonly caras: { valor: Cara; nombre: string }[] = [
    { valor: 'ANVERSO', nombre: 'Anverso' },
    { valor: 'REVERSO', nombre: 'Reverso' },
  ];
  protected readonly subiendo = signal<Cara | null>(null);
  protected readonly arrastrando = signal<Cara | null>(null);
  protected readonly miniaturas = signal<Partial<Record<Cara, string>>>({});
  protected readonly puedeVer = this.sesion.tienePermiso('DOCUMENTOS_VER');
  protected readonly puedeSubir = computed(() => !this.ficha().enPapelera
    && this.sesion.tienePermiso('CONTACTOS_EDITAR') && this.sesion.tienePermiso('DOCUMENTOS_EDITAR'));
  protected readonly puedeBorrar = computed(() => !this.ficha().enPapelera
    && this.sesion.tienePermiso('CONTACTOS_EDITAR') && this.sesion.tienePermiso('DOCUMENTOS_BORRAR'));

  constructor() {
    // Miniaturas de las imágenes (se vuelven a pedir si cambia el archivo). Solo se vigila la ficha: la carga
    // lee y escribe las miniaturas, y si eso se vigilara también el efecto se volvería a lanzar a sí mismo sin fin.
    effect(() => {
      const ficha = this.ficha();
      const archivos = this.caras.map((cara) => ({ cara: cara.valor, archivo: this.archivoDe(cara.valor, ficha) }));
      untracked(() => archivos.forEach(({ cara, archivo }) => void this.cargarMiniatura(ficha.id, cara, archivo)));
    });
  }

  ngOnDestroy(): void {
    Object.values(this.miniaturas()).forEach((url) => url && URL.revokeObjectURL(url));
  }

  protected archivoDe(cara: Cara, ficha = this.ficha()): ArchivoVista | null {
    return (cara === 'ANVERSO' ? ficha.documentoAnverso : ficha.documentoReverso) ?? null;
  }

  protected tamano(bytes: number): string {
    return tamanoLegible(bytes);
  }

  protected alArrastrar(evento: DragEvent, cara: Cara): void {
    if (this.puedeSubir()) {
      evento.preventDefault();
      this.arrastrando.set(cara);
    }
  }

  protected async alSoltar(evento: DragEvent, cara: Cara): Promise<void> {
    evento.preventDefault();
    this.arrastrando.set(null);
    const archivo = evento.dataTransfer?.files?.[0];
    if (archivo && this.puedeSubir()) {
      await this.subir(cara, archivo);
    }
  }

  protected async alElegir(evento: Event, cara: Cara): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0];
    entrada.value = '';
    if (archivo) {
      await this.subir(cara, archivo);
    }
  }

  protected async abrir(cara: Cara): Promise<void> {
    try {
      abrirArchivo(await firstValueFrom(this.api.descargarDocumentoIdentidad(this.ficha().id, cara)));
    } catch (e) {
      this.avisos.error('No se pudo abrir el documento', await errorDeDescarga(e));
    }
  }

  protected async quitar(cara: Cara): Promise<void> {
    const confirmado = await this.confirmacion.confirmar({
      titulo: `Quitar el ${cara.toLowerCase()}`,
      mensaje: 'El archivo se borrará del almacén del despacho. Podrás subir otro cuando quieras.',
      aceptar: 'Quitar',
      peligroso: true,
    });
    if (!confirmado) {
      return;
    }
    try {
      await firstValueFrom(this.api.eliminarDocumentoIdentidad(this.ficha().id, cara));
      await this.fichaActual.cargar(this.ficha().id);
    } catch (e) {
      this.avisos.error('No se pudo quitar el documento', e);
    }
  }

  private async subir(cara: Cara, archivo: File): Promise<void> {
    // Comprobación rápida en el navegador; el servidor comprueba el tipo real por su contenido
    if (!EXTENSIONES.test(archivo.name)) {
      this.avisos.error('Formato no admitido: sube una foto (JPG, PNG o WebP) o un PDF');
      return;
    }
    if (archivo.size > TAMANO_MAXIMO) {
      this.avisos.error(`El archivo pesa ${tamanoLegible(archivo.size)}: el máximo es 10 MB`);
      return;
    }
    this.subiendo.set(cara);
    try {
      await firstValueFrom(this.api.subirDocumentoIdentidad(this.ficha().id, cara, archivo));
      await this.fichaActual.cargar(this.ficha().id);
      this.avisos.exito(`${cara === 'ANVERSO' ? 'Anverso' : 'Reverso'} guardado`);
    } catch (e) {
      this.avisos.error('No se pudo subir el archivo', e);
    } finally {
      this.subiendo.set(null);
    }
  }

  private async cargarMiniatura(contacto: string, cara: Cara, archivo: ArchivoVista | null): Promise<void> {
    const anterior = this.miniaturas()[cara];
    if (anterior) {
      URL.revokeObjectURL(anterior);
    }
    this.miniaturas.update((m) => ({ ...m, [cara]: undefined }));
    if (!archivo || archivo.tipo === 'application/pdf' || !this.puedeVer) {
      return;
    }
    try {
      const blob = await firstValueFrom(this.api.descargarDocumentoIdentidad(contacto, cara));
      this.miniaturas.update((m) => ({ ...m, [cara]: URL.createObjectURL(blob) }));
    } catch {
      // Sin miniatura se muestra el icono; abrirlo dará el error con detalle
    }
  }
}
