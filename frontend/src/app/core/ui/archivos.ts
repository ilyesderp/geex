import { HttpErrorResponse } from '@angular/common/http';

/**
 * Archivos descargados de la API (con la sesión del usuario, nunca con enlaces públicos: ADR 0007). El
 * navegador los recibe como Blob y se muestran o guardan desde memoria.
 */

/** Guarda el archivo en el equipo con el nombre indicado. */
export function guardarArchivo(blob: Blob, nombre: string): void {
  const url = URL.createObjectURL(blob);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = nombre;
  enlace.rel = 'noopener';
  document.body.appendChild(enlace);
  enlace.click();
  enlace.remove();
  // Margen para que el navegador empiece la descarga antes de liberar la memoria
  setTimeout(() => URL.revokeObjectURL(url), 30_000);
}

/** Abre el archivo (PDF o imagen) en una pestaña nueva. */
export function abrirArchivo(blob: Blob): void {
  const url = URL.createObjectURL(blob);
  // Sin la opción «noopener» (con ella window.open siempre devuelve null): se corta el vínculo a mano
  const ventana = window.open(url, '_blank');
  if (ventana) {
    ventana.opener = null;
  } else {
    // Bloqueador de ventanas emergentes: se descarga
    guardarArchivo(blob, 'documento');
  }
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}

/** Nombre del archivo indicado por el servidor en Content-Disposition (filename* en UTF-8). */
export function nombreDeCabecera(cabecera: string | null, porDefecto: string): string {
  if (!cabecera) {
    return porDefecto;
  }
  const utf8 = /filename\*=UTF-8''([^;]+)/i.exec(cabecera);
  if (utf8) {
    return decodeURIComponent(utf8[1]);
  }
  const simple = /filename="?([^";]+)"?/i.exec(cabecera);
  return simple ? simple[1] : porDefecto;
}

export function tamanoLegible(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${Math.round(bytes / 1024)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toLocaleString('es-ES', { maximumFractionDigits: 1 })} MB`;
}

/**
 * En las descargas el cuerpo de un error también llega como Blob: se convierte en el JSON del error
 * (RFC 9457) para poder mostrar el mensaje del servidor.
 */
export async function errorDeDescarga(error: unknown): Promise<unknown> {
  if (error instanceof HttpErrorResponse && error.error instanceof Blob) {
    try {
      const cuerpo = JSON.parse(await error.error.text());
      return new HttpErrorResponse({ error: cuerpo, status: error.status, statusText: error.statusText, url: error.url ?? undefined });
    } catch {
      return error;
    }
  }
  return error;
}
