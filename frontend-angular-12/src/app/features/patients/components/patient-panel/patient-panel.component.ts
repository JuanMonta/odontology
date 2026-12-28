import { ChangeDetectionStrategy, Component, EventEmitter, Input, OnChanges, OnDestroy, OnInit, Output } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import {
  AccountEntry,
  Patient,
  PatientAppointment,
  PatientDraft,
  PatientDetail
} from '../../../../core/models/patient.model';
import { MetodoPago } from '../../../../core/models/metodo-pago.model';
import { PatientsHttpService } from '../../services/patients-http.service';
import { MetodosPagoHttpService } from '../../../../core/services/metodos-pago-http.service';
import { AuthStore } from '../../../../core/auth/auth.store';
import { clearPatientFormDraft } from '../../../../shared/patient-form/patient-form.component';
import { formatMoney } from '../../../../core/utils/format';

type Tab = 'historial' | 'evolucion' | 'ficha' | 'cuentas';

@Component({
  selector: 'app-patient-panel',
  templateUrl: './patient-panel.component.html',
  styleUrls: ['./patient-panel.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class PatientPanelComponent implements OnChanges, OnInit, OnDestroy {
  @Input() patient: Patient | null = null;
  @Input() creating = false;
  @Input() showActions = true;
  @Output() close = new EventEmitter<void>();
  @Output() cancel = new EventEmitter<void>();
  @Output() saved = new EventEmitter<Patient>();
  @Output() openExpedient = new EventEmitter<void>();

  detail$: Observable<PatientDetail> | null = null;
  tab: Tab = 'ficha';
  editMode = false;

  abonoOpen = false;
  abonoAmount = 100;
  abonoMetodo = 'EFECTIVO';
  abonoReferencia = '';
  abonoFactura = '';
  abonoError = '';
  abonoSaving = false;
  metodos: MetodoPago[] = [];

  anulandoId: number | null = null;
  anulandoMotivo = '';
  anulandoError = '';
  anulandoSaving = false;

  private metodosSub?: Subscription;

  tabs: { id: Tab; label: string }[] = [
    { id: 'historial', label: 'HISTORIAL' },
    { id: 'evolucion', label: 'EVOLUCIÓN' },
    { id: 'ficha', label: 'FICHA' },
    { id: 'cuentas', label: 'CUENTAS' }
  ];

  constructor(
    private service: PatientsHttpService,
    private metodosService: MetodosPagoHttpService,
    private auth: AuthStore
  ) {}

  ngOnInit(): void {
    this.metodosService.cargarActivos();
    this.metodosSub = this.metodosService.activos$.subscribe(list => {
      this.metodos = list || [];
      if (this.metodos.length && !this.metodos.some(m => m.code === this.abonoMetodo)) {
        this.abonoMetodo = this.metodos[0].code;
      }
    });
  }

  ngOnDestroy(): void {
    this.metodosSub?.unsubscribe();
  }

  ngOnChanges(): void {
    this.editMode = false;
    this.abonoOpen = false;
    this.abonoError = '';
    if (this.patient) {
      this.detail$ = this.service.patientDetail$(this.patient.id);
    } else {
      this.detail$ = null;
    }
  }

  selectTab(t: Tab): void {
    this.tab = t;
  }

  initials(name: string): string {
    return name
      .split(' ')
      .filter(Boolean)
      .slice(0, 2)
      .map(w => w[0])
      .join('');
  }

  /** ISO (yyyy-MM-dd) → DD/MM/AAAA para presentación. */
  fmtIsoFecha(iso: string | null | undefined): string {
    if (!iso) {
      return '—';
    }
    const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso);
    return m ? `${m[3]}/${m[2]}/${m[1]}` : iso;
  }

  hasAllergies(p: Patient): boolean {
    return p.allergies.toUpperCase() !== 'NINGUNA';
  }

  balance(entries: AccountEntry[]): number {
    const charges = entries
      .filter(e => e.type === 'charge' && e.estado !== 'anulado')
      .reduce((s, e) => s + e.amount, 0);
    // Solo el cobro confirmado reduce la deuda; pendiente y anulado no.
    const payments = entries
      .filter(e => e.type === 'payment' && (e.estado === undefined || e.estado === 'confirmado'))
      .reduce((s, e) => s + e.amount, 0);
    return charges - payments;
  }

  /** Solo cobra quien tiene el permiso financiero. */
  puedeCobrar(): boolean {
    return this.auth.tienePermiso('COBROS_GESTIONAR');
  }

  /** Metodo elegido en el formulario de cobro. */
  metodoSeleccionado(): MetodoPago | null {
    return this.metodos.find(m => m.code === this.abonoMetodo) ?? null;
  }

  exigeReferencia(): boolean {
    return !!this.metodoSeleccionado()?.requiereReferencia;
  }

  requiereConfirmacion(): boolean {
    return !!this.metodoSeleccionado()?.requiereConfirmacion;
  }

  estadoLabel(entry: AccountEntry): string {
    const estado = entry.estado ?? 'confirmado';
    const map: Record<string, string> = {
      confirmado: 'CONFIRMADO',
      pendiente: 'PENDIENTE',
      anulado: 'ANULADO'
    };
    return map[estado] ?? estado.toUpperCase();
  }

  fmtMoney(n: number): string {
    return formatMoney(n, { sign: true });
  }

  statusLabel(s: string): string {
    const map: Record<string, string> = {
      done: 'ATENDIDA',
      cancelled: 'CANCELADA',
      scheduled: 'PROGRAMADA',
      'no-show': 'NO ASISTIÓ'
    };
    return map[s] ?? s;
  }

  statusClass(s: string): string {
    return `hist-status--${s}`;
  }

  /** Última cita ATENDIDA del paciente (el detalle llega ordenado desc). */
  ultimoControlCita(citas: PatientAppointment[]): PatientAppointment | null {
    if (!citas || !citas.length) {
      return null;
    }
    return citas.find(c => c.status === 'done') ?? null;
  }

  confirmAbono(): void {
    if (!this.patient) {
      return;
    }
    if (!this.abonoAmount || this.abonoAmount <= 0) {
      this.abonoError = 'EL MONTO DEL COBRO DEBE SER MAYOR A CERO';
      return;
    }
    if (!this.abonoMetodo) {
      this.abonoError = 'SELECCIONA UN METODO DE PAGO';
      return;
    }
    if (this.exigeReferencia() && !this.abonoReferencia.trim()) {
      this.abonoError = 'ESTE METODO EXIGE UNA REFERENCIA';
      return;
    }

    this.abonoError = '';
    this.abonoSaving = true;
    this.service.addPayment(this.patient.id, {
      monto: this.abonoAmount,
      metodo: this.abonoMetodo,
      referencia: this.abonoReferencia.trim() || null,
      facturaNumero: this.abonoFactura.trim() || null
    }).subscribe({
      next: () => {
        this.abonoOpen = false;
        this.abonoAmount = 100;
        this.abonoReferencia = '';
        this.abonoFactura = '';
        this.abonoSaving = false;
        this.abonoMetodo = this.metodos.length ? this.metodos[0].code : 'EFECTIVO';
        this.recargarDetalle();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.abonoError = err?.error?.message || 'NO SE PUDO REGISTRAR EL COBRO';
        this.abonoSaving = false;
      }
    });
  }

  confirmarCobro(entry: AccountEntry): void {
    if (!this.patient) {
      return;
    }
    this.service.confirmPayment(this.patient.id, entry.id).subscribe({
      next: () => this.recargarDetalle(),
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.abonoError = err?.error?.message || 'NO SE PUDO CONFIRMAR EL COBRO';
      }
    });
  }

  pedirAnular(entry: AccountEntry): void {
    this.anulandoId = entry.id;
    this.anulandoMotivo = '';
    this.anulandoError = '';
  }

  cancelarAnular(): void {
    this.anulandoId = null;
    this.anulandoMotivo = '';
    this.anulandoError = '';
  }

  confirmarAnular(entry: AccountEntry): void {
    if (!this.patient || this.anulandoSaving) {
      return;
    }
    const motivo = this.anulandoMotivo.trim();
    if (!motivo) {
      this.anulandoError = 'LA ANULACION REQUIERE UN MOTIVO';
      return;
    }
    this.anulandoSaving = true;
    this.anulandoError = '';
    this.service.annulPayment(this.patient.id, entry.id, motivo).subscribe({
      next: () => {
        this.anulandoSaving = false;
        this.cancelarAnular();
        this.recargarDetalle();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.anulandoError = err?.error?.message || 'NO SE PUDO ANULAR EL COBRO';
        this.anulandoSaving = false;
      }
    });
  }

  /** El backend invalido la cache del detalle: se vuelve a pedir. */
  private recargarDetalle(): void {
    if (this.patient) {
      this.detail$ = this.service.patientDetail$(this.patient.id);
    }
  }

  onCreate(draft: PatientDraft): void {
    this.service.addPatient(draft).subscribe(created => {
      this.saved.emit(created);
    });
  }

  cancelCreate(): void {
    clearPatientFormDraft();
    this.cancel.emit();
  }

  onEdit(draft: PatientDraft): void {
    if (this.patient) {
      this.service.updatePatient(this.patient.id, draft).subscribe(updated => {
        this.editMode = false;
        this.saved.emit(updated);
      });
    }
  }
}
