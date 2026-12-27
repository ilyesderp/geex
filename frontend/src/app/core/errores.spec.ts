import { HttpErrorResponse } from '@angular/common/http';
import { mensajeDeError } from './errores';

describe('mensajes de error', () => {
  it('distingue un servidor caído de un error inesperado', () => {
    for (const status of [502, 503, 504]) {
      const error = new HttpErrorResponse({ status, error: '<html>Bad Gateway</html>' });
      expect(mensajeDeError(error)).toContain('no responde');
    }
  });

  it('sin red, pide comprobar la conexión', () => {
    expect(mensajeDeError(new HttpErrorResponse({ status: 0 }))).toContain('Comprueba tu conexión');
  });

  it('muestra el detalle que envía la API', () => {
    const error = new HttpErrorResponse({ status: 401, error: { detail: 'Correo electrónico o contraseña incorrectos' } });
    expect(mensajeDeError(error)).toBe('Correo electrónico o contraseña incorrectos');
  });
});
