import { expect, test } from '@playwright/test';
import { titular } from './cuentas';
import { iniciarSesion, sinDesbordamientoHorizontal } from './soporte';

/*
 * Recorridos clave de la fase 1. Parten del despacho que instala fase-0 (mismo titular).
 * Paso 1: campos personalizados y vistas guardadas de los listados.
 */
test.describe.configure({ mode: 'serial', retries: 0 });

test('campos personalizados: el titular crea una lista de opciones y la desactiva', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/configuracion/campos');
  await page.getByRole('button', { name: 'Nuevo campo' }).click();
  const dialogo = page.getByRole('dialog');
  await expect(dialogo.getByLabel('Nombre del campo')).toBeFocused();

  // Sin opciones no se puede guardar una lista: se explica qué falta
  await dialogo.getByLabel('Nombre del campo').fill('Idioma preferido');
  await dialogo.getByRole('combobox', { name: 'Tipo de dato' }).click();
  await page.getByRole('option', { name: /Lista de opciones/ }).click();
  await dialogo.getByRole('button', { name: 'Guardar' }).click();
  await expect(dialogo.getByText('Escribe al menos una opción')).toBeVisible();

  await dialogo.getByLabel('Opciones').fill('Árabe\nInglés\n\nUcraniano');
  await expect(dialogo.getByText('3 de 30')).toBeVisible();
  await dialogo.getByRole('button', { name: 'Guardar' }).click();
  await expect(dialogo).toBeHidden();

  const campo = page.getByRole('listitem').filter({ hasText: 'Idioma preferido' });
  await expect(campo).toContainText('Árabe, Inglés, Ucraniano');

  // Desactivar: deja de aparecer en las fichas, pero sigue en la configuración
  await campo.getByRole('switch', { name: 'Activo: Idioma preferido' }).click();
  await expect(campo).toContainText('Desactivado');
  await page.reload();
  await expect(page.getByRole('listitem').filter({ hasText: 'Idioma preferido' })).toContainText('Desactivado');
});

test('vistas guardadas: filtrar usuarios, guardar la vista y que se abra por defecto', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/configuracion/usuarios');
  const tabla = page.getByRole('table', { name: 'Usuarios del despacho' });
  await expect(tabla.getByRole('row', { name: new RegExp(titular.email) })).toBeVisible();

  await page.getByRole('button', { name: 'Filtros' }).click();
  await page.getByRole('combobox', { name: 'Rol' }).click();
  await page.getByRole('option', { name: 'Titular / Administrador' }).click();
  await page.keyboard.press('Escape');
  await page.getByRole('button', { name: 'Aplicar' }).click();

  await expect(page.getByRole('group', { name: 'Filtros aplicados' })).toContainText('Rol: Titular / Administrador');
  await expect(tabla.getByRole('row', { name: new RegExp(titular.email) })).toBeVisible();
  await expect(tabla.getByRole('row', { name: /gestor@despacho-e2e\.test/ })).toHaveCount(0);

  await page.getByRole('button', { name: /^Vistas guardadas/ }).click();
  await page.getByRole('menuitem', { name: /Guardar como vista nueva/ }).click();
  const dialogo = page.getByRole('dialog');
  await expect(dialogo.getByLabel('Nombre de la vista')).toBeFocused();
  await dialogo.getByLabel('Nombre de la vista').fill('Solo titulares');
  await dialogo.getByRole('checkbox', { name: /Abrir siempre el listado/ }).check();
  await dialogo.getByRole('button', { name: 'Guardar' }).click();
  await expect(dialogo).toBeHidden();

  // Al volver, el listado se abre con la vista predeterminada
  await page.reload();
  await expect(page.getByRole('button', { name: /Vista actual: Solo titulares/ })).toBeVisible();
  await expect(page.getByRole('group', { name: 'Filtros aplicados' })).toContainText('Rol: Titular / Administrador');

  // Quitar el filtro marca la vista como modificada; descartar los cambios la recupera
  await page.getByRole('button', { name: /Quitar el filtro Rol/ }).click();
  await expect(page.getByRole('button', { name: /con cambios sin guardar/ })).toBeVisible();
  await page.getByRole('button', { name: /^Vistas guardadas/ }).click();
  await page.getByRole('menuitem', { name: 'Descartar cambios' }).click();
  await expect(page.getByRole('group', { name: 'Filtros aplicados' })).toBeVisible();

  // Eliminarla devuelve la vista estándar la próxima vez
  await page.getByRole('button', { name: /^Vistas guardadas/ }).click();
  await page.getByRole('menuitem', { name: 'Eliminar «Solo titulares»' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Eliminar' }).click();
  await expect(page.getByText('Vista «Solo titulares» eliminada')).toBeVisible();
  await page.reload();
  await expect(page.getByRole('button', { name: /Vista actual: estándar/ })).toBeVisible();
});

test('móvil: los listados se ordenan con «Ordenar por» y nada se sale de la pantalla', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 780 });
  await iniciarSesion(page, titular);
  await page.goto('/configuracion/usuarios');
  await page.waitForLoadState('networkidle');
  await sinDesbordamientoHorizontal(page);

  const filas = page.getByRole('table', { name: 'Usuarios del despacho' }).getByRole('row');
  await page.getByRole('combobox', { name: 'Ordenar por' }).click();
  await page.getByRole('option', { name: 'Nombre' }).click();
  const primeroAscendente = await filas.first().textContent();
  await page.getByRole('button', { name: /Orden ascendente/ }).click();
  await expect(page.getByRole('button', { name: /Orden descendente/ })).toBeVisible();
  await expect(filas.first()).not.toHaveText(primeroAscendente ?? '');

  await page.goto('/configuracion/campos');
  await page.waitForLoadState('networkidle');
  await sinDesbordamientoHorizontal(page);
});

// ── Paso 2: contactos ──────────────────────────────────────────────────────

/** Una foto JPEG mínima (cabecera válida): el servidor comprueba el tipo por el contenido. */
const FOTO_JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0x00, 0x01, 0x01, 0x00, 0x00, 0x01]);

test('alta de un contacto: la ficha comprueba el DNI y pide teléfono y correo', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/');
  await page.getByRole('link', { name: /Contactos/ }).first().click();
  await expect(page.getByRole('heading', { level: 1, name: 'Contactos' })).toBeVisible();
  await page.getByRole('link', { name: 'Nuevo contacto' }).click();

  await page.getByLabel('Nombre', { exact: true }).fill('Íñigo');
  await page.getByLabel('Primer apellido').fill('García');
  await page.getByRole('combobox', { name: 'Tipo de documento' }).click();
  await page.getByRole('option', { name: 'DNI', exact: true }).click();
  await page.getByLabel('Número de documento').fill('12345678A');
  await page.getByLabel('Número de documento').blur();
  await expect(page.getByText('DNI no válido: 8 cifras y la letra correcta')).toBeVisible();
  await page.getByLabel('Número de documento').fill('12345678Z');
  await expect(page.getByText('DNI no válido')).toBeHidden();

  await page.getByRole('combobox', { name: 'Nacionalidad' }).click();
  await page.getByRole('option', { name: 'Marruecos' }).click();
  await page.getByLabel('Teléfono 1', { exact: true }).fill('600 11 22 33');

  // Sin correo no se puede crear un cliente: el campo vacío se queda y explica qué falta (no desaparece)
  await page.getByRole('button', { name: 'Crear contacto' }).click();
  await expect(page.getByText('El correo es obligatorio')).toBeVisible();
  await expect(page.getByLabel('Correo 1', { exact: true })).toBeVisible();
  await expect(page.getByText('El teléfono es obligatorio')).toBeHidden();
  // Cada error con su mensaje
  await page.getByLabel('Correo 1', { exact: true }).fill('inigo.garcia');
  await page.getByLabel('Correo 1', { exact: true }).blur();
  await expect(page.getByText('Correo no válido (p. ej. nombre@dominio.es)')).toBeVisible();
  await page.getByLabel('Teléfono 1', { exact: true }).fill('abc');
  await page.getByLabel('Teléfono 1', { exact: true }).blur();
  await expect(page.getByText('Solo cifras, espacios y el prefijo con +')).toBeVisible();
  await page.getByLabel('Teléfono 1', { exact: true }).fill('600 11 22 33');
  await page.getByLabel('Fecha de nacimiento').fill('01/01/2099');
  await page.getByLabel('Fecha de nacimiento').blur();
  await expect(page.getByText('La fecha de nacimiento no puede ser posterior a hoy')).toBeVisible();
  await page.getByLabel('Fecha de nacimiento').fill('');
  await page.getByLabel('Correo 1', { exact: true }).fill('inigo.garcia@correo.test');
  await page.getByRole('button', { name: 'Añadir dirección' }).click();
  await page.getByLabel('Dirección', { exact: true }).fill('C/ Mayor 1, 2.º B');
  await page.getByLabel('Municipio').fill('Alicante');
  await page.getByRole('button', { name: 'Crear contacto' }).click();

  await expect(page).toHaveURL(/\/contactos\/[0-9a-f-]+\/general$/);
  await expect(page.getByRole('heading', { level: 1, name: 'Íñigo García' })).toBeVisible();
  await expect(page.getByText('Código 00001')).toBeVisible();
  await expect(page.getByRole('link', { name: /LOPD pendiente/ })).toBeVisible();
});

test('ficha: documento de identidad, notas, LOPD y edición', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/contactos');
  await page.getByRole('searchbox', { name: 'Buscar en Contactos del despacho' }).fill('garcia');
  await page.getByRole('link', { name: /García, Íñigo/ }).click();

  // Anverso del documento: se sube y se ve en miniatura
  await page.locator('input[type=file]').first().setInputFiles({ name: 'tarjeta.jpg', mimeType: 'image/jpeg', buffer: FOTO_JPEG });
  await expect(page.getByText('Anverso guardado')).toBeVisible();
  await expect(page.getByRole('button', { name: /Ver el anverso: tarjeta\.jpg/ })).toBeVisible();

  // Editar y guardar con la barra de cambios
  await page.getByLabel('Segundo apellido').fill('Núñez');
  await page.getByRole('button', { name: 'Guardar cambios' }).click();
  await expect(page.getByText('Ficha guardada')).toBeVisible();
  await expect(page.getByRole('heading', { level: 1, name: 'Íñigo García Núñez' })).toBeVisible();

  // Notas con fecha y autor
  await page.getByRole('navigation', { name: 'Apartados de la ficha' }).getByRole('link', { name: 'Notas' }).click();
  await page.getByLabel('Nueva nota').fill('Trae el certificado de empadronamiento el lunes');
  await page.getByRole('button', { name: 'Añadir nota' }).click();
  await expect(page.getByText('Trae el certificado de empadronamiento el lunes')).toBeVisible();
  await expect(page.getByText('Ana Titular')).toBeVisible();

  // LOPD: al registrar el consentimiento desaparece el aviso
  await page.getByRole('link', { name: /LOPD pendiente/ }).click();
  // Cada tarjeta lleva al formulario con su consentimiento ya elegido
  await page.getByRole('button', { name: 'Registrar comunicaciones comerciales y campañas' }).click();
  await expect(page.getByRole('combobox', { name: 'Consentimiento' })).toContainText('Comunicaciones comerciales');
  await page.getByRole('button', { name: 'Registrar tratamiento de datos personales' }).click();
  await page.getByRole('button', { name: 'Registrar', exact: true }).click();
  await expect(page.getByText('Consentimiento registrado')).toBeVisible();
  await expect(page.getByRole('link', { name: /LOPD pendiente/ })).toBeHidden();
});

test('contacto vinculado: nuevo familiar con parentesco, visible desde las dos fichas', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/contactos');
  await page.getByRole('link', { name: /García Núñez, Íñigo/ }).click();
  await page.getByRole('navigation', { name: 'Apartados de la ficha' }).getByRole('link', { name: 'Contactos vinculados' }).click();
  await page.getByRole('link', { name: 'Nuevo familiar' }).click();

  await expect(page.getByRole('heading', { level: 1, name: 'Nuevo contacto vinculado' })).toBeVisible();
  await page.getByRole('combobox', { name: 'Parentesco' }).click();
  await page.getByRole('option', { name: 'Cónyuge' }).click();
  await page.getByLabel('Nombre', { exact: true }).fill('Amina');
  await page.getByLabel('Primer apellido').fill('Benali');
  // Para un familiar basta con un teléfono
  await page.getByLabel('Teléfono 1', { exact: true }).fill('611 22 33 44');
  await page.getByRole('button', { name: 'Crear y vincular' }).click();

  await expect(page.getByText(/Amina Benali creado y vinculado/)).toBeVisible();
  await expect(page.getByRole('link', { name: 'Amina Benali' })).toBeVisible();
  await expect(page.getByText(/Cónyuge/)).toBeVisible();

  await page.getByRole('link', { name: 'Amina Benali' }).click();
  await page.getByRole('navigation', { name: 'Apartados de la ficha' }).getByRole('link', { name: 'Contactos vinculados' }).click();
  await expect(page.getByRole('link', { name: 'Íñigo García Núñez' })).toBeVisible();
});

test('papelera: un contacto borrado desaparece del listado y se puede restaurar', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/contactos');
  const tabla = page.getByRole('table', { name: 'Contactos del despacho' });
  await tabla.getByRole('row', { name: /Benali, Amina/ }).getByRole('button', { name: /^Acciones de/ }).click();
  await page.getByRole('menuitem', { name: 'Enviar a la papelera' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Enviar a la papelera' }).click();
  await expect(tabla.getByRole('row', { name: /Benali, Amina/ })).toHaveCount(0);

  await page.getByRole('link', { name: 'Papelera' }).click();
  await page.getByRole('button', { name: 'Restaurar' }).click();
  await expect(page.getByText('Amina Benali vuelve a estar en Contactos')).toBeVisible();
  await page.goto('/contactos');
  await expect(tabla.getByRole('row', { name: /Benali, Amina/ })).toBeVisible();
});

test('móvil: listado de contactos y ficha caben en 360 px y el índice es un selector', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 780 });
  await iniciarSesion(page, titular);
  await page.goto('/contactos');
  await page.waitForLoadState('networkidle');
  await sinDesbordamientoHorizontal(page);
  await page.getByRole('link', { name: /García Núñez, Íñigo/ }).click();
  await page.waitForLoadState('networkidle');
  await sinDesbordamientoHorizontal(page);
  await page.getByRole('button', { name: 'Cambiar de apartado de la ficha' }).click();
  await page.getByRole('menuitem', { name: /Notas/ }).click();
  await expect(page.getByText('Trae el certificado de empadronamiento el lunes')).toBeVisible();
  await sinDesbordamientoHorizontal(page);
  await page.goto('/contactos/nuevo');
  await page.waitForLoadState('networkidle');
  await sinDesbordamientoHorizontal(page);
});

// ── Paso 3: residencia, renovaciones, nacionalidad y plazos ─────────────────

test('residencia: la caducidad calcula la renovación, que aparece en Renovaciones y se marca presentada', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/contactos');
  await page.getByRole('link', { name: /García Núñez, Íñigo/ }).click();

  // Residente en régimen comunitario
  await page.getByRole('combobox', { name: 'Residente en España' }).click();
  await page.getByRole('option', { name: 'Sí', exact: true }).click();
  await page.getByRole('combobox', { name: 'Régimen de extranjería' }).click();
  await page.getByRole('option', { name: 'Régimen Comunitario' }).click();
  await page.getByRole('button', { name: 'Guardar cambios' }).click();
  await expect(page.getByText('Ficha guardada')).toBeVisible();

  // Ejemplo del documento (pág. 22): caduca el 27/03/2027, aviso el 26/01/2027. La fecha se escribe a mano.
  await page.getByRole('navigation', { name: 'Apartados de la ficha' }).getByRole('link', { name: 'Residencia' }).click();
  await page.getByRole('combobox', { name: 'Tipo de residencia actual' }).click();
  await page.getByRole('option', { name: 'Tarjeta de familiar de ciudadano de la Unión', exact: true }).click();
  await page.getByLabel('Caducidad de la tarjeta').fill('27/03/2027');
  await page.getByLabel('Inicio de la residencia legal').fill('15/03/2022');
  await page.getByRole('button', { name: 'Guardar cambios' }).click();
  await expect(page.getByText('Residencia guardada')).toBeVisible();
  const renovacion = page.getByRole('region', { name: 'Renovación' });
  await expect(renovacion.getByText('26/01/2027')).toBeVisible();
  await expect(renovacion.getByText('27/02/2027')).toBeVisible();
  await expect(renovacion.getByText('28/06/2027')).toBeVisible();
  await expect(renovacion.getByText(/RD 240\/2007/)).toBeVisible();

  // En Renovaciones, con su estado
  await page.goto('/renovaciones');
  const fila = page.getByRole('row', { name: /García Núñez, Íñigo/ });
  await expect(fila).toBeVisible();
  await expect(fila.getByText('Próxima')).toBeVisible();

  // Renovación presentada
  await fila.getByRole('link', { name: /García Núñez, Íñigo/ }).click();
  await expect(page).toHaveURL(/\/residencia$/);
  await page.getByRole('button', { name: 'Marcar como presentada' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByText('Renovación marcada como presentada')).toBeVisible();
  await expect(page.getByRole('region', { name: 'Renovación' }).getByText('Presentada', { exact: true })).toBeVisible();

  await page.goto('/plazos');
  await expect(page.getByRole('row', { name: /García Núñez, Íñigo/ }).getByText('Presentada', { exact: true }))
    .toBeVisible();
});

test('nacionalidad: el supuesto fija la fecha desde el inicio de la residencia legal', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/contactos');
  await page.getByRole('link', { name: /García Núñez, Íñigo/ }).click();
  await page.getByRole('navigation', { name: 'Apartados de la ficha' }).getByRole('link', { name: 'Nacionalidad' }).click();
  await expect(page.getByText('15/03/2022')).toBeVisible();
  await page.getByRole('combobox', { name: 'Supuesto' }).click();
  await page.getByRole('option', { name: /Casado\/a con español\/a/ }).click();
  await page.getByRole('button', { name: 'Guardar cambios' }).click();
  await expect(page.getByText('Datos de nacionalidad guardados')).toBeVisible();
  await expect(page.getByText('Puede solicitarla desde')).toBeVisible();
  await expect(page.getByText('15/03/2023')).toBeVisible();

  await page.goto('/nacionalidades');
  await expect(page.getByRole('row', { name: /García Núñez, Íñigo/ }).getByText('Puede solicitarla', { exact: true }))
    .toBeVisible();
});

test('reglas de plazos: se ven con su fundamento y el titular puede cambiarlas y restablecerlas', async ({ page }) => {
  await iniciarSesion(page, titular);
  await page.goto('/configuracion/plazos');
  await expect(page.getByRole('heading', { level: 1, name: 'Reglas de plazos' })).toBeVisible();
  await expect(page.getByText(/RD 1155\/2024/).first()).toBeVisible();

  await page.getByRole('button', { name: 'Cambiar la regla de Régimen Comunitario' }).click();
  const dialogo = page.getByRole('dialog');
  await dialogo.getByRole('group', { name: 'Avisar al cliente antes de la caducidad' }).getByLabel('Cantidad').fill('45');
  await dialogo.getByRole('button', { name: 'Guardar y recalcular' }).click();
  await expect(page.getByText(/guardada; plazos recalculados/)).toBeVisible();
  await expect(page.getByText('Cambiada por el despacho')).toBeVisible();

  await page.getByRole('button', { name: 'Restablecer la regla de Régimen Comunitario' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Restablecer' }).click();
  await expect(page.getByText('Cambiada por el despacho')).toBeHidden();
});

test('móvil: Residencia, Renovaciones y Reglas de plazos caben en 360 px', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 780 });
  await iniciarSesion(page, titular);
  for (const ruta of ['/renovaciones', '/nacionalidades', '/plazos', '/configuracion/plazos']) {
    await page.goto(ruta);
    await page.waitForLoadState('networkidle');
    await sinDesbordamientoHorizontal(page);
  }
  await page.goto('/contactos');
  await page.getByRole('link', { name: /García Núñez, Íñigo/ }).click();
  await page.getByRole('button', { name: 'Cambiar de apartado de la ficha' }).click();
  await page.getByRole('menuitem', { name: /Residencia/ }).click();
  await expect(page.getByRole('region', { name: 'Renovación' })).toBeVisible();
  await sinDesbordamientoHorizontal(page);
});
