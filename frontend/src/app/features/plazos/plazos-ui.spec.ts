import { claseEstado, fechaCorta, siguientePaso, textoDias } from './plazos-ui';

describe('textos de plazos', () => {
  it('formatea fechas sin zonas horarias', () => {
    expect(fechaCorta('2027-01-26')).toBe('26/01/2027');
    expect(fechaCorta(null)).toBe('');
  });

  it('explica el siguiente paso de cada estado', () => {
    expect(siguientePaso({ estado: 'PROXIMA', dias: 26 })).toBe('Aviso al cliente dentro de 26 días');
    expect(siguientePaso({ estado: 'AVISAR', dias: 1 })).toBe('Avisa al cliente: podrá presentarla dentro de 1 día');
    expect(siguientePaso({ estado: 'FUERA_DE_PLAZO', dias: -3 })).toBe('Fuera de plazo desde hace 3 días');
    expect(siguientePaso({ estado: 'PRESENTADA', presentadaEl: '2027-02-10' }))
      .toBe('Renovación presentada el 10/02/2027');
    expect(siguientePaso({ estado: 'PUEDE_SOLICITARLA' }, true)).toBe('Ya puede solicitar la nacionalidad');
  });

  it('lo vencido se ve en rojo y lo hecho en verde', () => {
    expect(claseEstado('FUERA_DE_PLAZO')).toBe('geex-etiqueta--peligro');
    expect(claseEstado('PRESENTADA')).toBe('geex-etiqueta--exito');
    expect(claseEstado('PROXIMA')).toBe('');
  });

  it('días como texto corto', () => {
    expect(textoDias(0)).toBe('hoy');
    expect(textoDias(-1)).toBe('hace 1 día');
    expect(textoDias(null)).toBe('');
  });
});
