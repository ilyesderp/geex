import { FormArray, FormControl, FormGroup } from '@angular/forms';
import { documentoValido, errorDocumento, mediosObligatorios } from './validadores-contacto';

describe('validadores de la ficha de contacto', () => {
  it('comprueba la letra del DNI y del NIE como el servidor', () => {
    expect(errorDocumento('DNI', '12345678-z')).toBeNull();
    expect(errorDocumento('DNI', '12345678A')).toContain('DNI no válido');
    expect(errorDocumento('NIE', 'x1234567l')).toBeNull();
    expect(errorDocumento('NIE', 'X1234567A')).toContain('NIE no válido');
  });

  it('acepta el NIF de una empresa o de una persona', () => {
    expect(errorDocumento('NIF', 'B12345674')).toBeNull();
    expect(errorDocumento('NIF', 'P1234567D')).toBeNull();
    expect(errorDocumento('NIF', '12345678Z')).toBeNull();
    expect(errorDocumento('NIF', 'B12345670')).toContain('NIF no válido');
  });

  it('el pasaporte solo pide un formato razonable y sin número no hay error', () => {
    expect(errorDocumento('PASAPORTE', 'AB123456')).toBeNull();
    expect(errorDocumento('PASAPORTE', 'AB1')).toContain('Entre 5 y 20');
    expect(errorDocumento('DNI', '')).toBeNull();
    expect(errorDocumento('', '12345678Z')).toBe('Elige el tipo de documento');
  });

  it('marca el error en el campo del número', () => {
    const grupo = new FormGroup({ tipoDocumento: new FormControl('DNI'), numeroDocumento: new FormControl('12345678A') },
      { validators: documentoValido });
    expect(grupo.controls.numeroDocumento.errors?.['documento']).toContain('DNI no válido');
    grupo.controls.numeroDocumento.setValue('12345678Z');
    expect(grupo.controls.numeroDocumento.errors).toBeNull();
  });

  it('pide teléfono y correo a un cliente y uno de los dos a un vinculado', () => {
    const grupo = new FormGroup({ tipoCliente: new FormControl('PRINCIPAL'),
      telefonos: new FormArray([new FormControl('600123456')]), emails: new FormArray([]) },
    { validators: mediosObligatorios((g) => g.get('tipoCliente')?.value === 'VINCULADO') });
    expect(grupo.errors?.['medios']).toContain('teléfono y un correo');
    grupo.controls.tipoCliente.setValue('VINCULADO');
    expect(grupo.errors).toBeNull();
  });
});
