import { contrasenaNueva, Credenciales } from './soporte';

/*
 * Cuentas de las pruebas de extremo a extremo. Los archivos se ejecutan en orden en un solo proceso
 * (fase-0 instala el despacho y crea al titular; las fases siguientes entran con él), así que este módulo
 * se carga una vez y todos comparten las mismas contraseñas, generadas al azar en cada ejecución.
 */
export const titular: Credenciales = { email: 'titular@despacho-e2e.test', contrasena: contrasenaNueva() };
export const gestor: Credenciales = { email: 'gestor@despacho-e2e.test', contrasena: contrasenaNueva() };
