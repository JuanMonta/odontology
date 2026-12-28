export type CobroEstado = 'confirmado' | 'pendiente' | 'anulado';

/**
 * Recibo de pago interno (no la factura del SRI): une el movimiento de la
 * cuenta del paciente con su nombre para listarlo en FACTURACION.
 */
export interface Cobro {
  id: number;
  pacienteId: string;
  pacienteNombre: string | null;
  fecha: string;
  concepto: string;
  monto: number;
  metodoCodigo: string | null;
  metodoNombre: string | null;
  referencia: string | null;
  facturaNumero: string | null;
  estado: CobroEstado;
  registradoPor: string | null;
  confirmadoPor: string | null;
  anuladoMotivo: string | null;
  /** Sesion de caja que lo ligo (null si se registro sin caja abierta). */
  cajaSesionId: number | null;
}
