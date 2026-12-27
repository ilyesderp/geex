/**
 * Índice de la ficha del cliente, en el orden del documento de requisitos (pág. 5): "estos campos quiero
 * que aparezcan siempre visibles en el lado izquierdo de la pantalla". Los apartados que se construyen en
 * fases posteriores aparecen igualmente, con su explicación.
 */
export interface SeccionFicha {
  ruta: string;
  nombre: string;
  icono: string;
  /** Fase del plan en la que se construye (si aún no está disponible). */
  fase?: number;
  descripcion: string;
}

export const SECCIONES_FICHA: SeccionFicha[] = [
  { ruta: 'general', nombre: 'General', icono: 'badge',
    descripcion: 'Datos genéricos, medios de contacto y documento de identidad.' },
  { ruta: 'vinculados', nombre: 'Contactos vinculados', icono: 'family_restroom',
    descripcion: 'Familiares que otorgan o reciben el derecho de residencia, con su parentesco.' },
  { ruta: 'notas', nombre: 'Notas', icono: 'sticky_note_2',
    descripcion: 'Anotaciones con fecha y autor.' },
  { ruta: 'tareas', nombre: 'Tareas', icono: 'task_alt', fase: 3,
    descripcion: 'Tareas no estandarizadas del cliente, asignadas entre los usuarios del despacho.' },
  { ruta: 'avisos', nombre: 'Avisos', icono: 'notifications', fase: 6,
    descripcion: 'Avisos estandarizados al cliente por SMS o por la app, con constancia de lectura.' },
  { ruta: 'documentos', nombre: 'Documentos', icono: 'description', fase: 2,
    descripcion: 'Archivos clasificados por carpetas: comunicaciones, correos, documentación, facturas y LOPD.' },
  { ruta: 'expedientes', nombre: 'Expedientes', icono: 'folder_open', fase: 2,
    descripcion: 'Expedientes del cliente, abiertos o cerrados, y alta de un expediente con sus datos.' },
  { ruta: 'facturacion', nombre: 'Facturación', icono: 'euro', fase: 5,
    descripcion: 'Provisiones de fondos, suplidos y honorarios del cliente, con o sin expediente.' },
  { ruta: 'residencia', nombre: 'Residencia', icono: 'home_work',
    descripcion: 'Tarjeta actual, caducidad, renovaciones e histórico de residencias.' },
  { ruta: 'nacionalidad', nombre: 'Nacionalidad', icono: 'flag',
    descripcion: 'Supuesto aplicable y fecha a partir de la que puede pedir la nacionalidad española.' },
  { ruta: 'mail', nombre: 'Mail', icono: 'mail', fase: 6,
    descripcion: 'Correos enviados desde el programa, en español y en el idioma del cliente.' },
  { ruta: 'chat', nombre: 'Chat', icono: 'chat', fase: 7,
    descripcion: 'Chat privado con el cliente desde su app, registrado en la ficha.' },
  { ruta: 'difusion', nombre: 'Difusión', icono: 'campaign', fase: 6,
    descripcion: 'Comunicaciones masivas a los clientes que lo han consentido.' },
  { ruta: 'firma', nombre: 'Firma', icono: 'signature', fase: 6,
    descripcion: 'Firma en remoto de mandatos, hojas de encargo y documentos.' },
  { ruta: 'lopd', nombre: 'LOPD', icono: 'verified_user',
    descripcion: 'Consentimientos de protección de datos con su historial y el impreso firmado.' },
  { ruta: 'otros', nombre: 'Otros datos', icono: 'more_horiz',
    descripcion: 'Notas libres y campos propios del despacho.' },
];
