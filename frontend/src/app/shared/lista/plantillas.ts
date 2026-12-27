import { Directive, inject, input, TemplateRef } from '@angular/core';

export interface ContextoFila<T> {
  $implicit: T;
}

/*
 * Plantillas que el listado pinta en cada fila. El input «…De» (las mismas filas que recibe el listado)
 * solo sirve para que el compilador conozca el tipo de `let-fila` y compruebe las plantillas.
 */

/** Contenido propio de una celda: `<ng-template geexCelda="estado" [geexCeldaDe]="filas" let-fila>`. */
@Directive({ selector: 'ng-template[geexCelda]' })
export class PlantillaCelda<T> {
  readonly geexCelda = input.required<string>();
  readonly geexCeldaDe = input<readonly T[]>();
  readonly plantilla = inject<TemplateRef<ContextoFila<T>>>(TemplateRef);

  // Guarda de tipo de Angular para el contexto de la plantilla: el parámetro solo se usa en el tipo
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  static ngTemplateContextGuard<T>(_dir: PlantillaCelda<T>, _ctx: unknown): _ctx is ContextoFila<T> {
    return true;
  }
}

/** Contenido de cada fila en el móvil, donde la tabla se muestra como tarjetas. */
@Directive({ selector: 'ng-template[geexFilaMovil]' })
export class PlantillaFilaMovil<T> {
  readonly geexFilaMovilDe = input<readonly T[]>();
  readonly plantilla = inject<TemplateRef<ContextoFila<T>>>(TemplateRef);

  // Guarda de tipo de Angular para el contexto de la plantilla: el parámetro solo se usa en el tipo
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  static ngTemplateContextGuard<T>(_dir: PlantillaFilaMovil<T>, _ctx: unknown): _ctx is ContextoFila<T> {
    return true;
  }
}

/** Botones de acción de cada fila (a la derecha, en escritorio y en móvil). */
@Directive({ selector: 'ng-template[geexAccionesFila]' })
export class PlantillaAcciones<T> {
  readonly geexAccionesFilaDe = input<readonly T[]>();
  readonly plantilla = inject<TemplateRef<ContextoFila<T>>>(TemplateRef);

  // Guarda de tipo de Angular para el contexto de la plantilla: el parámetro solo se usa en el tipo
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  static ngTemplateContextGuard<T>(_dir: PlantillaAcciones<T>, _ctx: unknown): _ctx is ContextoFila<T> {
    return true;
  }
}
