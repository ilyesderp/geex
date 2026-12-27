import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AutenticacionService, PerfilService } from '../../api/generated';
import { SesionService } from './sesion.service';

describe('SesionService: quién ve Configuración', () => {
  async function sesionCon(rol: string, permisos: string[]): Promise<SesionService> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: {} },
        { provide: PerfilService, useValue: { obtenerPerfil: () => of({ despachoActual: { rol }, permisos }) } },
      ],
    });
    const sesion = TestBed.inject(SesionService);
    await sesion.recargarPerfil();
    return sesion;
  }

  it('el personal del despacho la ve aunque no pueda modificarla', async () => {
    expect((await sesionCon('GESTOR', ['CONTACTOS_VER'])).puedeVerConfiguracion()).toBe(true);
  });

  it('un colaborador externo no la ve', async () => {
    expect((await sesionCon('COLABORADOR', ['CONTACTOS_VER', 'PLAZOS_VER'])).puedeVerConfiguracion()).toBe(false);
  });

  it('un colaborador con un permiso de administración sí la ve', async () => {
    expect((await sesionCon('COLABORADOR', ['AUDITORIA_VER'])).puedeVerConfiguracion()).toBe(true);
  });

  it('sin sesión no se ve', () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AutenticacionService, useValue: {} }, { provide: PerfilService, useValue: {} }],
    });
    expect(TestBed.inject(SesionService).puedeVerConfiguracion()).toBe(false);
  });
});
