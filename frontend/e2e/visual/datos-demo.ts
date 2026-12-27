import type { CalendarioAnual } from '../../src/app/api/generated/model/calendarioAnual';
import type { CampoVista } from '../../src/app/api/generated/model/campoVista';
import type { Colaborador } from '../../src/app/api/generated/model/colaborador';
import type { ConsentimientoVista } from '../../src/app/api/generated/model/consentimientoVista';
import type { ContactoEnPapelera } from '../../src/app/api/generated/model/contactoEnPapelera';
import type { FichaContacto } from '../../src/app/api/generated/model/fichaContacto';
import type { FilaContacto } from '../../src/app/api/generated/model/filaContacto';
import type { FilaPlazo } from '../../src/app/api/generated/model/filaPlazo';
import type { PaginaPlazos } from '../../src/app/api/generated/model/paginaPlazos';
import type { PlazoVista } from '../../src/app/api/generated/model/plazoVista';
import type { ReglasVista } from '../../src/app/api/generated/model/reglasVista';
import type { ResidenciaVista } from '../../src/app/api/generated/model/residenciaVista';
import type { ResumenPlazos } from '../../src/app/api/generated/model/resumenPlazos';
import type { NotaVista } from '../../src/app/api/generated/model/notaVista';
import type { PaginaContactos } from '../../src/app/api/generated/model/paginaContactos';
import type { VinculoVista } from '../../src/app/api/generated/model/vinculoVista';
import type { DescripcionPermiso } from '../../src/app/api/generated/model/descripcionPermiso';
import type { DespachoVista } from '../../src/app/api/generated/model/despachoVista';
import type { PaginaAuditoria } from '../../src/app/api/generated/model/paginaAuditoria';
import type { Perfil } from '../../src/app/api/generated/model/perfil';
import type { PermisosDeRol } from '../../src/app/api/generated/model/permisosDeRol';
import type { ResumenCatalogo } from '../../src/app/api/generated/model/resumenCatalogo';
import type { UsuarioDespacho } from '../../src/app/api/generated/model/usuarioDespacho';
import type { ValorVista } from '../../src/app/api/generated/model/valorVista';
import type { VistaRespuesta } from '../../src/app/api/generated/model/vistaRespuesta';

/*
 * Datos de demostración fijos para las pruebas visuales. Están tipados con el cliente generado de la API:
 * si el contrato cambia, esto deja de compilar en vez de quedarse desfasado en silencio.
 * Todo es ficticio (nombres, correos, despacho).
 */

const despachoAcceso = { id: 'd-demo', nombre: 'Extranjería Martínez & Asociados', rol: 'TITULAR', rolEtiqueta: 'Titular / Administrador' } as const;

export const perfil: Perfil = {
  usuarioId: 'u-ana',
  nombre: 'Ana',
  apellidos: 'Martínez Soler',
  email: 'ana.martinez@despacho-demo.es',
  superadmin: true,
  despachoActual: despachoAcceso,
  despachos: [despachoAcceso],
  permisos: ['CONTACTOS_VER', 'CONTACTOS_EDITAR', 'CONTACTOS_BORRAR', 'CONTACTOS_EXPORTAR', 'DOCUMENTOS_VER',
    'DOCUMENTOS_EDITAR', 'DOCUMENTOS_BORRAR', 'USUARIOS_GESTIONAR', 'PERMISOS_GESTIONAR', 'CONFIGURACION_GESTIONAR',
    'AUDITORIA_VER', 'PLAZOS_VER'],
};

export const despacho: DespachoVista = {
  id: 'd-demo',
  nombre: 'Extranjería Martínez & Asociados',
  razonSocial: 'Martínez Asesores, S.L.',
  nif: 'B00000000',
  direccion: 'Calle Mayor, 1, 2.º',
  codigoPostal: '03002',
  municipio: 'Alicante',
  provincia: 'Alicante',
  comunidadAutonoma: 'COMUNITAT_VALENCIANA',
  telefono: '965 000 000',
  email: 'info@despacho-demo.es',
  web: 'https://despacho-demo.es',
  creadoEn: '2026-10-01T08:00:00Z',
  actualizadoEn: '2026-10-10T08:00:00Z',
  version: 3,
};

export const usuarios: UsuarioDespacho[] = [
  { id: 'u-ana', nombre: 'Ana', apellidos: 'Martínez Soler', email: 'ana.martinez@despacho-demo.es', esUstedMismo: true,
    estado: 'ACTIVO', rol: 'TITULAR', rolEtiqueta: 'Titular / Administrador', ultimoAcceso: '2026-10-16T07:45:00Z' },
  { id: 'u-carmen', nombre: 'Carmen', apellidos: 'Ruiz Pérez', email: 'carmen.ruiz@despacho-demo.es', esUstedMismo: false,
    estado: 'ACTIVO', rol: 'ABOGADO', rolEtiqueta: 'Abogado / Revisor', ultimoAcceso: '2026-10-15T16:20:00Z' },
  { id: 'u-javier', nombre: 'Javier', apellidos: 'López Fernández de la Torre', email: 'javier.lopez@despacho-demo.es',
    esUstedMismo: false, estado: 'PENDIENTE_ACTIVACION', rol: 'ADMINISTRATIVO', rolEtiqueta: 'Administrativo / Recepción',
    ultimoAcceso: undefined as unknown as string },
  { id: 'u-luis', nombre: 'Luis', apellidos: 'Martín Soler', email: 'luis.martin@despacho-demo.es', esUstedMismo: false,
    estado: 'DESACTIVADO', rol: 'GESTOR', rolEtiqueta: 'Gestor / Tramitador', ultimoAcceso: '2026-09-30T09:10:00Z' },
];

export const catalogoPermisos: DescripcionPermiso[] = [
  { permiso: 'CONTACTOS_VER', grupo: 'Contactos', descripcion: 'Ver contactos' },
  { permiso: 'CONTACTOS_EDITAR', grupo: 'Contactos', descripcion: 'Crear y editar contactos' },
  { permiso: 'EXPEDIENTES_VER', grupo: 'Expedientes', descripcion: 'Ver expedientes' },
  { permiso: 'EXPEDIENTES_REVISAR', grupo: 'Expedientes', descripcion: 'Revisar expedientes antes de presentar' },
  { permiso: 'USUARIOS_GESTIONAR', grupo: 'Administración', descripcion: 'Gestionar usuarios' },
  { permiso: 'AUDITORIA_VER', grupo: 'Administración', descripcion: 'Ver el registro de auditoría' },
];

const todos = catalogoPermisos.map((p) => p.permiso);
export const matrizRoles: PermisosDeRol[] = [
  { rol: 'TITULAR', etiqueta: 'Titular / Administrador', descripcion: 'Acceso total', editable: false, permisos: todos },
  { rol: 'ABOGADO', etiqueta: 'Abogado / Revisor', descripcion: 'Revisa antes de presentar', editable: true,
    permisos: ['CONTACTOS_VER', 'CONTACTOS_EDITAR', 'EXPEDIENTES_VER', 'EXPEDIENTES_REVISAR'] },
  { rol: 'GESTOR', etiqueta: 'Gestor / Tramitador', descripcion: 'Tramita expedientes', editable: true,
    permisos: ['CONTACTOS_VER', 'CONTACTOS_EDITAR', 'EXPEDIENTES_VER'] },
  { rol: 'ADMINISTRATIVO', etiqueta: 'Administrativo / Recepción', descripcion: 'Atención y agenda', editable: true,
    permisos: ['CONTACTOS_VER'] },
  { rol: 'FACTURACION', etiqueta: 'Facturación', descripcion: 'Facturas y cobros', editable: true, permisos: [] },
  { rol: 'COLABORADOR', etiqueta: 'Colaborador externo', descripcion: 'Solo sus clientes', editable: true, permisos: [] },
];

export const catalogos: ResumenCatalogo[] = [
  { tipo: 'TIPO_PERSONA', nombre: 'Tipo de persona', grupo: 'Contactos', descripcion: 'Si el contacto es una persona o una empresa.', valores: 2, activos: 2 },
  { tipo: 'GENERO', nombre: 'Género', grupo: 'Contactos', descripcion: 'Opciones del campo Género en la ficha del contacto.', valores: 2, activos: 2 },
  { tipo: 'TIPO_EXPEDIENTE', nombre: 'Tipo de expediente', grupo: 'Expedientes', descripcion: 'Área a la que pertenece cada expediente.', valores: 3, activos: 3 },
];

export const valores: ValorVista[] = [
  { id: 'v1', codigo: 'FISICA', etiqueta: 'Física', orden: 1, activo: true, sistema: true },
  { id: 'v2', codigo: 'JURIDICA', etiqueta: 'Jurídica', orden: 2, activo: true, sistema: true },
  { id: 'v3', codigo: 'AUTONOMO', etiqueta: 'Autónomo', orden: 3, activo: false, sistema: false },
];

export const calendario: CalendarioAnual = {
  anio: 2026,
  comunidadAutonoma: 'COMUNITAT_VALENCIANA',
  nombreComunidad: 'Comunitat Valenciana',
  puedeEditarGlobales: true,
  dias: [
    { id: 'f1', fecha: '2026-01-01', ambito: 'NACIONAL', ambitoEtiqueta: 'Nacional', comunidad: undefined as unknown as CalendarioAnual['comunidadAutonoma'], descripcion: 'Año Nuevo', provisional: false, editable: true },
    { id: 'f2', fecha: '2026-03-19', ambito: 'AUTONOMICO', ambitoEtiqueta: 'Autonómico', comunidad: 'COMUNITAT_VALENCIANA', descripcion: 'San José', provisional: false, editable: true },
    { id: 'f3', fecha: '2026-04-16', ambito: 'LOCAL', ambitoEtiqueta: 'Local', comunidad: undefined as unknown as CalendarioAnual['comunidadAutonoma'], descripcion: 'Santa Faz', provisional: false, editable: true },
    { id: 'f4', fecha: '2026-06-23', ambito: 'LOCAL', ambitoEtiqueta: 'Local', comunidad: undefined as unknown as CalendarioAnual['comunidadAutonoma'], descripcion: 'Hogueras de San Juan', provisional: false, editable: true },
    { id: 'f5', fecha: '2026-10-09', ambito: 'AUTONOMICO', ambitoEtiqueta: 'Autonómico', comunidad: 'COMUNITAT_VALENCIANA', descripcion: 'Día de la Comunitat Valenciana', provisional: false, editable: true },
    { id: 'f6', fecha: '2026-12-25', ambito: 'NACIONAL', ambitoEtiqueta: 'Nacional', comunidad: undefined as unknown as CalendarioAnual['comunidadAutonoma'], descripcion: 'Natividad del Señor', provisional: false, editable: true },
  ],
};

export const auditoria: PaginaAuditoria = {
  pagina: 0,
  tamano: 25,
  total: 4,
  entradas: [
    { ocurridoEn: '2026-10-16T07:45:00Z', actor: 'Ana Martínez Soler', accion: 'SESION_INICIADA', descripcion: 'Inicio de sesión', entidadTipo: 'USUARIO', entidadId: 'u-ana' },
    { ocurridoEn: '2026-10-15T16:21:00Z', actor: 'Ana Martínez Soler', accion: 'USUARIO_INVITADO', descripcion: 'Invitado javier.lopez@despacho-demo.es con el rol Administrativo / Recepción', entidadTipo: 'USUARIO', entidadId: 'u-javier' },
    { ocurridoEn: '2026-10-14T11:02:00Z', actor: 'Ana Martínez Soler', accion: 'CALENDARIO_MODIFICADO', descripcion: 'Añadido festivo local 23/06/2026 (Hogueras de San Juan)', entidadTipo: 'DIA_INHABIL', entidadId: 'f4' },
    { ocurridoEn: '2026-10-01T08:00:00Z', actor: 'Sistema', accion: 'DESPACHO_CREADO', descripcion: 'Despacho creado: Extranjería Martínez & Asociados', entidadTipo: 'DESPACHO', entidadId: 'd-demo' },
  ],
};

export const camposPersonalizados: CampoVista[] = [
  { id: 'c-nss', clave: 'n_seguridad_social', etiqueta: 'Nº de la Seguridad Social', tipo: 'TEXTO',
    tipoEtiqueta: 'Texto', opciones: [], orden: 1, activo: true, version: 0 },
  { id: 'c-idioma', clave: 'idioma_preferido', etiqueta: 'Idioma preferido para las comunicaciones', tipo: 'LISTA',
    tipoEtiqueta: 'Lista de opciones', opciones: ['Español', 'Árabe', 'Inglés', 'Francés', 'Ruso', 'Ucraniano'],
    orden: 2, activo: true, version: 1 },
  { id: 'c-entrada', clave: 'fecha_entrada_espana', etiqueta: 'Fecha de entrada en España', tipo: 'FECHA',
    tipoEtiqueta: 'Fecha', opciones: [], orden: 3, activo: true, version: 0 },
  { id: 'c-carta', clave: 'carta_invitacion', etiqueta: 'Carta de invitación', tipo: 'SI_NO',
    tipoEtiqueta: 'Sí / No', opciones: [], orden: 4, activo: false, version: 2 },
];

export const vistasUsuarios: VistaRespuesta[] = [
  { id: 'v-pendientes', nombre: 'Invitaciones pendientes', predeterminada: false,
    configuracion: { busqueda: '', columnas: ['nombre', 'rol', 'estado'], filtros: { estado: ['PENDIENTE_ACTIVACION'] },
      orden: [{ campo: 'nombre', direccion: 'ASC' }] } },
];

// ── Fase 1 · paso 2: contactos (todo ficticio) ─────────────────────────────

/** Los generadores tipan los campos opcionales como obligatorios: la API devuelve null cuando no hay dato. */
const nulo = null as unknown as never;

function valor(codigo: string, etiqueta: string, orden: number, activo = true): ValorVista {
  return { id: `v-${codigo}`, codigo, etiqueta, orden, activo, sistema: true };
}

/** Listas desplegables que usan las fichas de contacto; el resto de pantallas usa `valores`. */
export const valoresPorTipo: Record<string, ValorVista[]> = {
  TIPO_CLIENTE: [valor('PRINCIPAL', 'Principal', 1), valor('VINCULADO', 'Vinculado', 2), valor('REFERIDO', 'Referido', 3)],
  GENERO: [valor('MASCULINO', 'Masculino', 1), valor('FEMENINO', 'Femenino', 2)],
  TIPO_DOCUMENTO_IDENTIDAD: [valor('DNI', 'DNI', 1), valor('NIE', 'NIE', 2), valor('PASAPORTE', 'Pasaporte', 3),
    valor('NIF', 'NIF (empresas)', 4)],
  REGIMEN: [valor('COMUNITARIO', 'Régimen Comunitario', 1), valor('GENERAL', 'Régimen General', 2),
    valor('INVERSORES', 'Régimen Inversores', 3), valor('PROTECCION_INTERNACIONAL', 'Protección Internacional', 4),
    valor('OTROS', 'Otros', 5)],
  NACIONALIDAD: [valor('COL', 'Colombia', 1), valor('MAR', 'Marruecos', 2), valor('ROU', 'Rumanía', 3),
    valor('UKR', 'Ucrania', 4), valor('VEN', 'Venezuela', 5)],
  ESTADO_CIVIL: [valor('SOLTERO_A', 'Soltero/a', 1), valor('CASADO_A', 'Casado/a', 2), valor('DIVORCIADO_A', 'Divorciado/a', 3)],
  PARENTESCO: [valor('CONYUGE', 'Cónyuge', 1), valor('HIJO_A_MENOR_DE_18_ANOS', 'Hijo/a menor de 18 años', 2),
    valor('ASCENDIENTE_MAYOR_DE_65_ANOS', 'Ascendiente mayor de 65 años', 3), valor('OTROS_FAMILIARES', 'Otros familiares', 4)],
  TIPO_DIRECCION: [valor('EMPADRONAMIENTO', 'Empadronamiento', 1), valor('NOTIFICACION', 'Notificación', 2), valor('OTRA', 'Otra', 3)],
  TIPO_RESIDENCIA: [valor('CUENTA_AJENA', 'Residencia temporal y trabajo por cuenta ajena', 1),
    valor('REAGRUPACION_FAMILIAR', 'Reagrupación familiar', 2), valor('ARRAIGO_SOCIAL', 'Arraigo social', 3),
    valor('LARGA_DURACION', 'Larga duración', 4), valor('FAMILIAR_UE', 'Tarjeta de familiar de ciudadano de la Unión', 5),
    valor('FAMILIAR_UE_PERMANENTE', 'Tarjeta de residencia permanente de familiar de ciudadano de la Unión', 6),
    valor('PROTECCION_INTERNACIONAL', 'Protección internacional', 7)],
  SUPUESTO_NACIONALIDAD: [valor('GENERAL_10', 'Caso general (10 años)', 1), valor('REFUGIADO_5', 'Refugiado (5 años)', 2),
    valor('IBEROAMERICA_2', 'Iberoamérica, Andorra, Filipinas, Guinea Ecuatorial, Portugal o sefardí (2 años)', 3),
    valor('MATRIMONIO_1', 'Casado/a con español/a (1 año)', 4)],
};

function fila(id: string, codigo: string, nombre: string, apellido1: string, apellido2: string | null, extra: Partial<FilaContacto>): FilaContacto {
  return {
    id, codigo, fechaAlta: '2026-09-14', tipoPersona: 'FISICA', tipoCliente: 'PRINCIPAL', nombre, apellido1,
    apellido2: apellido2 ?? nulo, nombreCompleto: [nombre, apellido1, apellido2].filter(Boolean).join(' '),
    tipoDocumento: 'NIE', numeroDocumento: 'X0000000T', telefono1: '600 000 000', telefono2: nulo, email: `${nombre.toLowerCase()}@correo.es`,
    nacionalidad: 'MAR', regimen: 'GENERAL', residente: true, colaboradorId: nulo, campos: {}, tipoResidencia: nulo,
    caducidadTarjeta: nulo, siguienteTipoResidencia: nulo, estadoRenovacion: nulo, estadoRenovacionEtiqueta: nulo,
    nacionalidadDesde: nulo, ...extra,
  };
}

export const filasContactos: FilaContacto[] = [
  fila('c-ahmed', '00001', 'Ahmed', 'Benali', 'Idrissi', { numeroDocumento: 'X1234567L', telefono1: '611 22 33 44', email: 'ahmed.benali@correo.es', fechaAlta: '2026-01-12' }),
  fila('c-fatima', '00002', 'Fatima', 'Benali', 'Idrissi', { tipoCliente: 'VINCULADO', numeroDocumento: 'Y2345678X', telefono1: '611 22 33 45', email: nulo, fechaAlta: '2026-01-12' }),
  fila('c-lucia', '00003', 'Lucía', 'Gómez', 'Pardo', { nacionalidad: 'COL', regimen: 'COMUNITARIO', tipoDocumento: 'DNI', numeroDocumento: '12345678Z', telefono1: '622 33 44 55', fechaAlta: '2026-02-03' }),
  fila('c-ion', '00004', 'Ion', 'Popescu', null, { nacionalidad: 'ROU', regimen: 'COMUNITARIO', telefono1: '633 44 55 66', residente: false, fechaAlta: '2026-03-21', campos: { idioma_preferido: 'Inglés' } }),
  fila('c-olena', '00005', 'Olena', 'Shevchenko', 'Marín', { nacionalidad: 'UKR', regimen: 'PROTECCION_INTERNACIONAL', telefono1: '644 55 66 77', fechaAlta: '2026-04-08' }),
  fila('c-construcciones', '00006', 'Construcciones Mediterráneo S.L.', 'x', null, { tipoPersona: 'JURIDICA', tipoDocumento: 'NIF', numeroDocumento: 'B12345674', nacionalidad: nulo, regimen: nulo, nombreCompleto: 'Construcciones Mediterráneo S.L.', apellido1: nulo, telefono1: '965 00 11 22', email: 'info@mediterraneo.es', fechaAlta: '2026-05-30' }),
];

export const paginaContactos: PaginaContactos = { filas: filasContactos, total: filasContactos.length };

export const colaboradores: Colaborador[] = [
  { id: 'u-gestoria', nombre: 'Gestoría Levante', activo: true },
  { id: 'u-asesoria', nombre: 'Asesoría Costa Blanca', activo: false },
];

const subido = '2026-09-14T10:00:00Z';

export const fichaAhmed: FichaContacto = {
  id: 'c-ahmed', codigo: '00001', fechaAlta: '2026-01-12', tipoPersona: 'FISICA', tipoCliente: 'PRINCIPAL', residente: true,
  genero: 'MASCULINO', nombre: 'Ahmed', apellido1: 'Benali', apellido2: 'Idrissi', nombreCompleto: 'Ahmed Benali Idrissi',
  tipoDocumento: 'NIE', numeroDocumento: 'X1234567L', regimen: 'GENERAL', nacionalidad: 'MAR', fechaNacimiento: '1984-03-17',
  lugarNacimiento: 'Nador (Marruecos)', nombrePadre: 'Mohamed Benali', nombreMadre: 'Khadija Idrissi', estadoCivil: 'CASADO_A',
  colaborador: { id: 'u-gestoria', nombre: 'Gestoría Levante', activo: true }, numeroHijos: 2, hijosMenoresNacidosEspana: true,
  telefonos: [{ numero: '611 22 33 44', observaciones: 'Habla español' }, { numero: '966 12 34 56', observaciones: 'Del trabajo de su esposa' }],
  emails: [{ direccion: 'ahmed.benali@correo.es', observaciones: nulo }],
  direcciones: [
    { tipo: 'EMPADRONAMIENTO', via: 'C/ Mayor 14, 2.º B', codigoPostal: '03001', municipio: 'Alicante', provincia: 'Alicante', pais: 'España', observaciones: nulo },
    { tipo: 'NOTIFICACION', via: 'Avda. de la Constitución 8, 1.º', codigoPostal: '03003', municipio: 'Alicante', provincia: 'Alicante', pais: nulo, observaciones: 'Oficina de su empleador' },
  ],
  otrosDatos: 'Trabaja en hostelería. Prefiere que se le llame por las tardes, a partir de las 17:00.',
  campos: { n_seguridad_social: '03 1234567 89', idioma_preferido: 'Árabe', fecha_entrada_espana: '2016-06-02' },
  documentoAnverso: { nombre: 'tarjeta-anverso.png', tipo: 'image/svg+xml', tamano: 482_113, subidoEn: subido }, documentoReverso: nulo,
  lopd: { tratamientoDatos: true, comunicacionesComerciales: false, pendiente: false },
  creadoEn: '2026-01-12T09:30:00Z', actualizadoEn: '2026-09-14T10:00:00Z', version: 3, enPapelera: false,
};

export const fichaNueva: FichaContacto = {
  ...fichaAhmed, id: 'c-ion', codigo: '00004', nombre: 'Ion', apellido1: 'Popescu', apellido2: nulo, nombreCompleto: 'Ion Popescu',
  genero: nulo, tipoDocumento: nulo, numeroDocumento: nulo, regimen: 'COMUNITARIO', nacionalidad: 'ROU', documentoAnverso: nulo,
  colaborador: nulo, otrosDatos: nulo, campos: {}, lopd: { tratamientoDatos: nulo, comunicacionesComerciales: nulo, pendiente: true },
};

export const notasAhmed: NotaVista[] = [
  { id: 'n1', texto: 'Trae el certificado de empadronamiento el lunes a primera hora. Falta la nota simple de la vivienda.', autorId: 'u-ana', autor: 'Ana Martínez Soler', creadaEn: '2026-10-14T08:45:00Z', puedeBorrar: true },
  { id: 'n2', texto: 'Llamó su esposa para preguntar por la renovación.', autorId: 'u-carmen', autor: 'Carmen Ruiz Pérez', creadaEn: '2026-09-30T16:20:00Z', puedeBorrar: false },
];

export const vinculosAhmed: VinculoVista[] = [
  { id: 'vi1', contactoId: 'c-fatima', codigo: '00002', nombreCompleto: 'Fatima Benali Idrissi', tipoCliente: 'VINCULADO', parentesco: 'CONYUGE', detalle: nulo, esPrincipal: true, creadoEn: '2026-01-12T09:40:00Z' },
  { id: 'vi2', contactoId: 'c-yasmin', codigo: '00007', nombreCompleto: 'Yasmin Benali Benali', tipoCliente: 'VINCULADO', parentesco: 'OTROS_FAMILIARES', detalle: 'sobrina', esPrincipal: true, creadoEn: '2026-03-02T11:00:00Z' },
];

export const consentimientosAhmed: ConsentimientoVista[] = [
  { id: 'k2', tipo: 'COMUNICACIONES_COMERCIALES', tipoEtiqueta: 'Comunicaciones comerciales y campañas', otorgado: false, fecha: '2026-06-01', documento: nulo, registradoPor: 'Ana Martínez Soler', registradoEn: '2026-06-01T09:00:00Z' },
  { id: 'k1', tipo: 'TRATAMIENTO_DATOS', tipoEtiqueta: 'Tratamiento de datos personales', otorgado: true, fecha: '2026-01-12', documento: { nombre: 'lopd-firmada.pdf', tipo: 'application/pdf', tamano: 120_400, subidoEn: '2026-01-12T09:35:00Z' }, registradoPor: 'Ana Martínez Soler', registradoEn: '2026-01-12T09:35:00Z' },
];

export const papelera: ContactoEnPapelera[] = [
  { id: 'c-antiguo', codigo: '00009', nombreCompleto: 'Mario Sánchez Vidal', tipoCliente: 'PRINCIPAL', borradoEn: '2026-10-10T12:30:00Z', borradoPor: 'Carmen Ruiz Pérez' },
];

/** Imagen ficticia de una tarjeta (sin datos reales) para las miniaturas del documento de identidad. */
export const imagenTarjeta = `<svg xmlns="http://www.w3.org/2000/svg" width="856" height="540" viewBox="0 0 856 540">
<rect width="856" height="540" rx="28" fill="#dbe7f5"/><rect x="40" y="40" width="776" height="90" rx="12" fill="#1f5fae" opacity=".85"/>
<rect x="40" y="170" width="220" height="280" rx="12" fill="#9fb6d4"/><rect x="300" y="190" width="420" height="28" rx="8" fill="#7f9bc2"/>
<rect x="300" y="250" width="320" height="28" rx="8" fill="#7f9bc2"/><rect x="300" y="310" width="380" height="28" rx="8" fill="#7f9bc2"/>
<rect x="300" y="370" width="260" height="28" rx="8" fill="#7f9bc2"/></svg>`;

// ── Paso 3: residencia, nacionalidad y plazos ───────────────────────────────

const RD_1155 = 'RD 1155/2024: se solicita durante los dos meses previos a la caducidad o dentro de los tres meses '
  + 'posteriores, sin perjuicio de la sanción (arts. 64.1, 71.1 y 80.1, entre otros). Si el último día es inhábil, '
  + 'pasa al primer hábil siguiente (art. 30.5 Ley 39/2015).';
const CC_22 = 'Código Civil, art. 22.1. Residencia legal, continuada e inmediatamente anterior a la petición (art. 22.3), '
  + 'contada de fecha a fecha (art. 5.1).';

function plazo(id: string, contactoId: string, codigo: number, nombre: string, extra: Partial<FilaPlazo>): FilaPlazo {
  return {
    id, contactoId, tipo: 'RENOVACION_RESIDENCIA', codigo, nombre, documento: 'X0000000T', claveRegla: 'GENERAL',
    tipoResidencia: 'CUENTA_AJENA', siguienteTipo: 'LARGA_DURACION', fechaBase: '2026-12-10', aviso: '2026-09-11',
    apertura: '2026-10-10', vencimiento: '2026-12-10', limiteSinProrroga: '2027-03-10', limite: '2027-03-10',
    presentadaEl: nulo, calendarioConfirmado: false, estado: 'EN_PLAZO', estadoEtiqueta: 'En plazo',
    siguienteHito: '2026-12-10', dias: 55, fundamento: RD_1155, ...extra,
  };
}

export const plazosRenovacion: FilaPlazo[] = [
  plazo('p-olena', 'c-olena', 5, 'Shevchenko Marín, Olena', { claveRegla: 'PROTECCION_INTERNACIONAL',
    tipoResidencia: 'PROTECCION_INTERNACIONAL', siguienteTipo: nulo, fechaBase: '2026-09-30', vencimiento: '2026-09-30',
    aviso: '2026-07-02', apertura: nulo, limite: '2026-09-30', limiteSinProrroga: '2026-09-30', estado: 'FUERA_DE_PLAZO',
    estadoEtiqueta: 'Fuera de plazo', siguienteHito: '2026-09-30', dias: -16, calendarioConfirmado: true }),
  plazo('p-ahmed', 'c-ahmed', 1, 'Benali Idrissi, Ahmed', { fechaBase: '2026-08-20', vencimiento: '2026-08-20',
    aviso: '2026-05-22', apertura: '2026-06-20', limiteSinProrroga: '2026-11-20', limite: '2026-11-20',
    estado: 'CADUCADA_CON_SANCION', estadoEtiqueta: 'Caducada: plazo con sanción', siguienteHito: '2026-11-20', dias: 35,
    calendarioConfirmado: true }),
  plazo('p-fatima', 'c-fatima', 2, 'Benali Idrissi, Fatima', { claveRegla: 'GENERAL', tipoResidencia: 'REAGRUPACION_FAMILIAR' }),
  plazo('p-lucia', 'c-lucia', 3, 'Gómez Pardo, Lucía', { claveRegla: 'COMUNITARIO', tipoResidencia: 'FAMILIAR_UE',
    siguienteTipo: 'FAMILIAR_UE_PERMANENTE', fechaBase: '2027-03-27', vencimiento: '2027-03-27', aviso: '2027-01-26',
    apertura: '2027-02-27', limiteSinProrroga: '2027-06-27', limite: '2027-06-28', estado: 'PROXIMA', estadoEtiqueta: 'Próxima',
    siguienteHito: '2027-01-26', dias: 102, fundamento: 'RD 240/2007, art. 11.1: durante el mes anterior a la caducidad de la '
      + 'tarjeta o dentro de los tres meses posteriores, sin perjuicio de la sanción.' }),
  plazo('p-karim', 'c-karim', 7, 'El Amrani, Karim', { fechaBase: '2027-01-05', vencimiento: '2027-01-05',
    aviso: '2026-10-07', apertura: '2026-11-05', limiteSinProrroga: '2027-04-05', limite: '2027-04-05', estado: 'AVISAR',
    estadoEtiqueta: 'Avisar al cliente', siguienteHito: '2026-11-05', dias: 20 }),
  plazo('p-sara', 'c-sara', 8, 'Ruiz Ortega, Sara', { estado: 'PRESENTADA', estadoEtiqueta: 'Presentada', presentadaEl: '2026-10-14',
    siguienteHito: nulo, dias: nulo }),
];

export const plazosNacionalidad: FilaPlazo[] = [
  plazo('n-ahmed', 'c-ahmed', 1, 'Benali Idrissi, Ahmed', { tipo: 'NACIONALIDAD', claveRegla: 'GENERAL_10', tipoResidencia: nulo,
    siguienteTipo: nulo, fechaBase: '2016-02-29', aviso: '2025-11-28', apertura: nulo, vencimiento: '2026-02-28',
    limite: nulo, limiteSinProrroga: nulo, estado: 'PUEDE_SOLICITARLA', estadoEtiqueta: 'Puede solicitarla',
    siguienteHito: nulo, dias: nulo, calendarioConfirmado: true, fundamento: CC_22 }),
  plazo('n-lucia', 'c-lucia', 3, 'Gómez Pardo, Lucía', { tipo: 'NACIONALIDAD', claveRegla: 'IBEROAMERICA_2', tipoResidencia: nulo,
    siguienteTipo: nulo, fechaBase: '2025-03-28', aviso: '2026-12-28', apertura: nulo, vencimiento: '2027-03-28', limite: nulo,
    limiteSinProrroga: nulo, estado: 'PROXIMA', estadoEtiqueta: 'Próxima', siguienteHito: '2026-12-28', dias: 73,
    calendarioConfirmado: true, fundamento: CC_22 }),
];

export const paginaRenovaciones: PaginaPlazos = { filas: plazosRenovacion, total: plazosRenovacion.length };
export const paginaNacionalidades: PaginaPlazos = { filas: plazosNacionalidad, total: plazosNacionalidad.length };
export const paginaPlazos: PaginaPlazos = {
  filas: [...plazosRenovacion.slice(0, 2), plazosRenovacion[4], plazosNacionalidad[1], plazosRenovacion[2],
    plazosRenovacion[3], plazosNacionalidad[0], plazosRenovacion[5]],
  total: 8,
};

export const resumenPlazos: ResumenPlazos = {
  renovacionesAvisar: 1, renovacionesEnPlazo: 1, renovacionesCaducadas: 2, nacionalidadesAvisar: 0,
  nacionalidadesPuedenSolicitarla: 1,
};

function vistaPlazo(p: FilaPlazo): PlazoVista {
  return { estado: p.estado, estadoEtiqueta: p.estadoEtiqueta, claveRegla: p.claveRegla, aviso: p.aviso, apertura: p.apertura,
    vencimiento: p.vencimiento, limiteSinProrroga: p.limiteSinProrroga, limite: p.limite, presentadaEl: p.presentadaEl,
    siguienteHito: p.siguienteHito, dias: p.dias, calendarioConfirmado: p.calendarioConfirmado, fundamento: p.fundamento };
}

export const residenciaAhmed: ResidenciaVista = {
  contactoId: 'c-ahmed', residente: true, personaJuridica: false, regimen: 'GENERAL', apellido2: 'Idrissi',
  actual: { id: 'r-2', tipo: 'CUENTA_AJENA', fechaConcesion: '2024-08-21', fechaCaducidad: '2026-08-20', presentadaEl: nulo },
  historico: [
    { id: 'r-1', tipo: 'ARRAIGO_SOCIAL', fechaConcesion: '2016-02-29', fechaCaducidad: '2017-02-28', presentadaEl: '2017-01-10' },
  ],
  siguienteTipo: 'LARGA_DURACION', fechaResidenciaInicial: '2016-02-29', supuestoNacionalidad: 'GENERAL_10',
  segundoApellidoNacionalidad: nulo, renovacion: vistaPlazo(plazosRenovacion[1]), nacionalidad: vistaPlazo(plazosNacionalidad[0]),
  puedeEditar: true,
};

export const reglasPlazos: ReglasVista = {
  puedeEditar: true,
  renovacion: [
    { regimen: 'COMUNITARIO', etiqueta: 'Régimen Comunitario', aviso: { cantidad: 45, unidad: 'DIAS_NATURALES' },
      apertura: { cantidad: 1, unidad: 'MESES' }, posterior: { cantidad: 3, unidad: 'MESES' },
      fundamento: 'Criterio del despacho: avisamos con 45 días.', modificada: true, heredada: nulo },
    { regimen: 'GENERAL', etiqueta: 'Régimen General', aviso: { cantidad: 90, unidad: 'DIAS_NATURALES' },
      apertura: { cantidad: 2, unidad: 'MESES' }, posterior: { cantidad: 3, unidad: 'MESES' }, fundamento: RD_1155,
      modificada: false, heredada: nulo },
    { regimen: 'INVERSORES', etiqueta: 'Régimen Inversores', aviso: { cantidad: 90, unidad: 'DIAS_NATURALES' }, apertura: nulo,
      posterior: { cantidad: 90, unidad: 'DIAS_HABILES' }, fundamento: 'Ley 14/2013, art. 76.3: la ley no fija desde cuándo se '
        + 'solicita, y la validez se prorroga si se solicita «en los noventa días posteriores» a la caducidad.',
      modificada: false, heredada: nulo },
    { regimen: 'ESTUDIANTES', etiqueta: 'Estudiantes', aviso: { cantidad: 90, unidad: 'DIAS_NATURALES' },
      apertura: { cantidad: 2, unidad: 'MESES' }, posterior: { cantidad: 3, unidad: 'MESES' }, fundamento: RD_1155,
      modificada: false, heredada: 'OTROS' },
    { regimen: 'OTROS', etiqueta: 'Otros', aviso: { cantidad: 90, unidad: 'DIAS_NATURALES' },
      apertura: { cantidad: 2, unidad: 'MESES' }, posterior: { cantidad: 3, unidad: 'MESES' }, fundamento: RD_1155,
      modificada: false, heredada: nulo },
  ],
  nacionalidad: [
    { supuesto: 'GENERAL_10', etiqueta: 'Caso general (10 años)', requisito: { cantidad: 10, unidad: 'ANIOS' },
      aviso: { cantidad: 3, unidad: 'MESES' }, fundamento: CC_22, modificada: false, heredada: nulo },
    { supuesto: 'MATRIMONIO_1', etiqueta: 'Casado/a con español/a (1 año)', requisito: { cantidad: 1, unidad: 'ANIOS' },
      aviso: { cantidad: 3, unidad: 'MESES' }, fundamento: 'Código Civil, art. 22.2 d).', modificada: false, heredada: nulo },
  ],
};
