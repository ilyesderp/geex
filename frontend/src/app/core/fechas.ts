/** Fecha local en formato aaaa-mm-dd (sin pasar por UTC, que la movería un día en algunas zonas horarias). */
export function fechaIso(fecha: Date): string {
  const mes = String(fecha.getMonth() + 1).padStart(2, '0');
  const dia = String(fecha.getDate()).padStart(2, '0');
  return `${fecha.getFullYear()}-${mes}-${dia}`;
}

/** Fecha aaaa-mm-dd como fecha local (a medianoche), o null. */
export function desdeIso(texto: string | null | undefined): Date | null {
  return texto ? new Date(`${texto}T00:00:00`) : null;
}
