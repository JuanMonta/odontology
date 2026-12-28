/**
 * Caja de la clínica: una sesion de caja por punto fisico (consultorio) con
 * arqueo al cerrar. El punto es el catalogo de consultorios, no una tabla
 * nueva; cada estacion de cobro abre su propia sesion.
 */
export type CajaEstado = 'abierta' | 'cerrada';

/** Punto fisico de cobro disponible (consultorio no inactivo). */
export interface CajaPunto {
  codigo: string;
  nombre: string;
  unidad: string | null;
  ubicacion: string | null;
  estado: string;
  /** true = ese punto ya tiene una sesion abierta (no admite una segunda). */
  cajaAbierta: boolean;
}

/**
 * Sesion de caja. Mientras esta `abierta`, los totales y el arqueo son null:
 * el front los estima en vivo desde los recibos ligados (GET /caja/{id}/recibos).
 */
export interface CajaSesion {
  id: number;
  consultorioCodigo: string;
  consultorioNombre: string;
  estado: CajaEstado;
  montoInicial: number;
  abiertaPor: string;
  abiertaAt: string;
  observacionesApertura: string | null;
  cerradaPor: string | null;
  cerradaAt: string | null;
  totalEfectivo: number | null;
  totalOtros: number | null;
  totalGeneral: number | null;
  cobrosConfirmados: number;
  cobrosPendientes: number;
  cobrosAnulados: number;
  /** Arqueo al cerrar: fondo inicial + efectivo confirmado. */
  montoSistema: number | null;
  /** Efectivo fisicamente contado al cerrar. */
  montoDeclarado: number | null;
  /** declarado - sistema; distinta de cero exige observaciones. */
  diferencia: number | null;
  observaciones: string | null;
}
