import { inject, Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ContactosService } from '../../../api/generated';
import { DatosFicha } from '../../../api/generated/model/datosFicha';
import { FichaContacto } from '../../../api/generated/model/fichaContacto';

/**
 * La ficha abierta, compartida por todos sus apartados (se proporciona en el componente de la ficha):
 * así la cabecera y cada apartado ven siempre la misma versión, y al guardar se actualizan todos.
 */
@Injectable()
export class FichaActual {
  private readonly api = inject(ContactosService);

  readonly ficha = signal<FichaContacto | null>(null);
  readonly cargando = signal(false);
  readonly error = signal<unknown>(null);

  async cargar(id: string): Promise<void> {
    this.cargando.set(true);
    this.error.set(null);
    try {
      this.ficha.set(await firstValueFrom(this.api.obtenerContacto(id)));
    } catch (e) {
      this.error.set(e);
    } finally {
      this.cargando.set(false);
    }
  }

  /** Guarda la ficha completa con la versión cargada (si otra persona la cambió, el servidor responde 409). */
  async guardar(datos: Omit<DatosFicha, 'version'>): Promise<FichaContacto> {
    const actual = this.ficha();
    if (!actual) {
      throw new Error('No hay ficha cargada');
    }
    const guardada = await firstValueFrom(this.api.modificarContacto(actual.id, { ...datos, version: actual.version }));
    this.ficha.set(guardada);
    return guardada;
  }

  actualizar(ficha: FichaContacto): void {
    this.ficha.set(ficha);
  }
}

/** Datos de la ficha tal como se envían al guardar (para apartados que solo cambian una parte). */
export function datosDeFicha(f: FichaContacto): Omit<DatosFicha, 'version'> {
  return {
    tipoPersona: f.tipoPersona,
    tipoCliente: f.tipoCliente,
    residente: f.residente,
    genero: f.genero ?? undefined,
    nombre: f.nombre,
    apellido1: f.apellido1 ?? undefined,
    apellido2: f.apellido2 ?? undefined,
    tipoDocumento: f.tipoDocumento ?? undefined,
    numeroDocumento: f.numeroDocumento ?? undefined,
    regimen: f.regimen ?? undefined,
    nacionalidad: f.nacionalidad ?? undefined,
    fechaNacimiento: f.fechaNacimiento ?? undefined,
    lugarNacimiento: f.lugarNacimiento ?? undefined,
    nombrePadre: f.nombrePadre ?? undefined,
    nombreMadre: f.nombreMadre ?? undefined,
    estadoCivil: f.estadoCivil ?? undefined,
    colaboradorId: f.colaborador?.id ?? undefined,
    numeroHijos: f.numeroHijos ?? undefined,
    hijosMenoresNacidosEspana: f.hijosMenoresNacidosEspana ?? undefined,
    telefonos: f.telefonos.map((t) => ({ numero: t.numero, observaciones: t.observaciones ?? undefined })),
    emails: f.emails.map((e) => ({ direccion: e.direccion, observaciones: e.observaciones ?? undefined })),
    direcciones: f.direcciones.map((d) => ({
      tipo: d.tipo, via: d.via, codigoPostal: d.codigoPostal ?? undefined, municipio: d.municipio ?? undefined,
      provincia: d.provincia ?? undefined, pais: d.pais ?? undefined, observaciones: d.observaciones ?? undefined,
    })),
    otrosDatos: f.otrosDatos ?? undefined,
    campos: { ...f.campos },
  };
}
