import { ConfiguracionVista } from '../../api/generated/model/configuracionVista';

/** Valor de una celda tal como se ordena y se busca. */
export type ValorCelda = string | number | Date | null | undefined;

export interface ColumnaLista<T> {
  clave: string;
  titulo: string;
  /** Valor para ordenar, buscar y mostrar (si la columna no tiene plantilla propia). */
  valor: (fila: T) => ValorCelda;
  /**
   * Parte proporcional del ancho (por defecto 1). Las columnas nunca imponen un mínimo: si no caben, el
   * texto se acorta con «…», así la tabla nunca se sale por la derecha al estrechar la ventana.
   */
  peso?: number;
  /**
   * Ancho mínimo en píxeles para que la columna se lea bien (por defecto 120). Si las columnas visibles
   * no caben con su mínimo, el listado pasa a mostrarse como tarjetas en vez de apretarlas.
   */
  minimo?: number;
  ordenable?: boolean;
  /** No se puede ocultar (p. ej. el nombre). */
  fija?: boolean;
  /** Oculta hasta que el usuario la añade desde «Columnas». */
  ocultaPorDefecto?: boolean;
  alinear?: 'inicio' | 'fin';
  /** Para fechas: solo el día (por defecto) o también la hora. */
  formato?: 'fecha' | 'fecha-hora';
}

export interface OpcionFiltro {
  valor: string;
  etiqueta: string;
}

/** Filtro de selección múltiple sobre un valor de la fila. */
export interface FiltroLista<T> {
  clave: string;
  titulo: string;
  opciones: OpcionFiltro[];
  valor: (fila: T) => string | null | undefined;
}

export type Direccion = 'ASC' | 'DESC';

export interface OrdenLista {
  campo: string;
  direccion: Direccion;
}

/** Lo que el usuario ha elegido en el listado; es lo que se guarda en una vista. */
export interface EstadoLista {
  busqueda: string;
  filtros: Record<string, string[]>;
  orden: OrdenLista | null;
  columnas: string[];
}

export function estadoInicial<T>(columnas: ColumnaLista<T>[], orden: OrdenLista | null): EstadoLista {
  return {
    busqueda: '',
    filtros: {},
    orden,
    columnas: columnas.filter((c) => !c.ocultaPorDefecto).map((c) => c.clave),
  };
}

export function aConfiguracion(estado: EstadoLista): ConfiguracionVista {
  return {
    busqueda: estado.busqueda,
    columnas: estado.columnas,
    filtros: Object.fromEntries(Object.entries(estado.filtros).filter(([, v]) => v.length)),
    orden: estado.orden ? [{ campo: estado.orden.campo, direccion: estado.orden.direccion }] : [],
  };
}

/**
 * Estado a partir de una vista guardada. Se descartan las columnas, filtros u opciones que ya no existen
 * (la vista pudo guardarse con una versión anterior del listado).
 */
export function desdeConfiguracion<T>(
  config: ConfiguracionVista,
  columnas: ColumnaLista<T>[],
  filtros: FiltroLista<T>[],
): EstadoLista {
  const claves = new Set(columnas.map((c) => c.clave));
  const visibles = config.columnas.filter((c) => claves.has(c));
  columnas.filter((c) => c.fija && !visibles.includes(c.clave)).forEach((c) => visibles.unshift(c.clave));
  const filtrosValidos: Record<string, string[]> = {};
  for (const filtro of filtros) {
    const permitidos = new Set(filtro.opciones.map((o) => o.valor));
    const elegidos = (config.filtros[filtro.clave] ?? []).filter((v) => permitidos.has(v));
    if (elegidos.length) {
      filtrosValidos[filtro.clave] = elegidos;
    }
  }
  const orden = config.orden.find((o) => columnas.some((c) => c.clave === o.campo && c.ordenable));
  return {
    busqueda: config.busqueda,
    filtros: filtrosValidos,
    orden: orden ? { campo: orden.campo, direccion: orden.direccion } : null,
    columnas: visibles,
  };
}

export function mismoEstado(a: EstadoLista, b: EstadoLista): boolean {
  return JSON.stringify(aConfiguracion(a)) === JSON.stringify(aConfiguracion(b));
}

/** Texto sin tildes ni mayúsculas, para buscar como lo haría una persona. */
export function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim();
}

const COMPARADOR = new Intl.Collator('es', { sensitivity: 'base', numeric: true });

export function compararValores(a: ValorCelda, b: ValorCelda): number {
  const vacioA = a === null || a === undefined || a === '';
  const vacioB = b === null || b === undefined || b === '';
  if (vacioA || vacioB) {
    return vacioA === vacioB ? 0 : vacioA ? 1 : -1;
  }
  if (a instanceof Date && b instanceof Date) {
    return a.getTime() - b.getTime();
  }
  if (typeof a === 'number' && typeof b === 'number') {
    return a - b;
  }
  return COMPARADOR.compare(String(a), String(b));
}

/** Búsqueda, filtros y orden en el navegador (listados pequeños, como Usuarios). */
export function aplicarEstado<T>(
  filas: readonly T[],
  estado: EstadoLista,
  columnas: ColumnaLista<T>[],
  filtros: FiltroLista<T>[],
  textoBusqueda?: (fila: T) => string,
): T[] {
  const texto = normalizar(estado.busqueda);
  const activos = filtros.filter((f) => estado.filtros[f.clave]?.length);
  let resultado = filas.filter((fila) => {
    const cumpleFiltros = activos.every((f) => estado.filtros[f.clave].includes(f.valor(fila) ?? ''));
    if (!cumpleFiltros) {
      return false;
    }
    if (!texto) {
      return true;
    }
    const contenido = textoBusqueda
      ? textoBusqueda(fila)
      : columnas.map((c) => c.valor(fila)).filter((v) => v !== null && v !== undefined).join(' ');
    return normalizar(contenido).includes(texto);
  });
  const orden = estado.orden;
  const columna = orden && columnas.find((c) => c.clave === orden.campo);
  if (orden && columna) {
    const signo = orden.direccion === 'ASC' ? 1 : -1;
    // Los vacíos siempre al final, sea cual sea la dirección
    resultado = [...resultado].sort((x, y) => {
      const a = columna.valor(x);
      const b = columna.valor(y);
      const vacio = (v: ValorCelda) => v === null || v === undefined || v === '';
      if (vacio(a) || vacio(b)) {
        return compararValores(a, b);
      }
      return signo * compararValores(a, b);
    });
  }
  return resultado;
}
