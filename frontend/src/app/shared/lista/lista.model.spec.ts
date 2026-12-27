import {
  aConfiguracion,
  aplicarEstado,
  ColumnaLista,
  desdeConfiguracion,
  EstadoLista,
  estadoInicial,
  FiltroLista,
  mismoEstado,
} from './lista.model';

interface Persona {
  nombre: string;
  rol: string;
  alta: Date | null;
}

const PERSONAS: Persona[] = [
  { nombre: 'Íñigo Pérez', rol: 'GESTOR', alta: new Date('2026-03-01') },
  { nombre: 'ana López', rol: 'TITULAR', alta: null },
  { nombre: 'Álvaro Ruiz', rol: 'GESTOR', alta: new Date('2026-01-15') },
  { nombre: 'Zoe Martín', rol: 'ABOGADO', alta: new Date('2026-02-10') },
];

const COLUMNAS: ColumnaLista<Persona>[] = [
  { clave: 'nombre', titulo: 'Nombre', valor: (p) => p.nombre, ordenable: true, fija: true },
  { clave: 'rol', titulo: 'Rol', valor: (p) => p.rol, ordenable: true },
  { clave: 'alta', titulo: 'Alta', valor: (p) => p.alta, ordenable: true },
  { clave: 'notas', titulo: 'Notas', valor: () => null, ocultaPorDefecto: true },
];

const FILTROS: FiltroLista<Persona>[] = [
  { clave: 'rol', titulo: 'Rol', valor: (p) => p.rol,
    opciones: [{ valor: 'GESTOR', etiqueta: 'Gestor' }, { valor: 'TITULAR', etiqueta: 'Titular' }] },
];

function estado(cambios: Partial<EstadoLista>): EstadoLista {
  return { ...estadoInicial(COLUMNAS, null), ...cambios };
}

const nombres = (filas: Persona[]) => filas.map((p) => p.nombre);

describe('listados', () => {
  it('busca sin distinguir tildes ni mayúsculas', () => {
    expect(nombres(aplicarEstado(PERSONAS, estado({ busqueda: 'inigo' }), COLUMNAS, FILTROS))).toEqual(['Íñigo Pérez']);
    expect(nombres(aplicarEstado(PERSONAS, estado({ busqueda: 'LOPEZ' }), COLUMNAS, FILTROS))).toEqual(['ana López']);
  });

  it('aplica los filtros de selección múltiple', () => {
    const gestores = aplicarEstado(PERSONAS, estado({ filtros: { rol: ['GESTOR'] } }), COLUMNAS, FILTROS);
    expect(nombres(gestores)).toEqual(['Íñigo Pérez', 'Álvaro Ruiz']);
    const dos = aplicarEstado(PERSONAS, estado({ filtros: { rol: ['GESTOR', 'TITULAR'] } }), COLUMNAS, FILTROS);
    expect(dos).toHaveLength(3);
  });

  it('ordena alfabéticamente en español, con tildes y minúsculas en su sitio', () => {
    const asc = aplicarEstado(PERSONAS, estado({ orden: { campo: 'nombre', direccion: 'ASC' } }), COLUMNAS, FILTROS);
    expect(nombres(asc)).toEqual(['Álvaro Ruiz', 'ana López', 'Íñigo Pérez', 'Zoe Martín']);
  });

  it('deja los valores vacíos al final en los dos sentidos', () => {
    const asc = aplicarEstado(PERSONAS, estado({ orden: { campo: 'alta', direccion: 'ASC' } }), COLUMNAS, FILTROS);
    expect(nombres(asc)).toEqual(['Álvaro Ruiz', 'Zoe Martín', 'Íñigo Pérez', 'ana López']);
    const desc = aplicarEstado(PERSONAS, estado({ orden: { campo: 'alta', direccion: 'DESC' } }), COLUMNAS, FILTROS);
    expect(nombres(desc)).toEqual(['Íñigo Pérez', 'Zoe Martín', 'Álvaro Ruiz', 'ana López']);
  });

  it('las columnas ocultas por defecto no se muestran al empezar', () => {
    expect(estadoInicial(COLUMNAS, null).columnas).toEqual(['nombre', 'rol', 'alta']);
  });

  it('una vista guardada se recupera igual', () => {
    const original = estado({ busqueda: 'a', filtros: { rol: ['GESTOR'] }, orden: { campo: 'alta', direccion: 'DESC' },
      columnas: ['nombre', 'alta'] });
    const recuperado = desdeConfiguracion(aConfiguracion(original), COLUMNAS, FILTROS);
    expect(recuperado).toEqual(original);
    expect(mismoEstado(original, recuperado)).toBe(true);
  });

  it('descarta de una vista antigua lo que ya no existe y conserva las columnas fijas', () => {
    const recuperado = desdeConfiguracion({
      busqueda: '',
      columnas: ['rol', 'columnaBorrada'],
      filtros: { rol: ['GESTOR', 'ROL_BORRADO'], filtroBorrado: ['x'] },
      orden: [{ campo: 'columnaBorrada', direccion: 'ASC' }],
    }, COLUMNAS, FILTROS);
    expect(recuperado.columnas).toEqual(['nombre', 'rol']);
    expect(recuperado.filtros).toEqual({ rol: ['GESTOR'] });
    expect(recuperado.orden).toBeNull();
  });
});
