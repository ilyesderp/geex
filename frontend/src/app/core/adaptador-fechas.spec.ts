import { TestBed } from '@angular/core/testing';
import { DateAdapter, MAT_DATE_FORMATS } from '@angular/material/core';
import { AdaptadorFechasEs, FORMATOS_FECHA_ES, provideFechasEs } from './adaptador-fechas';
import { fechaIso } from './fechas';

describe('fechas escritas a mano (dd/mm/aaaa)', () => {
  let adaptador: AdaptadorFechasEs;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideFechasEs()] });
    adaptador = TestBed.inject(DateAdapter) as AdaptadorFechasEs;
  });

  const leer = (texto: string) => {
    const fecha = adaptador.parse(texto);
    return fecha && adaptador.isValid(fecha) ? fechaIso(fecha) : fecha;
  };

  it('lee día, mes y año en ese orden', () => {
    expect(leer('05/03/2027')).toBe('2027-03-05');
    expect(leer('17/03/1984')).toBe('1984-03-17');
    expect(leer('5-3-2027')).toBe('2027-03-05');
    expect(leer('5.3.2027')).toBe('2027-03-05');
    expect(leer('2027-03-05')).toBe('2027-03-05');
  });

  it('con el año en dos cifras, elige el siglo más razonable', () => {
    const siglo = Math.floor(new Date().getFullYear() / 100) * 100;
    expect(leer('01/02/03')).toBe(`${siglo + 3}-02-01`);
    expect(leer('17/03/84')).toBe(`${siglo - 100 + 84}-03-17`);
  });

  it('rechaza días que no existen y textos que no son fechas', () => {
    for (const texto of ['31/04/2027', '29/02/2027', '13/13/2027', 'mañana', '1/2']) {
      const fecha = adaptador.parse(texto);
      expect(fecha && adaptador.isValid(fecha)).toBe(false);
    }
    expect(leer('29/02/2028')).toBe('2028-02-29');
    expect(adaptador.parse('  ')).toBeNull();
  });

  it('muestra siempre dos cifras', () => {
    const formatos = TestBed.inject(MAT_DATE_FORMATS);
    expect(formatos).toBe(FORMATOS_FECHA_ES);
    expect(adaptador.format(new Date(2016, 5, 2), formatos.display.dateInput)).toBe('02/06/2016');
  });
});
