/** Metodo de pago del catalogo configurable (Configuracion > Metodos de pago). */
export interface MetodoPago {
  code: string;
  id: string;
  nombre: string;
  /** El cobro exige numero de comprobante / ID de transaccion. */
  requiereReferencia: boolean;
  /** El cobro nace pendiente hasta confirmarlo contra el banco. */
  requiereConfirmacion: boolean;
  orden: number;
  activo: boolean;
}

export interface MetodoPagoDraft {
  nombre: string;
  requiereReferencia: boolean;
  requiereConfirmacion: boolean;
  orden: number | null;
}
