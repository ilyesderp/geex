import { BreakpointObserver } from '@angular/cdk/layout';
import { CdkVirtualScrollViewport, ScrollingModule } from '@angular/cdk/scrolling';
import { NgTemplateOutlet } from '@angular/common';
import {
  afterNextRender,
  Component,
  computed,
  contentChild,
  contentChildren,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  input,
  OnInit,
  output,
  signal,
  TemplateRef,
  viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatDividerModule } from '@angular/material/divider';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { firstValueFrom, map } from 'rxjs';
import { VistasService } from '../../api/generated';
import { VistaRespuesta } from '../../api/generated/model/vistaRespuesta';
import { AvisosService } from '../../core/ui/avisos.service';
import { ConfirmacionService } from '../../core/ui/confirmacion.service';
import {
  aConfiguracion,
  aplicarEstado,
  ColumnaLista,
  desdeConfiguracion,
  Direccion,
  EstadoLista,
  estadoInicial,
  FiltroLista,
  mismoEstado,
  OrdenLista,
  ValorCelda,
} from './lista.model';
import { PlantillaAcciones, PlantillaCelda, PlantillaFilaMovil } from './plantillas';

export type ListaConVistas = Parameters<VistasService['listarVistas']>[0];

/**
 * Datos del servidor para listados grandes: se piden por tramos según se desplaza (parece una sola lista,
 * pero nunca se cargan 50.000 filas de golpe). Búsqueda, filtros y orden los aplica el servidor.
 */
export type FuenteLista<T> = (estado: EstadoLista, desde: number, limite: number) =>
  Promise<{ filas: T[]; total: number }>;

export interface SolicitudExportacion {
  formato: 'EXCEL' | 'PDF';
  estado: EstadoLista;
}

/** Filas por tramo y cuánto antes del final se pide el siguiente. */
const TRAMO = 100;
const MARGEN_CARGA = 40;

/** Mismo punto de corte que las utilidades globales `geex-oculto-movil` / `geex-solo-movil`. */
const CONSULTA_MOVIL = '(max-width: 600px)';
/** Separación entre columnas y relleno lateral de cada fila (ver lista.scss). */
const HUECO_COLUMNAS = 12;
const RELLENO_FILA = 16;
const ANCHO_ACCIONES = 56;

/**
 * Listado de GEEX: una sola lista continua (desplazamiento virtual: solo se pintan las filas visibles, así
 * va igual de fluida con 50 filas que con 50.000), buscador, filtros, orden, columnas a elegir y vistas
 * guardadas por usuario.
 *
 * Si las columnas no caben con su ancho mínimo (móvil, ventana estrecha, panel lateral), cada fila pasa a
 * ser una tarjeta, sin cabecera de tabla, y el orden se elige con «Ordenar por».
 */
@Component({
  selector: 'geex-lista',
  imports: [NgTemplateOutlet, FormsModule, ScrollingModule, MatButtonModule, MatCheckboxModule, MatDialogModule,
    MatDividerModule,
    MatFormFieldModule, MatIconModule, MatInputModule, MatMenuModule, MatProgressBarModule, MatSelectModule,
    MatTooltipModule],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class Lista<T> implements OnInit {
  private readonly vistasApi = inject(VistasService);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly dialogo = inject(MatDialog);

  /** Listado al que pertenecen las vistas guardadas. */
  readonly listaId = input.required<ListaConVistas>();
  /** Nombre del listado para lectores de pantalla, p. ej. «Usuarios del despacho». */
  readonly titulo = input.required<string>();
  readonly columnas = input.required<ColumnaLista<T>[]>();
  readonly filtros = input<FiltroLista<T>[]>([]);
  /** Filas ya cargadas (listados pequeños). Para listados grandes, «fuente». */
  readonly filas = input<readonly T[]>([]);
  readonly fuente = input<FuenteLista<T> | null>(null);
  /** Muestra «Exportar» (Excel y PDF); quien usa el listado genera el archivo. */
  readonly exportable = input(false);
  readonly exportar = output<SolicitudExportacion>();
  readonly identificador = input.required<(fila: T) => string>();
  readonly ordenInicial = input<OrdenLista | null>(null);
  readonly cargando = input(false);
  readonly placeholderBusqueda = input('Buscar');
  /** Texto en el que se busca; por defecto, los valores de todas las columnas. */
  readonly textoBusqueda = input<((fila: T) => string) | undefined>(undefined);
  readonly textoVacio = input('No hay resultados.');
  /** Alturas fijas de fila (el desplazamiento virtual las necesita). */
  readonly alturaFila = input(56);
  readonly alturaFilaMovil = input(96);

  private readonly plantillasCelda = contentChildren(PlantillaCelda);
  protected readonly plantillaMovil = contentChild(PlantillaFilaMovil);
  protected readonly plantillaAcciones = contentChild(PlantillaAcciones);
  private readonly plantillaGuardar = viewChild.required<TemplateRef<unknown>>('dialogoGuardar');
  private readonly plantillaFiltros = viewChild.required<TemplateRef<unknown>>('dialogoFiltros');
  private readonly viewport = viewChild(CdkVirtualScrollViewport);
  private dialogoAbierto: MatDialogRef<unknown> | null = null;

  protected readonly esMovil = toSignal(
    inject(BreakpointObserver).observe(CONSULTA_MOVIL).pipe(map((r) => r.matches)),
    { initialValue: false },
  );
  /** Ancho real del listado (no de la ventana): decide si la tabla cabe. */
  private readonly anchoDisponible = signal(Number.POSITIVE_INFINITY);

  // ── Datos del servidor ───────────────────────────────────────────────────
  private readonly remotas = signal<T[]>([]);
  private readonly totalRemoto = signal(0);
  protected readonly cargandoRemoto = signal(false);
  /** Se pide la primera página cuando ya se ha aplicado la vista predeterminada (si la hay). */
  private readonly iniciado = signal(false);
  private peticion = 0;
  private temporizador: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    const anfitrion = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
    const destruccion = inject(DestroyRef);
    afterNextRender(() => {
      this.anchoDisponible.set(anfitrion.clientWidth);
      const observador = new ResizeObserver(([entrada]) => this.anchoDisponible.set(entrada.contentRect.width));
      observador.observe(anfitrion);
      destruccion.onDestroy(() => observador.disconnect());
    });

    // Cualquier cambio de búsqueda, filtros u orden vuelve a pedir desde el principio (la búsqueda, con una
    // pequeña espera para no lanzar una petición por cada letra)
    let busquedaAnterior = '';
    effect(() => {
      const estado = this.estado();
      if (!this.fuente() || !this.iniciado()) {
        return;
      }
      const soloBusqueda = estado.busqueda !== busquedaAnterior;
      busquedaAnterior = estado.busqueda;
      clearTimeout(this.temporizador);
      this.temporizador = setTimeout(() => void this.cargarDesde(0), soloBusqueda ? 300 : 0);
    });
    destruccion.onDestroy(() => clearTimeout(this.temporizador));

    // Al acercarse al final de lo cargado, el siguiente tramo
    effect((alLimpiar) => {
      const viewport = this.viewport();
      if (!viewport) {
        return;
      }
      const suscripcion = viewport.renderedRangeStream.subscribe((rango) => {
        const cargadas = this.remotas().length;
        if (this.fuente() && !this.cargandoRemoto() && cargadas < this.totalRemoto()
          && rango.end >= cargadas - MARGEN_CARGA) {
          void this.cargarDesde(cargadas);
        }
      });
      alLimpiar(() => suscripcion.unsubscribe());
    });
  }

  /** Vuelve a pedir el listado (p. ej. después de borrar una fila). */
  recargar(): void {
    if (this.fuente()) {
      void this.cargarDesde(0);
    }
  }

  private async cargarDesde(desde: number): Promise<void> {
    const fuente = this.fuente();
    if (!fuente) {
      return;
    }
    const numero = ++this.peticion;
    this.cargandoRemoto.set(true);
    try {
      const resultado = await fuente(this.estado(), desde, TRAMO);
      if (numero !== this.peticion) {
        return; // Llegó tarde: ya se pidió otra cosa
      }
      this.totalRemoto.set(resultado.total);
      this.remotas.update((actuales) => (desde === 0 ? resultado.filas : [...actuales, ...resultado.filas]));
    } catch (e) {
      if (numero === this.peticion) {
        this.avisos.error('No se pudo cargar el listado', e);
      }
    } finally {
      if (numero === this.peticion) {
        this.cargandoRemoto.set(false);
      }
    }
  }

  protected readonly estado = signal<EstadoLista>({ busqueda: '', filtros: {}, orden: null, columnas: [] });
  protected readonly vistas = signal<VistaRespuesta[]>([]);
  protected readonly vistaActiva = signal<VistaRespuesta | null>(null);

  /** Formulario del diálogo «Guardar vista». */
  protected nombreVista = '';
  protected vistaPredeterminada = false;
  protected readonly guardando = signal(false);
  /** Filtros que se están eligiendo en el diálogo (se aplican al pulsar «Aplicar»). */
  protected borradorFiltros: Record<string, string[]> = {};

  protected readonly plantillasPorColumna = computed(() => {
    const mapa = new Map<string, TemplateRef<{ $implicit: T }>>();
    this.plantillasCelda().forEach((p) => mapa.set(p.geexCelda(), p.plantilla as TemplateRef<{ $implicit: T }>));
    return mapa;
  });

  protected readonly columnasVisibles = computed(() => {
    const porClave = new Map(this.columnas().map((c) => [c.clave, c]));
    return this.estado().columnas.map((c) => porClave.get(c)).filter((c): c is ColumnaLista<T> => !!c);
  });

  protected readonly columnasOrdenables = computed(() => this.columnas().filter((c) => c.ordenable));

  protected readonly plantillaRejilla = computed(() => {
    // El mínimo de cada columna es su suelo: si no caben todos, la lista ya pasa a tarjetas
    const pistas = this.columnasVisibles().map((c) => `minmax(${c.minimo ?? 120}px, ${c.peso ?? 1}fr)`);
    if (this.plantillaAcciones()) {
      pistas.push('56px');
    }
    return pistas.join(' ');
  });

  protected readonly visibles = computed(() => this.fuente()
    ? this.remotas()
    : aplicarEstado(this.filas(), this.estado(), this.columnas(), this.filtros(), this.textoBusqueda()));

  /** Total de filas que cumplen la búsqueda y los filtros (en el servidor, aunque no estén todas cargadas). */
  protected readonly totalFiltrado = computed(() => (this.fuente() ? this.totalRemoto() : this.visibles().length));

  private readonly anchoMinimoTabla = computed(() => {
    const columnas = this.columnasVisibles();
    const acciones = this.plantillaAcciones() ? 1 : 0;
    return columnas.reduce((total, c) => total + (c.minimo ?? 120), 0)
      + acciones * ANCHO_ACCIONES + HUECO_COLUMNAS * (columnas.length + acciones - 1) + RELLENO_FILA;
  });

  /** Filas como tarjetas: en el móvil o cuando las columnas no caben con su ancho mínimo. */
  protected readonly modoTarjetas = computed(() => this.esMovil() || this.anchoDisponible() < this.anchoMinimoTabla());

  protected readonly altura = computed(() => (this.modoTarjetas() ? this.alturaFilaMovil() : this.alturaFila()));

  protected readonly filtrosActivos = computed(() => {
    const estado = this.estado();
    return this.filtros().flatMap((f) =>
      (estado.filtros[f.clave] ?? []).map((valor) => ({
        filtro: f,
        valor,
        etiqueta: f.opciones.find((o) => o.valor === valor)?.etiqueta ?? valor,
      })),
    );
  });

  /** La vista activa tiene cambios sin guardar (o, sin vista, se ha cambiado algo respecto a la estándar). */
  protected readonly modificada = computed(() => {
    const activa = this.vistaActiva();
    const referencia = activa
      ? desdeConfiguracion(activa.configuracion, this.columnas(), this.filtros())
      : estadoInicial(this.columnas(), this.ordenInicial());
    return !mismoEstado(this.estado(), referencia);
  });

  async ngOnInit(): Promise<void> {
    this.estado.set(estadoInicial(this.columnas(), this.ordenInicial()));
    try {
      const vistas = await firstValueFrom(this.vistasApi.listarVistas(this.listaId()));
      this.vistas.set(vistas);
      const predeterminada = vistas.find((v) => v.predeterminada);
      if (predeterminada) {
        this.aplicarVista(predeterminada);
      }
    } catch (e) {
      // El listado funciona igual sin vistas guardadas
      this.avisos.error('No se pudieron cargar tus vistas guardadas', e);
    }
    this.iniciado.set(true);
  }

  protected solicitarExportacion(formato: 'EXCEL' | 'PDF'): void {
    this.exportar.emit({ formato, estado: this.estado() });
  }

  // ── Búsqueda, filtros, orden y columnas ──────────────────────────────────

  protected buscar(texto: string): void {
    this.estado.update((e) => ({ ...e, busqueda: texto }));
  }

  /** Cabecera: ascendente → descendente → sin orden. */
  protected alternarOrden(columna: ColumnaLista<T>): void {
    if (!columna.ordenable) {
      return;
    }
    const actual = this.estado().orden;
    let orden: OrdenLista | null;
    if (actual?.campo !== columna.clave) {
      orden = { campo: columna.clave, direccion: 'ASC' };
    } else if (actual.direccion === 'ASC') {
      orden = { campo: columna.clave, direccion: 'DESC' };
    } else {
      orden = null;
    }
    this.estado.update((e) => ({ ...e, orden }));
  }

  protected ordenarPor(campo: string | null): void {
    const direccion: Direccion = this.estado().orden?.direccion ?? 'ASC';
    this.estado.update((e) => ({ ...e, orden: campo ? { campo, direccion } : null }));
  }

  protected invertirOrden(): void {
    const orden = this.estado().orden;
    if (orden) {
      this.estado.update((e) => ({ ...e, orden: { ...orden, direccion: orden.direccion === 'ASC' ? 'DESC' : 'ASC' } }));
    }
  }

  protected ordenAria(columna: ColumnaLista<T>): 'ascending' | 'descending' | 'none' | null {
    if (!columna.ordenable) {
      return null;
    }
    const orden = this.estado().orden;
    return orden?.campo !== columna.clave ? 'none' : orden.direccion === 'ASC' ? 'ascending' : 'descending';
  }

  protected columnaVisible(clave: string): boolean {
    return this.estado().columnas.includes(clave);
  }

  protected alternarColumna(columna: ColumnaLista<T>): void {
    if (columna.fija) {
      return;
    }
    this.estado.update((e) => {
      // Se respeta el orden definido de las columnas al volver a mostrar una
      const visibles = new Set(e.columnas);
      if (visibles.has(columna.clave)) {
        visibles.delete(columna.clave);
      } else {
        visibles.add(columna.clave);
      }
      return { ...e, columnas: this.columnas().map((c) => c.clave).filter((c) => visibles.has(c)) };
    });
  }

  protected abrirFiltros(): void {
    this.borradorFiltros = structuredClone(this.estado().filtros);
    this.dialogoAbierto = this.dialogo.open(this.plantillaFiltros(), { width: '480px', autoFocus: 'dialog' });
  }

  protected aplicarFiltros(): void {
    const limpios = Object.fromEntries(Object.entries(this.borradorFiltros).filter(([, v]) => v?.length));
    this.estado.update((e) => ({ ...e, filtros: limpios }));
    this.dialogoAbierto?.close();
  }

  protected quitarFiltro(clave: string, valor: string): void {
    this.estado.update((e) => {
      const restantes = (e.filtros[clave] ?? []).filter((v) => v !== valor);
      const filtros = { ...e.filtros, [clave]: restantes };
      if (!restantes.length) {
        delete filtros[clave];
      }
      return { ...e, filtros };
    });
  }

  protected quitarFiltros(): void {
    this.estado.update((e) => ({ ...e, filtros: {} }));
  }

  // ── Vistas guardadas ─────────────────────────────────────────────────────

  protected aplicarVista(vista: VistaRespuesta | null): void {
    this.vistaActiva.set(vista);
    this.estado.set(vista
      ? desdeConfiguracion(vista.configuracion, this.columnas(), this.filtros())
      : estadoInicial(this.columnas(), this.ordenInicial()));
  }

  protected abrirGuardar(): void {
    this.nombreVista = '';
    this.vistaPredeterminada = false;
    this.dialogoAbierto = this.dialogo.open(this.plantillaGuardar(), { width: '440px' });
  }

  protected async guardarNueva(): Promise<void> {
    const nombre = this.nombreVista.trim();
    if (!nombre) {
      return;
    }
    this.guardando.set(true);
    try {
      const vista = await firstValueFrom(this.vistasApi.crearVista(this.listaId(), {
        nombre,
        predeterminada: this.vistaPredeterminada,
        configuracion: aConfiguracion(this.estado()),
      }));
      this.dialogoAbierto?.close();
      await this.recargarVistas(vista.id);
      this.avisos.exito(`Vista «${vista.nombre}» guardada`);
    } catch (e) {
      this.avisos.error('No se pudo guardar la vista', e);
    } finally {
      this.guardando.set(false);
    }
  }

  protected async guardarCambios(): Promise<void> {
    const activa = this.vistaActiva();
    if (activa) {
      await this.actualizar(activa, activa.predeterminada, `Vista «${activa.nombre}» actualizada`);
    }
  }

  protected async alternarPredeterminada(): Promise<void> {
    const activa = this.vistaActiva();
    if (activa) {
      await this.actualizar(activa, !activa.predeterminada, activa.predeterminada
        ? `«${activa.nombre}» ya no se abre por defecto`
        : `«${activa.nombre}» se abrirá por defecto`, activa.configuracion);
    }
  }

  protected async eliminarVista(): Promise<void> {
    const activa = this.vistaActiva();
    if (!activa) {
      return;
    }
    const confirmado = await this.confirmacion.confirmar({
      titulo: 'Eliminar vista',
      mensaje: `Se eliminará la vista «${activa.nombre}». Los datos del listado no cambian.`,
      aceptar: 'Eliminar',
      peligroso: true,
    });
    if (!confirmado) {
      return;
    }
    try {
      await firstValueFrom(this.vistasApi.eliminarVista(this.listaId(), activa.id));
      this.vistaActiva.set(null);
      await this.recargarVistas(null);
      this.avisos.exito(`Vista «${activa.nombre}» eliminada`);
    } catch (e) {
      this.avisos.error('No se pudo eliminar la vista', e);
    }
  }

  private async actualizar(vista: VistaRespuesta, predeterminada: boolean, mensaje: string,
                           configuracion = aConfiguracion(this.estado())): Promise<void> {
    try {
      await firstValueFrom(this.vistasApi.modificarVista(this.listaId(), vista.id,
        { nombre: vista.nombre, predeterminada, configuracion }));
      await this.recargarVistas(vista.id);
      this.avisos.exito(mensaje);
    } catch (e) {
      this.avisos.error('No se pudo actualizar la vista', e);
    }
  }

  /** Recarga las vistas y marca la indicada como activa; lo que se ve en el listado no cambia. */
  private async recargarVistas(idActiva: string | null): Promise<void> {
    const vistas = await firstValueFrom(this.vistasApi.listarVistas(this.listaId()));
    this.vistas.set(vistas);
    this.vistaActiva.set(vistas.find((v) => v.id === idActiva) ?? null);
  }

  // ── Presentación ─────────────────────────────────────────────────────────

  protected plantillaDe(columna: ColumnaLista<T>): TemplateRef<{ $implicit: T }> | undefined {
    return this.plantillasPorColumna().get(columna.clave);
  }

  protected texto(columna: ColumnaLista<T>, fila: T): string {
    return formatear(columna.valor(fila), columna.formato);
  }

  protected readonly pista = (_: number, fila: T) => this.identificador()(fila);
}

function formatear(valor: ValorCelda, formato: ColumnaLista<unknown>['formato']): string {
  if (valor === null || valor === undefined || valor === '') {
    return '—';
  }
  if (valor instanceof Date) {
    const fecha = valor.toLocaleDateString('es-ES', { day: '2-digit', month: '2-digit', year: 'numeric' });
    return formato === 'fecha-hora'
      ? `${fecha} ${valor.toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' })}`
      : fecha;
  }
  return typeof valor === 'number' ? valor.toLocaleString('es-ES') : valor;
}
