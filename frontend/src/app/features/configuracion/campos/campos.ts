import { Component, inject, OnInit, signal, TemplateRef, viewChild } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { firstValueFrom } from 'rxjs';
import { CamposPersonalizadosService } from '../../../api/generated';
import { CampoVista } from '../../../api/generated/model/campoVista';
import { SesionService } from '../../../core/sesion/sesion.service';
import { AvisosService } from '../../../core/ui/avisos.service';

type TipoCampo = CampoVista['tipo'];

const TIPOS: { valor: TipoCampo; nombre: string; descripcion: string; icono: string }[] = [
  { valor: 'TEXTO', nombre: 'Texto', descripcion: 'Una línea de texto libre', icono: 'short_text' },
  { valor: 'NUMERO', nombre: 'Número', descripcion: 'Importes, cantidades…', icono: 'pin' },
  { valor: 'FECHA', nombre: 'Fecha', descripcion: 'Día, mes y año', icono: 'event' },
  { valor: 'SI_NO', nombre: 'Sí / No', descripcion: 'Una casilla', icono: 'toggle_on' },
  { valor: 'LISTA', nombre: 'Lista de opciones', descripcion: 'Elegir una de varias opciones', icono: 'list' },
];

/**
 * Campos propios del despacho para la ficha de contacto («Otros datos»). El tipo de un campo no cambia
 * una vez creado; si ya no se usa, se desactiva y sus valores se conservan.
 */
@Component({
  selector: 'geex-campos-personalizados',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatIconModule, MatInputModule,
    MatProgressBarModule, MatSelectModule, MatSlideToggleModule, MatTooltipModule],
  templateUrl: './campos.html',
  styleUrl: './campos.scss',
})
export class CamposPersonalizados implements OnInit {
  private readonly api = inject(CamposPersonalizadosService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);
  private readonly plantillaCampo = viewChild.required<TemplateRef<unknown>>('dialogoCampo');
  private dialogoAbierto: MatDialogRef<unknown> | null = null;

  protected readonly puedeEditar = inject(SesionService).tienePermiso('CONFIGURACION_GESTIONAR');
  protected readonly tipos = TIPOS;
  protected readonly campos = signal<CampoVista[]>([]);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  /** Campo que se edita en el diálogo; `null` al crear uno nuevo. */
  protected readonly editando = signal<CampoVista | null>(null);

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    etiqueta: ['', [Validators.required, Validators.maxLength(80)]],
    tipo: ['TEXTO' as TipoCampo, Validators.required],
    opciones: [''],
  });

  async ngOnInit(): Promise<void> {
    await this.cargar();
  }

  protected tipo(valor: TipoCampo) {
    return TIPOS.find((t) => t.valor === valor) ?? TIPOS[0];
  }

  protected resumenOpciones(campo: CampoVista): string {
    const primeras = campo.opciones.slice(0, 4).join(', ');
    return campo.opciones.length > 4 ? `${primeras} y ${campo.opciones.length - 4} más` : primeras;
  }

  protected abrirNuevo(): void {
    this.editando.set(null);
    this.formulario.reset({ etiqueta: '', tipo: 'TEXTO', opciones: '' });
    this.formulario.controls.tipo.enable();
    this.abrirDialogo();
  }

  protected abrirEdicion(campo: CampoVista): void {
    this.editando.set(campo);
    this.formulario.reset({ etiqueta: campo.etiqueta, tipo: campo.tipo, opciones: campo.opciones.join('\n') });
    this.formulario.controls.tipo.disable();
    this.abrirDialogo();
  }

  protected opcionesEscritas(): string[] {
    return this.formulario.controls.opciones.value.split('\n').map((o) => o.trim()).filter((o) => o);
  }

  protected async guardar(): Promise<void> {
    const tipo = this.formulario.controls.tipo.value;
    const opciones = tipo === 'LISTA' ? this.opcionesEscritas() : [];
    if (this.formulario.invalid || (tipo === 'LISTA' && !opciones.length)) {
      this.formulario.markAllAsTouched();
      return;
    }
    const etiqueta = this.formulario.controls.etiqueta.value.trim();
    const campo = this.editando();
    this.guardando.set(true);
    try {
      if (campo) {
        await firstValueFrom(this.api.modificarCampoPersonalizado('CONTACTO', campo.id,
          { etiqueta, opciones, activo: campo.activo, version: campo.version }));
        this.avisos.exito(`Campo «${etiqueta}» actualizado`);
      } else {
        await firstValueFrom(this.api.crearCampoPersonalizado('CONTACTO', { etiqueta, tipo, opciones }));
        this.avisos.exito(`Campo «${etiqueta}» creado: ya aparece en la ficha de cada contacto`);
      }
      this.dialogoAbierto?.close();
      await this.cargar();
    } catch (e) {
      this.avisos.error('No se pudo guardar el campo', e);
    } finally {
      this.guardando.set(false);
    }
  }

  protected async cambiarActivo(campo: CampoVista, activo: boolean): Promise<void> {
    try {
      await firstValueFrom(this.api.modificarCampoPersonalizado('CONTACTO', campo.id,
        { etiqueta: campo.etiqueta, opciones: campo.opciones, activo, version: campo.version }));
      this.avisos.exito(activo
        ? `«${campo.etiqueta}» vuelve a aparecer en las fichas`
        : `«${campo.etiqueta}» ya no aparece en las fichas; sus datos se conservan`);
    } catch (e) {
      this.avisos.error('No se pudo guardar el cambio', e);
    }
    await this.cargar();
  }

  protected async mover(indice: number, desplazamiento: -1 | 1): Promise<void> {
    const lista = [...this.campos()];
    const destino = indice + desplazamiento;
    if (destino < 0 || destino >= lista.length) {
      return;
    }
    [lista[indice], lista[destino]] = [lista[destino], lista[indice]];
    this.campos.set(lista);
    try {
      this.campos.set(await firstValueFrom(this.api.reordenarCamposPersonalizados('CONTACTO',
        { ids: lista.map((c) => c.id) })));
    } catch (e) {
      this.avisos.error('No se pudo cambiar el orden', e);
      await this.cargar();
    }
  }

  private abrirDialogo(): void {
    this.dialogoAbierto = this.dialogo.open(this.plantillaCampo(), { width: '520px' });
  }

  private async cargar(): Promise<void> {
    this.cargando.set(true);
    try {
      this.campos.set(await firstValueFrom(this.api.listarCamposPersonalizados('CONTACTO', true)));
    } catch (e) {
      this.avisos.error('No se pudieron cargar los campos', e);
    } finally {
      this.cargando.set(false);
    }
  }
}
