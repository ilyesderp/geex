import { Component, computed, inject, OnInit, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { CamposPersonalizadosService, ContactosService } from '../../api/generated';
import { CampoVista } from '../../api/generated/model/campoVista';
import { Colaborador } from '../../api/generated/model/colaborador';
import { FilaContacto } from '../../api/generated/model/filaContacto';
import { ListaCargada, ListasDesplegables } from '../../core/listas-desplegables.service';
import { SesionService } from '../../core/sesion/sesion.service';
import { errorDeDescarga, guardarArchivo, nombreDeCabecera } from '../../core/ui/archivos';
import { AvisosService } from '../../core/ui/avisos.service';
import { ConfirmacionService } from '../../core/ui/confirmacion.service';
import { FuenteLista, Lista, SolicitudExportacion } from '../../shared/lista/lista';
import { ColumnaLista, EstadoLista, FiltroLista } from '../../shared/lista/lista.model';
import { PlantillaAcciones, PlantillaCelda, PlantillaFilaMovil } from '../../shared/lista/plantillas';
import { opcionesAnio, OPCIONES_MES } from '../plazos/plazos-ui';

type CampoOrden = NonNullable<Parameters<ContactosService['listarContactos']>[9]>;

/** Columnas por las que ordena el servidor. */
const ORDEN_POR_COLUMNA: Record<string, CampoOrden> = {
  nombreCompleto: 'NOMBRE',
  apellido1: 'NOMBRE',
  codigo: 'CODIGO',
  fechaAlta: 'FECHA_ALTA',
  nacionalidad: 'NACIONALIDAD',
  regimen: 'REGIMEN',
  tipoCliente: 'TIPO_CLIENTE',
  caducidadTarjeta: 'CADUCIDAD',
};

const PREFIJO_CAMPO = 'campo:';

/**
 * Listado de contactos (pág. 4): sin páginas, con buscador, filtros, columnas a elegir y exportación a
 * Excel o PDF. Con decenas de miles de clientes, el servidor entrega tramos según se desplaza.
 */
@Component({
  selector: 'geex-contactos-lista',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatMenuModule, Lista, PlantillaCelda, PlantillaFilaMovil,
    PlantillaAcciones],
  template: `
    <section class="geex-pagina">
      <div class="geex-pagina__cabecera">
        <div>
          <h1>Contactos</h1>
          <p>Clientes, familiares vinculados y empresas. Busca por nombre, documento, teléfono o correo.</p>
        </div>
        <div class="geex-acciones">
          @if (puedeBorrar) {
            <a matButton routerLink="/contactos/papelera"><mat-icon>delete</mat-icon> Papelera</a>
          }
          @if (puedeEditar) {
            <a matButton="filled" routerLink="/contactos/nuevo"><mat-icon>person_add</mat-icon> Nuevo contacto</a>
          }
        </div>
      </div>

      <div class="geex-tarjeta">
        @if (listo()) {
          <geex-lista #lista listaId="CONTACTOS" titulo="Contactos del despacho"
                      placeholderBusqueda="Nombre, documento, teléfono, correo o código"
                      textoVacio="No hay contactos que coincidan." [columnas]="columnas()" [filtros]="filtros()"
                      [fuente]="fuente" [identificador]="idContacto" [ordenInicial]="{ campo: 'nombreCompleto', direccion: 'ASC' }"
                      [exportable]="puedeExportar" (exportar)="exportar($event)" [alturaFila]="60" [alturaFilaMovil]="96">
            <ng-template geexCelda="nombreCompleto" [geexCeldaDe]="tipo" let-c>
              <a class="persona" [routerLink]="['/contactos', c.id, 'general']">
                <strong>{{ apellidosNombre(c) }}</strong>
                <small>{{ documento(c) }}</small>
              </a>
            </ng-template>
            <ng-template geexCelda="residente" [geexCeldaDe]="tipo" let-c>
              <span class="geex-etiqueta" [class.geex-etiqueta--exito]="c.residente">{{ c.residente ? 'Sí' : 'No' }}</span>
            </ng-template>
            <ng-template geexFilaMovil [geexFilaMovilDe]="tipo" let-c>
              <a class="tarjeta" [routerLink]="['/contactos', c.id, 'general']">
                <span class="tarjeta__nombre"><strong>{{ apellidosNombre(c) }}</strong><small>{{ c.codigo }}</small></span>
                <span class="tarjeta__linea">{{ c.telefono1 || 'Sin teléfono' }}{{ c.email ? ' · ' + c.email : '' }}</span>
                <span class="tarjeta__linea">{{ lineaSituacion(c) }}</span>
              </a>
            </ng-template>
            <ng-template geexAccionesFila [geexAccionesFilaDe]="tipo" let-c>
              <button matIconButton type="button" [matMenuTriggerFor]="menu" [attr.aria-label]="'Acciones de ' + c.nombreCompleto">
                <mat-icon>more_vert</mat-icon>
              </button>
              <mat-menu #menu="matMenu" xPosition="before">
                <a mat-menu-item [routerLink]="['/contactos', c.id, 'general']"><mat-icon>open_in_new</mat-icon>Abrir ficha</a>
                <a mat-menu-item [routerLink]="['/contactos', c.id, 'notas']"><mat-icon>sticky_note_2</mat-icon>Notas</a>
                @if (puedeBorrar) {
                  <button mat-menu-item type="button" (click)="enviarAPapelera(c)"><mat-icon>delete</mat-icon>Enviar a la papelera</button>
                }
              </mat-menu>
            </ng-template>
          </geex-lista>
        }
      </div>
    </section>
  `,
  styles: `
    .persona { display: flex; flex-direction: column; min-width: 0; color: inherit; text-decoration: none; }
    .persona > * { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .persona:hover strong, .persona:focus-visible strong { color: var(--geex-azul); text-decoration: underline; }
    .persona small, .tarjeta small { color: var(--geex-texto-suave); }
    .tarjeta { display: flex; flex-direction: column; gap: 3px; min-width: 0; color: inherit; text-decoration: none; padding: 4px 0; }
    .tarjeta > * { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .tarjeta__nombre small { margin-left: 8px; }
    .tarjeta__linea { font-size: 0.85rem; color: var(--geex-texto-suave); }
  `,
})
export class ContactosLista implements OnInit {
  private readonly api = inject(ContactosService);
  private readonly camposApi = inject(CamposPersonalizadosService);
  private readonly listas = inject(ListasDesplegables);
  private readonly avisos = inject(AvisosService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly sesion = inject(SesionService);
  private readonly lista = viewChild<Lista<FilaContacto>>('lista');

  protected readonly tipo: FilaContacto[] = [];
  protected readonly puedeEditar = this.sesion.tienePermiso('CONTACTOS_EDITAR');
  protected readonly puedeBorrar = this.sesion.tienePermiso('CONTACTOS_BORRAR');
  protected readonly puedeExportar = this.sesion.tienePermiso('CONTACTOS_EXPORTAR');
  protected readonly listo = signal(false);
  private readonly cargadas = signal<Record<string, ListaCargada>>({});
  private readonly colaboradores = signal<Colaborador[]>([]);
  private readonly campos = signal<CampoVista[]>([]);
  protected readonly idContacto = (c: FilaContacto) => c.id;

  protected readonly columnas = computed<ColumnaLista<FilaContacto>[]>(() => [
    { clave: 'codigo', titulo: 'Código', valor: (c) => c.codigo, ordenable: true, peso: 0.6, minimo: 92 },
    { clave: 'nombreCompleto', titulo: 'Nombre y apellidos', valor: (c) => this.apellidosNombre(c), ordenable: true,
      fija: true, peso: 2.2, minimo: 200 },
    { clave: 'nombre', titulo: 'Nombre', valor: (c) => c.nombre, ocultaPorDefecto: true, minimo: 110 },
    { clave: 'apellido1', titulo: 'Apellido 1', valor: (c) => c.apellido1, ocultaPorDefecto: true, ordenable: true, minimo: 110 },
    { clave: 'apellido2', titulo: 'Apellido 2', valor: (c) => c.apellido2, ocultaPorDefecto: true, minimo: 110 },
    { clave: 'telefono1', titulo: 'Teléfono', valor: (c) => c.telefono1, peso: 1, minimo: 115 },
    { clave: 'telefono2', titulo: 'Teléfono 2', valor: (c) => c.telefono2, ocultaPorDefecto: true, minimo: 115 },
    { clave: 'email', titulo: 'Correo', valor: (c) => c.email, peso: 1.6, minimo: 160 },
    { clave: 'nacionalidad', titulo: 'Nacionalidad', valor: (c) => this.etiqueta('NACIONALIDAD', c.nacionalidad),
      ordenable: true, peso: 1, minimo: 125 },
    { clave: 'regimen', titulo: 'Régimen', valor: (c) => this.etiqueta('REGIMEN', c.regimen), ordenable: true, peso: 1.2,
      minimo: 130 },
    { clave: 'residente', titulo: 'Residente', valor: (c) => (c.residente ? 'Sí' : 'No'), peso: 0.6, minimo: 80 },
    { clave: 'fechaAlta', titulo: 'Fecha alta', valor: (c) => new Date(c.fechaAlta + 'T00:00:00'), ordenable: true,
      peso: 0.8, minimo: 105 },
    { clave: 'tipoCliente', titulo: 'Tipo de cliente', valor: (c) => this.etiqueta('TIPO_CLIENTE', c.tipoCliente),
      ordenable: true, ocultaPorDefecto: true, minimo: 110 },
    { clave: 'tipoPersona', titulo: 'Tipo de persona', valor: (c) => this.etiqueta('TIPO_PERSONA', c.tipoPersona),
      ocultaPorDefecto: true, minimo: 100 },
    { clave: 'documento', titulo: 'Documento', valor: (c) => this.documento(c), ocultaPorDefecto: true, minimo: 130 },
    { clave: 'procedencia', titulo: 'Procedencia', valor: (c) => this.procedencia(c), ocultaPorDefecto: true, minimo: 130 },
    { clave: 'tipoResidencia', titulo: 'Residencia actual', valor: (c) => this.etiqueta('TIPO_RESIDENCIA', c.tipoResidencia),
      ocultaPorDefecto: true, minimo: 150 },
    { clave: 'caducidadTarjeta', titulo: 'Caducidad tarjeta', valor: (c) => dia(c.caducidadTarjeta), ordenable: true,
      ocultaPorDefecto: true, minimo: 130 },
    { clave: 'siguienteTipoResidencia', titulo: 'Siguiente residencia',
      valor: (c) => this.etiqueta('TIPO_RESIDENCIA', c.siguienteTipoResidencia), ocultaPorDefecto: true, minimo: 150 },
    { clave: 'estadoRenovacion', titulo: 'Renovación', valor: (c) => c.estadoRenovacionEtiqueta, ocultaPorDefecto: true,
      minimo: 150 },
    { clave: 'nacionalidadDesde', titulo: 'Nacionalidad desde', valor: (c) => dia(c.nacionalidadDesde),
      ocultaPorDefecto: true, minimo: 140 },
    ...this.campos().map<ColumnaLista<FilaContacto>>((campo) => ({
      clave: PREFIJO_CAMPO + campo.clave, titulo: campo.etiqueta, ocultaPorDefecto: true, minimo: 120,
      valor: (c) => valorCampo(campo, c.campos[campo.clave]),
    })),
  ]);

  protected readonly filtros = computed<FiltroLista<FilaContacto>[]>(() => {
    const opciones = (tipo: string) => (this.cargadas()[tipo]?.valores ?? [])
      .map((v) => ({ valor: v.codigo, etiqueta: v.etiqueta }));
    return [
      { clave: 'tipoCliente', titulo: 'Tipo de cliente', valor: (c) => c.tipoCliente, opciones: opciones('TIPO_CLIENTE') },
      { clave: 'tipoPersona', titulo: 'Tipo de persona', valor: (c) => c.tipoPersona, opciones: opciones('TIPO_PERSONA') },
      { clave: 'nacionalidad', titulo: 'Nacionalidad', valor: (c) => c.nacionalidad, opciones: opciones('NACIONALIDAD') },
      { clave: 'regimen', titulo: 'Régimen', valor: (c) => c.regimen, opciones: opciones('REGIMEN') },
      { clave: 'residente', titulo: 'Residente en España', valor: (c) => String(c.residente),
        opciones: [{ valor: 'true', etiqueta: 'Sí' }, { valor: 'false', etiqueta: 'No' }] },
      { clave: 'anioCaducidad', titulo: 'Año de caducidad de la tarjeta',
        valor: (c) => c.caducidadTarjeta?.slice(0, 4), opciones: opcionesAnio(2, 10) },
      { clave: 'mesCaducidad', titulo: 'Mes de caducidad de la tarjeta',
        valor: (c) => (c.caducidadTarjeta ? String(Number(c.caducidadTarjeta.slice(5, 7))) : null), opciones: OPCIONES_MES },
      { clave: 'procedencia', titulo: 'Procedencia', valor: (c) => c.colaboradorId ?? 'DIRECTO',
        opciones: [{ valor: 'DIRECTO', etiqueta: 'Cliente directo del despacho' },
          ...this.colaboradores().map((c) => ({ valor: c.id, etiqueta: c.nombre }))] },
    ];
  });

  protected readonly fuente: FuenteLista<FilaContacto> = async (estado, desde, limite) => {
    const p = this.parametros(estado);
    return firstValueFrom(this.api.listarContactos(p.busqueda, p.tipoCliente, p.tipoPersona, p.nacionalidad,
      p.regimen, p.residente, p.procedencia, p.anioCaducidad, p.mesCaducidad, p.orden, p.descendente, desde, limite));
  };

  async ngOnInit(): Promise<void> {
    try {
      const [cargadas, colaboradores, campos] = await Promise.all([
        this.listas.cargarVarias(['NACIONALIDAD', 'REGIMEN', 'TIPO_CLIENTE', 'TIPO_PERSONA',
          'TIPO_DOCUMENTO_IDENTIDAD', 'TIPO_RESIDENCIA'] as const),
        firstValueFrom(this.api.listarColaboradoresContactos()),
        firstValueFrom(this.camposApi.listarCamposPersonalizados('CONTACTO', false)),
      ]);
      this.cargadas.set(cargadas);
      this.colaboradores.set(colaboradores);
      this.campos.set(campos);
    } catch (e) {
      this.avisos.error('No se pudieron cargar las listas desplegables', e);
    }
    // El listado se monta cuando ya se conocen las columnas (las vistas guardadas pueden usar las propias)
    this.listo.set(true);
  }

  protected etiqueta(tipo: string, codigo: string | null | undefined): string {
    return codigo ? this.cargadas()[tipo]?.etiqueta(codigo) ?? codigo : '';
  }

  /** «Apellido1 Apellido2, Nombre» (o la razón social), como se ordena. */
  protected apellidosNombre(c: FilaContacto): string {
    const apellidos = [c.apellido1, c.apellido2].filter(Boolean).join(' ');
    return apellidos ? `${apellidos}, ${c.nombre}` : c.nombre;
  }

  protected documento(c: FilaContacto): string {
    return c.numeroDocumento
      ? `${this.etiqueta('TIPO_DOCUMENTO_IDENTIDAD', c.tipoDocumento)} ${c.numeroDocumento}` : 'Sin documento';
  }

  /** Tercera línea de la tarjeta: nacionalidad y régimen (en una empresa, solo su tipo). */
  protected lineaSituacion(c: FilaContacto): string {
    if (c.tipoPersona === 'JURIDICA') {
      return 'Persona jurídica';
    }
    const partes = [this.etiqueta('NACIONALIDAD', c.nacionalidad) || 'Nacionalidad sin indicar',
      this.etiqueta('REGIMEN', c.regimen)];
    return partes.filter(Boolean).join(' · ');
  }

  private procedencia(c: FilaContacto): string {
    return c.colaboradorId
      ? this.colaboradores().find((x) => x.id === c.colaboradorId)?.nombre ?? 'Colaborador' : 'Cliente directo';
  }

  protected async enviarAPapelera(c: FilaContacto): Promise<void> {
    const confirmado = await this.confirmacion.confirmar({
      titulo: 'Enviar a la papelera',
      mensaje: `${c.nombreCompleto} dejará de aparecer en los listados. Podrás restaurarlo desde la papelera.`,
      aceptar: 'Enviar a la papelera',
      peligroso: true,
    });
    if (!confirmado) {
      return;
    }
    try {
      await firstValueFrom(this.api.enviarContactoAPapelera(c.id));
      this.avisos.exito(`${c.nombreCompleto} está en la papelera`);
      this.lista()?.recargar();
    } catch (e) {
      this.avisos.error('No se pudo enviar a la papelera', e);
    }
  }

  protected async exportar(solicitud: SolicitudExportacion): Promise<void> {
    const p = this.parametros(solicitud.estado);
    const columnas = solicitud.estado.columnas;
    this.avisos.exito(solicitud.formato === 'PDF' ? 'Preparando el PDF…' : 'Preparando el Excel…');
    try {
      const respuesta = await firstValueFrom(this.api.exportarContactos(solicitud.formato, columnas, p.busqueda,
        p.tipoCliente, p.tipoPersona, p.nacionalidad, p.regimen, p.residente, p.procedencia, p.anioCaducidad,
        p.mesCaducidad, p.orden, p.descendente,
        'response'));
      if (respuesta.body) {
        guardarArchivo(respuesta.body, nombreDeCabecera(respuesta.headers.get('Content-Disposition'),
          solicitud.formato === 'PDF' ? 'contactos.pdf' : 'contactos.xlsx'));
      }
    } catch (e) {
      this.avisos.error('No se pudo exportar', await errorDeDescarga(e));
    }
  }

  private parametros(estado: EstadoLista) {
    const f = (clave: string) => (estado.filtros[clave]?.length ? estado.filtros[clave] : undefined);
    const residente = estado.filtros['residente'];
    return {
      busqueda: estado.busqueda.trim() || undefined,
      tipoCliente: f('tipoCliente'),
      tipoPersona: f('tipoPersona'),
      nacionalidad: f('nacionalidad'),
      regimen: f('regimen'),
      // Con «Sí» y «No» a la vez no se filtra
      residente: residente?.length === 1 ? residente[0] === 'true' : undefined,
      procedencia: f('procedencia'),
      anioCaducidad: f('anioCaducidad')?.map(Number),
      mesCaducidad: f('mesCaducidad')?.map(Number),
      orden: (estado.orden ? ORDEN_POR_COLUMNA[estado.orden.campo] : undefined) ?? 'NOMBRE',
      descendente: estado.orden?.direccion === 'DESC',
    };
  }
}

/** Fecha «aaaa-mm-dd» como fecha local, para ordenar y mostrar. */
function dia(iso: string | null | undefined): Date | null {
  return iso ? new Date(`${iso}T00:00:00`) : null;
}

function valorCampo(campo: CampoVista, valor: unknown): string | number | Date | null {
  if (valor === null || valor === undefined) {
    return null;
  }
  switch (campo.tipo) {
    case 'SI_NO':
      return valor ? 'Sí' : 'No';
    case 'FECHA':
      return typeof valor === 'string' ? new Date(`${valor}T00:00:00`) : null;
    case 'NUMERO':
      return typeof valor === 'number' ? valor : Number(valor);
    default:
      return String(valor);
  }
}
