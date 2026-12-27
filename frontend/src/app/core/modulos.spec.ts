import { MODULOS, moduloPorClave } from './modulos';

describe('catálogo de módulos de la pantalla de inicio', () => {
  it('contiene los 24 apartados del documento, numerados del 1 al 24', () => {
    expect(MODULOS).toHaveLength(24);
    expect(MODULOS.map((m) => m.numero)).toEqual(Array.from({ length: 24 }, (_, i) => i + 1));
  });

  it('no repite claves', () => {
    expect(new Set(MODULOS.map((m) => m.clave)).size).toBe(MODULOS.length);
  });

  it('solo enlazan los módulos ya construidos (fase 1: Contactos, Renovaciones, Nacionalidades y Plazos)', () => {
    expect(MODULOS.filter((m) => m.ruta).map((m) => m.clave))
      .toEqual(['contactos', 'renovaciones', 'nacionalidades', 'configuracion', 'plazos']);
    expect(MODULOS.filter((m) => m.ruta).every((m) => m.fase <= 1)).toBe(true);
    expect(moduloPorClave('plazos')?.fase).toBe(1);
  });
});
