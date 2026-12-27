/** Textos y estilos comunes de Renovaciones, Nacionalidades, Plazos y la ficha del contacto. */

export const ESTADOS_RENOVACION = [
  { valor: 'PROXIMA', etiqueta: 'Próxima' },
  { valor: 'AVISAR', etiqueta: 'Avisar al cliente' },
  { valor: 'EN_PLAZO', etiqueta: 'En plazo' },
  { valor: 'CADUCADA_CON_SANCION', etiqueta: 'Caducada: plazo con sanción' },
  { valor: 'FUERA_DE_PLAZO', etiqueta: 'Fuera de plazo' },
  { valor: 'PRESENTADA', etiqueta: 'Presentada' },
];

export const ESTADOS_NACIONALIDAD = [
  { valor: 'PROXIMA', etiqueta: 'Próxima' },
  { valor: 'AVISAR', etiqueta: 'Avisar al cliente' },
  { valor: 'PUEDE_SOLICITARLA', etiqueta: 'Puede solicitarla' },
];

export const MESES = ['Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio', 'Julio', 'Agosto', 'Septiembre',
  'Octubre', 'Noviembre', 'Diciembre'];

/** Opciones de mes para los filtros (valor 1-12). */
export const OPCIONES_MES = MESES.map((m, i) => ({ valor: String(i + 1), etiqueta: m }));

/** Años para los filtros: desde el pasado hasta los próximos (las tarjetas duran hasta 5 años, o 10). */
export function opcionesAnio(antes: number, despues: number): { valor: string; etiqueta: string }[] {
  const actual = new Date().getFullYear();
  const anios: { valor: string; etiqueta: string }[] = [];
  for (let a = actual - antes; a <= actual + despues; a++) {
    anios.push({ valor: String(a), etiqueta: String(a) });
  }
  return anios;
}

/** Color de la etiqueta de estado: lo que pide actuar destaca; lo vencido, en rojo. */
export function claseEstado(estado: string | null | undefined): string {
  switch (estado) {
    case 'AVISAR':
      return 'geex-etiqueta--aviso';
    case 'EN_PLAZO':
      return 'geex-etiqueta--info';
    case 'CADUCADA_CON_SANCION':
    case 'FUERA_DE_PLAZO':
      return 'geex-etiqueta--peligro';
    case 'PRESENTADA':
    case 'PUEDE_SOLICITARLA':
      return 'geex-etiqueta--exito';
    default:
      return '';
  }
}

/** «dd/mm/aaaa» a partir de «aaaa-mm-dd» (sin pasar por Date: ninguna zona horaria lo mueve). */
export function fechaCorta(iso: string | null | undefined): string {
  if (!iso) {
    return '';
  }
  const [a, m, d] = iso.split('-');
  return `${d}/${m}/${a}`;
}

function dias(n: number): string {
  return n === 1 ? '1 día' : `${n} días`;
}

/** Qué toca hacer y cuándo, en una frase. */
export function siguientePaso(p: { estado: string; dias?: number | null; presentadaEl?: string | null },
                              nacionalidad = false): string {
  const n = p.dias ?? 0;
  if (nacionalidad) {
    switch (p.estado) {
      case 'PROXIMA':
        return n === 0 ? 'Hoy toca avisar al cliente' : `Aviso al cliente dentro de ${dias(n)}`;
      case 'AVISAR':
        return `Avisa al cliente: podrá solicitarla dentro de ${dias(n)}`;
      default:
        return 'Ya puede solicitar la nacionalidad';
    }
  }
  switch (p.estado) {
    case 'PROXIMA':
      return n === 0 ? 'Hoy toca avisar al cliente' : `Aviso al cliente dentro de ${dias(n)}`;
    case 'AVISAR':
      return `Avisa al cliente: podrá presentarla dentro de ${dias(n)}`;
    case 'EN_PLAZO':
      return n === 0 ? 'Se puede presentar: la tarjeta caduca hoy' : `Se puede presentar: caduca dentro de ${dias(n)}`;
    case 'CADUCADA_CON_SANCION':
      return n === 0 ? 'Hoy es el último día (con posible sanción)'
        : `Caducada: quedan ${dias(n)} para presentarla, con posible sanción`;
    case 'FUERA_DE_PLAZO':
      return `Fuera de plazo desde hace ${dias(Math.abs(n))}`;
    case 'PRESENTADA':
      return p.presentadaEl ? `Renovación presentada el ${fechaCorta(p.presentadaEl)}` : 'Renovación presentada';
    default:
      return '';
  }
}

/** Texto corto para la columna de días: «12 días», «hoy», «hace 3 días», o vacío si ya no queda nada. */
export function textoDias(n: number | null | undefined): string {
  if (n === null || n === undefined) {
    return '';
  }
  if (n === 0) {
    return 'hoy';
  }
  return n > 0 ? dias(n) : `hace ${dias(-n)}`;
}
