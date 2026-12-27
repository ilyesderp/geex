import { AbstractControl, FormArray, ValidationErrors, ValidatorFn } from '@angular/forms';

/*
 * Las mismas comprobaciones que hace el servidor (DocumentoIdentidad.java y Contacto.java), en el
 * navegador para avisar debajo del campo sin esperar a guardar. El servidor vuelve a comprobarlo todo.
 */

const LETRAS_DNI = 'TRWAGMYFPDXBNJZSQVHLCKE';
const LETRAS_CONTROL_EMPRESA = 'JABCDEFGHI';

export function normalizarDocumento(numero: string | null | undefined): string {
  return (numero ?? '').toUpperCase().replace(/[\s.-]/g, '');
}

export function dniValido(numero: string): boolean {
  return /^\d{8}[A-Z]$/.test(numero) && LETRAS_DNI[Number(numero.slice(0, 8)) % 23] === numero[8];
}

export function nieValido(numero: string): boolean {
  if (!/^[XYZ]\d{7}[A-Z]$/.test(numero)) {
    return false;
  }
  const cifras = 'XYZ'.indexOf(numero[0]) + numero.slice(1, 8);
  return LETRAS_DNI[Number(cifras) % 23] === numero[8];
}

export function nifEmpresaValido(numero: string): boolean {
  if (!/^[ABCDEFGHJNPQRSUVW]\d{7}[0-9A-J]$/.test(numero)) {
    return false;
  }
  let suma = 0;
  for (let i = 1; i <= 7; i++) {
    const cifra = Number(numero[i]);
    if (i % 2 === 1) {
      const doble = cifra * 2;
      suma += Math.floor(doble / 10) + (doble % 10);
    } else {
      suma += cifra;
    }
  }
  const control = (10 - (suma % 10)) % 10;
  return numero[8] === String(control) || numero[8] === LETRAS_CONTROL_EMPRESA[control];
}

/** Error del número de documento según su tipo, o null si es válido (o está vacío). */
export function errorDocumento(tipo: string | null | undefined, numero: string | null | undefined): string | null {
  const limpio = normalizarDocumento(numero);
  if (!limpio) {
    return null;
  }
  switch (tipo) {
    case 'DNI':
      return dniValido(limpio) ? null : 'DNI no válido: 8 cifras y la letra correcta';
    case 'NIE':
      return nieValido(limpio) ? null : 'NIE no válido: X, Y o Z, 7 cifras y la letra correcta';
    case 'NIF':
      return dniValido(limpio) || nieValido(limpio) || nifEmpresaValido(limpio)
        ? null : 'NIF no válido: revisa la letra y las cifras';
    case null:
    case undefined:
    case '':
      return 'Elige el tipo de documento';
    default:
      return /^[A-Z0-9]{5,20}$/.test(limpio) ? null : 'Entre 5 y 20 letras o cifras';
  }
}

/** Validador del grupo: comprueba «numeroDocumento» según «tipoDocumento». */
export const documentoValido: ValidatorFn = (grupo: AbstractControl): ValidationErrors | null => {
  const numero = grupo.get('numeroDocumento');
  const error = errorDocumento(grupo.get('tipoDocumento')?.value, numero?.value);
  if (numero) {
    const errores = { ...(numero.errors ?? {}) };
    delete errores['documento'];
    numero.setErrors(error ? { ...errores, documento: error } : Object.keys(errores).length ? errores : null);
  }
  return null;
};

/**
 * "Que no se pueda guardar la ficha del cliente si no están" teléfono y correo (pág. 10): ambos en un
 * cliente; al menos uno en un contacto vinculado.
 */
export function mediosObligatorios(esVinculado: (grupo: AbstractControl) => boolean): ValidatorFn {
  return (grupo: AbstractControl): ValidationErrors | null => {
    const telefonos = (grupo.get('telefonos') as FormArray | null)?.length ?? 0;
    const emails = (grupo.get('emails') as FormArray | null)?.length ?? 0;
    if (esVinculado(grupo)) {
      return telefonos || emails ? null : { medios: 'Añade al menos un teléfono o un correo electrónico' };
    }
    if (telefonos && emails) {
      return null;
    }
    return { medios: !telefonos && !emails
      ? 'Para guardar la ficha hacen falta al menos un teléfono y un correo electrónico'
      : !telefonos ? 'Falta el teléfono: un cliente necesita al menos un teléfono y un correo electrónico'
        : 'Falta el correo electrónico: un cliente necesita al menos un teléfono y un correo electrónico' };
  };
}

/** Teléfono: cifras, espacios y el prefijo con +. */
export const PATRON_TELEFONO = /^\+?[0-9 ()./-]{6,30}$/;
