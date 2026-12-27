import { Component, computed, inject, input, OnInit, signal, TemplateRef, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { PlazosService } from '../../api/generated';
import { FilaPlazo } from '../../api/generated/model/filaPlazo';
import { ListaCargada, ListasDesplegables } from '../../core/listas-desplegables.service';
import { AvisosService } from '../../core/ui/avisos.service';
import { FuenteLista, ListaConVistas, Lista } from '../../shared/lista/lista';
import { ColumnaLista, EstadoLista, FiltroLista } from '../../shared/lista/lista.model';
import { PlantillaAcciones, PlantillaCelda, PlantillaFilaMovil } from '../../shared/lista/plantillas';
import {
  claseEstado,
  ESTADOS_NACIONALIDAD,
  ESTADOS_RENOVACION,
  fechaCorta,
  opcionesAnio,
  OPCIONES_MES,
  siguientePaso,
  textoDias,
} from './plazos-ui';

export type ModoListado = 'RENOVACIONES' | 'NACIONALIDADES' | 'PLAZOS';

type Orden = NonNullable<Parameters<PlazosService['listarPlazos']>[6]>;
type Tipo = FilaPlazo['tipo'];

const ORDEN_POR_COLUMNA: Record<string, Orden> = {
  nombre: 'NOMBRE',
  codigo: 'CODIGO',
  vencimiento: 'VENCIMIENTO',
  aviso: 'AVISO',
  limite: 'LIMITE',
  dias: 'SIGUIENTE_HITO',
  estado: 'SIGUIENTE_HITO',
  siguienteHito: 'SIGUIENTE_HITO',
};

interface Textos {
  titulo: string;
  descripcion: string;
  lista: ListaConVistas;
  tipos: Tipo[] | undefined;
}

const TEXTOS: Record<ModoListado, Textos> = {
  RENOVACIONES: {
    titulo: 'Renovaciones',
    descripcion: 'Tarjetas de residencia por caducar: cuándo avisar al cliente y hasta cuándo puede presentar la renovación.',
    lista: 'RENOVACIONES',
    tipos: ['RENOVACION_RESIDENCIA'],
  },
  NACIONALIDADES: {
    titulo: 'Nacionalidades',
    descripcion: 'Clientes que pueden pedir la nacionalidad española por residencia, y desde cuándo.',
    lista: 'NACIONALIDADES',
    tipos: ['NACIONALIDAD'],
  },
  PLAZOS: {
    titulo: 'Plazos',
    descripcion: 'Todas las fechas críticas del despacho, de la más urgente a la más lejana.',
    lista: 'PLAZOS',
    tipos: undefined,
  },
};

/**
 * Renovaciones (págs. 50-51), Nacionalidades (págs. 51-52) y Plazos (págs. 59-60): el mismo modelo de lectura
 * con distintas columnas. El estado de cada fila lo calcula el servidor con la fecha de hoy.
 */
@Component({
  selector: 'geex-listado-plazos',
  imports: [RouterLink, MatButtonModule, MatDialogModule, MatIconModule, MatMenuModule, MatTooltipModule, Lista,
    PlantillaCelda, PlantillaFilaMovil, PlantillaAcciones],
  templateUrl: './listado-plazos.html',
  styleUrl: './listado-plazos.scss',
})
export class ListadoPlazos implements OnInit {
  private readonly api = inject(PlazosService);
  private readonly listas = inject(ListasDesplegables);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);
  private readonly plantillaDetalle = viewChild.required<TemplateRef<unknown>>('detalle');

  /** Desde los datos de la ruta. */
  readonly modo = input.required<ModoListado>();

  protected readonly tipo: FilaPlazo[] = [];
  protected readonly listo = signal(false);
  private readonly cargadas = signal<Partial<Record<'REGIMEN' | 'SUPUESTO_NACIONALIDAD' | 'TIPO_RESIDENCIA', ListaCargada>>>({});
  protected readonly seleccionada = signal<FilaPlazo | null>(null);
  protected readonly textos = computed(() => TEXTOS[this.modo()]);
  protected readonly idPlazo = (p: FilaPlazo) => p.id;
  protected readonly claseEstado = claseEstado;
  protected readonly fecha = fechaCorta;
  protected readonly dias = textoDias;

  protected readonly columnas = computed<ColumnaLista<FilaPlazo>[]>(() => {
    const comunes: ColumnaLista<FilaPlazo>[] = [
      { clave: 'codigo', titulo: 'Código', valor: (p) => String(p.codigo).padStart(5, '0'), ordenable: true,
        ocultaPorDefecto: true, peso: 0.6, minimo: 92 },
      { clave: 'nombre', titulo: 'Cliente', valor: (p) => p.nombre, ordenable: true, fija: true, peso: 2, minimo: 200 },
    ];
    const estado: ColumnaLista<FilaPlazo> = { clave: 'estado', titulo: 'Estado', valor: (p) => p.estadoEtiqueta,
      ordenable: true, peso: 1.5, minimo: 200 };
    const dias: ColumnaLista<FilaPlazo> = { clave: 'dias', titulo: 'Próximo paso', valor: (p) => p.dias,
      ordenable: true, peso: 0.9, minimo: 145 };
    switch (this.modo()) {
      case 'RENOVACIONES':
        return [...comunes,
          { clave: 'regimen', titulo: 'Régimen', valor: (p) => this.etiqueta('REGIMEN', p.claveRegla), peso: 1.1, minimo: 130 },
          { clave: 'tipoResidencia', titulo: 'Residencia actual', valor: (p) => this.etiqueta('TIPO_RESIDENCIA', p.tipoResidencia),
            ocultaPorDefecto: true, peso: 1.3, minimo: 150 },
          { clave: 'vencimiento', titulo: 'Caducidad', valor: (p) => this.dia(p.vencimiento), ordenable: true, peso: 0.8,
            minimo: 125 },
          { clave: 'aviso', titulo: 'Avisar desde', valor: (p) => this.dia(p.aviso), ordenable: true, peso: 0.8,
            minimo: 135, ocultaPorDefecto: true },
          { clave: 'limite', titulo: 'Último día', valor: (p) => this.dia(p.limite), ordenable: true, peso: 0.8, minimo: 125 },
          { clave: 'siguienteTipo', titulo: 'Tarjeta futura', valor: (p) => this.etiqueta('TIPO_RESIDENCIA', p.siguienteTipo),
            peso: 1.3, minimo: 150 },
          estado, dias];
      case 'NACIONALIDADES':
        return [...comunes,
          { clave: 'supuesto', titulo: 'Supuesto', valor: (p) => this.etiqueta('SUPUESTO_NACIONALIDAD', p.claveRegla),
            peso: 1.6, minimo: 160 },
          { clave: 'fechaBase', titulo: 'Residencia legal desde', valor: (p) => this.dia(p.fechaBase), peso: 0.9,
            minimo: 120, ocultaPorDefecto: true },
          { clave: 'aviso', titulo: 'Avisar desde', valor: (p) => this.dia(p.aviso), ordenable: true, peso: 0.8,
            minimo: 135, ocultaPorDefecto: true },
          { clave: 'vencimiento', titulo: 'Puede solicitarla desde', valor: (p) => this.dia(p.vencimiento),
            ordenable: true, peso: 1, minimo: 130 },
          estado, dias];
      default:
        return [...comunes,
          { clave: 'tipo', titulo: 'Tipo', valor: (p) => (p.tipo === 'NACIONALIDAD' ? 'Nacionalidad' : 'Renovación'),
            peso: 0.9, minimo: 110 },
          { clave: 'paso', titulo: 'Qué toca', valor: (p) => this.paso(p), peso: 2.2, minimo: 220 },
          { clave: 'siguienteHito', titulo: 'Fecha', valor: (p) => this.dia(p.siguienteHito), ordenable: true,
            peso: 0.8, minimo: 105 },
          estado, dias];
    }
  });

  protected readonly filtros = computed<FiltroLista<FilaPlazo>[]>(() => {
    const opciones = (lista: 'REGIMEN' | 'SUPUESTO_NACIONALIDAD') => (this.cargadas()[lista]?.valores ?? [])
      .map((v) => ({ valor: v.codigo, etiqueta: v.etiqueta }));
    const mes = (p: FilaPlazo) => String(Number(p.vencimiento.slice(5, 7)));
    const anio = (p: FilaPlazo) => p.vencimiento.slice(0, 4);
    switch (this.modo()) {
      case 'RENOVACIONES':
        return [
          { clave: 'estado', titulo: 'Estado', valor: (p) => p.estado, opciones: ESTADOS_RENOVACION },
          { clave: 'regla', titulo: 'Régimen', valor: (p) => p.claveRegla, opciones: opciones('REGIMEN') },
          { clave: 'anio', titulo: 'Año de caducidad', valor: anio, opciones: opcionesAnio(2, 10) },
          { clave: 'mes', titulo: 'Mes de caducidad', valor: mes, opciones: OPCIONES_MES },
        ];
      case 'NACIONALIDADES':
        return [
          { clave: 'estado', titulo: 'Estado', valor: (p) => p.estado, opciones: ESTADOS_NACIONALIDAD },
          { clave: 'regla', titulo: 'Supuesto', valor: (p) => p.claveRegla, opciones: opciones('SUPUESTO_NACIONALIDAD') },
          { clave: 'anio', titulo: 'Año en que puede solicitarla', valor: anio, opciones: opcionesAnio(10, 10) },
          { clave: 'mes', titulo: 'Mes en que puede solicitarla', valor: mes, opciones: OPCIONES_MES },
        ];
      default:
        return [
          { clave: 'tipo', titulo: 'Tipo', valor: (p) => p.tipo, opciones: [
            { valor: 'RENOVACION_RESIDENCIA', etiqueta: 'Renovación de residencia' },
            { valor: 'NACIONALIDAD', etiqueta: 'Nacionalidad' }] },
          { clave: 'estado', titulo: 'Estado', valor: (p) => p.estado, opciones: [...ESTADOS_RENOVACION,
            { valor: 'PUEDE_SOLICITARLA', etiqueta: 'Puede solicitar la nacionalidad' }] },
        ];
    }
  });

  protected readonly fuente: FuenteLista<FilaPlazo> = async (estado, desde, limite) => {
    const p = this.parametros(estado);
    return firstValueFrom(this.api.listarPlazos(p.busqueda, p.tipo, p.estado, p.regla, p.anio, p.mes, p.orden,
      p.descendente, desde, limite));
  };

  async ngOnInit(): Promise<void> {
    try {
      this.cargadas.set(await this.listas.cargarVarias(['REGIMEN', 'SUPUESTO_NACIONALIDAD', 'TIPO_RESIDENCIA'] as const));
    } catch (e) {
      this.avisos.error('No se pudieron cargar las listas desplegables', e);
    }
    this.listo.set(true);
  }

  protected etiqueta(lista: 'REGIMEN' | 'SUPUESTO_NACIONALIDAD' | 'TIPO_RESIDENCIA', codigo: string | null | undefined): string {
    return codigo ? this.cargadas()[lista]?.etiqueta(codigo) ?? codigo : '';
  }

  protected paso(p: FilaPlazo): string {
    return siguientePaso(p, p.tipo === 'NACIONALIDAD');
  }

  /** Pestaña de la ficha donde se ve y se cambia este plazo. */
  protected enlace(p: FilaPlazo): string[] {
    return ['/contactos', p.contactoId, p.tipo === 'NACIONALIDAD' ? 'nacionalidad' : 'residencia'];
  }

  protected verFechas(p: FilaPlazo): void {
    this.seleccionada.set(p);
    this.dialogo.open(this.plantillaDetalle(), { width: '520px', autoFocus: 'dialog' });
  }

  private dia(iso: string | null | undefined): Date | null {
    return iso ? new Date(`${iso}T00:00:00`) : null;
  }

  private parametros(estado: EstadoLista) {
    const f = (clave: string) => (estado.filtros[clave]?.length ? estado.filtros[clave] : undefined);
    const numeros = (clave: string) => f(clave)?.map(Number);
    const tiposFiltro = f('tipo') as Tipo[] | undefined;
    return {
      busqueda: estado.busqueda.trim() || undefined,
      tipo: this.textos().tipos ?? tiposFiltro,
      estado: f('estado'),
      regla: f('regla'),
      anio: numeros('anio'),
      mes: numeros('mes'),
      orden: (estado.orden ? ORDEN_POR_COLUMNA[estado.orden.campo] : undefined) ?? 'SIGUIENTE_HITO',
      descendente: estado.orden?.direccion === 'DESC',
    };
  }
}
