import { inject, Injectable } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { CatalogosService } from '../api/generated';
import { ValorVista } from '../api/generated/model/valorVista';

export type TipoLista = Parameters<CatalogosService['listarValores']>[0];

export interface ListaCargada {
  /** Todos los valores (también los desactivados, para mostrar los que ya tiene una ficha). */
  valores: ValorVista[];
  etiqueta(codigo: string | null | undefined): string;
  /** Opciones para un desplegable: los activos y, si se indica, el valor actual aunque esté desactivado. */
  opciones(actual?: string | null): ValorVista[];
}

/**
 * Listas desplegables del despacho, cargadas una vez por sesión de pantalla y compartidas: las usan los
 * formularios (opciones) y los listados (nombre de cada código).
 */
@Injectable({ providedIn: 'root' })
export class ListasDesplegables {
  private readonly api = inject(CatalogosService);
  private readonly cache = new Map<TipoLista, Promise<ListaCargada>>();

  cargar(tipo: TipoLista): Promise<ListaCargada> {
    let lista = this.cache.get(tipo);
    if (!lista) {
      lista = firstValueFrom(this.api.listarValores(tipo, true)).then(crearLista);
      // Si falla, que se pueda volver a intentar
      lista.catch(() => this.cache.delete(tipo));
      this.cache.set(tipo, lista);
    }
    return lista;
  }

  async cargarVarias<T extends TipoLista>(tipos: readonly T[]): Promise<Record<T, ListaCargada>> {
    const cargadas = await Promise.all(tipos.map((t) => this.cargar(t)));
    return Object.fromEntries(tipos.map((t, i) => [t, cargadas[i]])) as Record<T, ListaCargada>;
  }

  /** Tras cambiar las listas en Configuración, que se vuelvan a pedir. */
  olvidar(): void {
    this.cache.clear();
  }
}

function crearLista(valores: ValorVista[]): ListaCargada {
  const porCodigo = new Map(valores.map((v) => [v.codigo, v]));
  return {
    valores,
    etiqueta: (codigo) => (codigo ? porCodigo.get(codigo)?.etiqueta ?? codigo : ''),
    opciones: (actual) => valores.filter((v) => v.activo || v.codigo === actual),
  };
}
