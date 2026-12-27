import type { Page } from '@playwright/test';
import * as demo from './datos-demo';

/**
 * Sustituye el backend por respuestas fijas (datos de demostración) para que las capturas solo cambien
 * cuando cambie el diseño. `conSesion: false` simula a alguien que aún no ha iniciado sesión.
 */
export async function simularApi(page: Page, { conSesion }: { conSesion: boolean }): Promise<void> {
  await page.route('**/api/**', (ruta) => {
    const camino = new URL(ruta.request().url()).pathname;
    const json = (cuerpo: unknown) => ruta.fulfill({ json: cuerpo });
    switch (true) {
      case camino === '/api/instalacion':
        return json({ instalado: true });
      case camino === '/api/auth/refresh':
        return conSesion
          ? json({ tokenAcceso: 'token-demo', expiraEn: '2099-01-01T00:00:00Z' })
          : ruta.fulfill({ status: 401, json: { codigo: 'SESION_NO_VALIDA' } });
      case camino === '/api/yo':
        return json(demo.perfil);
      case camino === '/api/despacho':
        return json(demo.despacho);
      case camino === '/api/usuarios':
        return json(demo.usuarios);
      case camino === '/api/roles':
        return json(demo.matrizRoles);
      case camino === '/api/roles/permisos':
        return json(demo.catalogoPermisos);
      case camino === '/api/catalogos':
        return json(demo.catalogos);
      case /^\/api\/catalogos\/[A-Z_]+\/valores$/.test(camino):
        return json(demo.valoresPorTipo[camino.split('/')[3]] ?? demo.valores);
      case camino === '/api/contactos':
        return json(demo.paginaContactos);
      case camino === '/api/contactos/colaboradores':
        return json(demo.colaboradores);
      case camino === '/api/contactos/papelera':
        return json(demo.papelera);
      case camino === '/api/contactos/c-ahmed/residencia':
        return json(demo.residenciaAhmed);
      case camino === '/api/plazos/resumen':
        return json(demo.resumenPlazos);
      case camino === '/api/plazos/reglas':
        return json(demo.reglasPlazos);
      case camino === '/api/plazos': {
        const tipos = new URL(ruta.request().url()).searchParams.getAll('tipo');
        return json(tipos.length !== 1 ? demo.paginaPlazos
          : tipos[0] === 'NACIONALIDAD' ? demo.paginaNacionalidades : demo.paginaRenovaciones);
      }
      case camino === '/api/contactos/c-ahmed':
        return json(demo.fichaAhmed);
      case camino === '/api/contactos/c-ion':
        return json(demo.fichaNueva);
      case /^\/api\/contactos\/c-[a-z]+\/notas$/.test(camino):
        return json(demo.notasAhmed);
      case /^\/api\/contactos\/c-[a-z]+\/vinculos$/.test(camino):
        return json(demo.vinculosAhmed);
      case /^\/api\/contactos\/c-[a-z]+\/consentimientos$/.test(camino):
        return json(demo.consentimientosAhmed);
      case /^\/api\/contactos\/c-[a-z]+\/documento-identidad\/(ANVERSO|REVERSO)$/.test(camino):
        return ruta.fulfill({ contentType: 'image/svg+xml', body: demo.imagenTarjeta });
      case /^\/api\/calendario\/\d{4}$/.test(camino):
        return json(demo.calendario);
      case camino === '/api/campos-personalizados/CONTACTO':
        return json(demo.camposPersonalizados);
      case camino === '/api/vistas/USUARIOS':
        return json(demo.vistasUsuarios);
      case /^\/api\/vistas\/[A-Z]+$/.test(camino):
        return json([]);
      case camino === '/api/auditoria':
        return json(demo.auditoria);
      default:
        return ruta.fulfill({ status: 404, json: { codigo: 'NO_SIMULADO', detail: camino } });
    }
  });
}
