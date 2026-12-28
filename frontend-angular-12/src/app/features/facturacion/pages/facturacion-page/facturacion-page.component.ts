import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { Cobro } from '../../../../core/models/cobro.model';
import { ClinicaSettings } from '../../../../core/models/clinica-settings.model';
import { CobrosHttpService } from '../../services/cobros-http.service';
import { ConfiguracionHttpService } from '../../../configuracion/services/configuracion-http.service';
import { AuthStore } from '../../../../core/auth/auth.store';
import { formatMoney } from '../../../../core/utils/format';

function iso(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${day}`;
}

/**
 * FACTURACION: listado de recibos de pago internos.
 *
 * <p>No emite facturas del SRI: registra el cobro y permite asociar el numero
 * de factura manual y la referencia bancaria. Las transferencias/DeUna nacen
 * pendientes y se confirman aqui contra el banco.
 */
@Component({
  selector: 'app-facturacion-page',
  templateUrl: './facturacion-page.component.html',
  styleUrls: ['./facturacion-page.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class FacturacionPageComponent implements OnInit {
  cobros: Cobro[] = [];
  desde = iso(new Date(new Date().getFullYear(), new Date().getMonth(), 1));
  hasta = iso(new Date());
  estado = 'todos';
  q = '';
  cargando = false;
  error = '';

  clinica: ClinicaSettings | null = null;
  recibo: Cobro | null = null;

  anulandoId: number | null = null;
  anulandoMotivo = '';
  anulandoError = '';
  procesandoId: number | null = null;

  constructor(
    private readonly service: CobrosHttpService,
    private readonly configuracion: ConfiguracionHttpService,
    private readonly auth: AuthStore,
    private readonly cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.configuracion.settings$.subscribe(settings => {
      this.clinica = settings;
      this.cdr.markForCheck();
    });
    this.cargar();
  }

  puedeGestionar(): boolean {
    return this.auth.tienePermiso('COBROS_GESTIONAR');
  }

  cargar(): void {
    this.cargando = true;
    this.error = '';
    this.cdr.markForCheck();
    this.service.listar({
      desde: this.desde,
      hasta: this.hasta,
      estado: this.estado,
      q: this.q.trim() || undefined
    }).subscribe({
      next: list => {
        this.cobros = list || [];
        this.cargando = false;
        this.cdr.markForCheck();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.cargando = false;
        this.error = err?.error?.message || err?.message || 'NO SE PUDIERON CARGAR LOS RECIBOS';
        this.cdr.markForCheck();
      }
    });
  }

  limpiar(): void {
    this.q = '';
    this.estado = 'todos';
    this.desde = iso(new Date(new Date().getFullYear(), new Date().getMonth(), 1));
    this.hasta = iso(new Date());
    this.cargar();
  }

  get totalConfirmado(): number {
    return this.cobros
      .filter(c => c.estado === 'confirmado')
      .reduce((s, c) => s + c.monto, 0);
  }

  get totalPendiente(): number {
    return this.cobros
      .filter(c => c.estado === 'pendiente')
      .reduce((s, c) => s + c.monto, 0);
  }

  get totalAnulado(): number {
    return this.cobros
      .filter(c => c.estado === 'anulado')
      .reduce((s, c) => s + c.monto, 0);
  }

  money(n: number): string {
    return formatMoney(n || 0, { decimals: 2 });
  }

  confirmar(c: Cobro): void {
    if (this.procesandoId) {
      return;
    }
    this.procesandoId = c.id;
    this.service.confirmar(c).subscribe({
      next: () => {
        this.procesandoId = null;
        this.cargar();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.procesandoId = null;
        this.error = err?.error?.message || 'NO SE PUDO CONFIRMAR EL COBRO';
        this.cdr.markForCheck();
      }
    });
  }

  pedirAnular(c: Cobro): void {
    this.anulandoId = c.id;
    this.anulandoMotivo = '';
    this.anulandoError = '';
    this.cdr.markForCheck();
  }

  cancelarAnular(): void {
    this.anulandoId = null;
    this.anulandoMotivo = '';
    this.anulandoError = '';
    this.cdr.markForCheck();
  }

  confirmarAnular(c: Cobro): void {
    if (this.procesandoId) {
      return;
    }
    const motivo = this.anulandoMotivo.trim();
    if (!motivo) {
      this.anulandoError = 'LA ANULACION REQUIERE UN MOTIVO';
      this.cdr.markForCheck();
      return;
    }
    this.procesandoId = c.id;
    this.anulandoError = '';
    this.service.anular(c, motivo).subscribe({
      next: () => {
        this.procesandoId = null;
        this.cancelarAnular();
        this.cargar();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.procesandoId = null;
        this.anulandoError = err?.error?.message || 'NO SE PUDO ANULAR EL COBRO';
        this.cdr.markForCheck();
      }
    });
  }

  imprimir(c: Cobro): void {
    this.recibo = c;
    this.cdr.markForCheck();
    setTimeout(() => window.print());
  }

  estadoClass(estado: string): string {
    return `estado estado--${estado}`;
  }
}
