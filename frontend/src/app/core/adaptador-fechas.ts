import { Injectable, Provider } from '@angular/core';
import { DateAdapter, MAT_DATE_FORMATS, MAT_DATE_LOCALE, MatDateFormats, NativeDateAdapter } from '@angular/material/core';

const FORMATO_ES = /^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4}|\d{2})$/;
const FORMATO_ISO = /^(\d{4})-(\d{2})-(\d{2})$/;

/**
 * Fechas escritas a mano como en España (dd/mm/aaaa). El adaptador nativo de Angular Material usa
 * `Date.parse`, que lee «05/03/2027» como 3 de mayo y rechaza «17/03/1984»: inadmisible en un programa
 * cuyo dato clave es la fecha de caducidad de una tarjeta.
 */
@Injectable()
export class AdaptadorFechasEs extends NativeDateAdapter {
  override parse(valor: unknown, formato?: object): Date | null {
    if (typeof valor !== 'string') {
      return super.parse(valor, formato);
    }
    const texto = valor.trim();
    if (!texto) {
      return null;
    }
    const iso = FORMATO_ISO.exec(texto);
    if (iso) {
      return fechaValida(+iso[1], +iso[2], +iso[3]) ?? this.invalid();
    }
    const es = FORMATO_ES.exec(texto);
    if (!es) {
      return this.invalid();
    }
    return fechaValida(anioCompleto(es[3]), +es[2], +es[1]) ?? this.invalid();
  }
}

/** Dos cifras: hasta 20 años en el futuro es este siglo; si no, el anterior (nacimientos). */
function anioCompleto(texto: string): number {
  if (texto.length === 4) {
    return +texto;
  }
  const actual = new Date().getFullYear();
  const siglo = Math.floor(actual / 100) * 100;
  const anio = siglo + +texto;
  return anio > actual + 20 ? anio - 100 : anio;
}

/** La fecha local a medianoche, o null si el día no existe (31/04, 29/02 en año no bisiesto…). */
function fechaValida(anio: number, mes: number, dia: number): Date | null {
  const fecha = new Date(anio, mes - 1, dia);
  fecha.setFullYear(anio); // años < 100 sin sumar 1900
  return fecha.getFullYear() === anio && fecha.getMonth() === mes - 1 && fecha.getDate() === dia ? fecha : null;
}

/** Siempre con dos cifras («02/06/2016»), igual que en los listados. */
export const FORMATOS_FECHA_ES: MatDateFormats = {
  parse: { dateInput: null },
  display: {
    dateInput: { day: '2-digit', month: '2-digit', year: 'numeric' },
    monthYearLabel: { year: 'numeric', month: 'short' },
    dateA11yLabel: { year: 'numeric', month: 'long', day: 'numeric' },
    monthYearA11yLabel: { year: 'numeric', month: 'long' },
  },
};

export function provideFechasEs(): Provider[] {
  return [
    { provide: DateAdapter, useClass: AdaptadorFechasEs },
    { provide: MAT_DATE_FORMATS, useValue: FORMATOS_FECHA_ES },
    { provide: MAT_DATE_LOCALE, useValue: 'es-ES' },
  ];
}
