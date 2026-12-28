import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CajaHttpService } from '../../services/caja-http.service';
import { AuthStore } from '../../../../core/auth/auth.store';
import { CajaPunto, CajaSesion } from '../../../../core/models/caja.model';
import { Cobro } from '../../../../core/models/cobro.model';
import { formatMoney } from '../../../../core/utils/format';

function iso(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${day}`;
}

function redondear(n: number): number {
  return Math.round(n * 100) / 100;
}

/**
 * CAJA: apertura de sesion por punto fisico (consultorio) y cierre con arqueo.
 *
 * <p>Una sesion abierta por punto y una por usuario: dos recepcionistas pueden
 * operar estaciones simultaneas en puntos distintos. Cada cobro se liga a la
 * sesion del que lo registra; al cerrar se compara el efectivo declarado con
 * el fondo inicial + efectivo confirmado y la diferencia exige observaciones.
 */
@Component({
  selector: 'app-caja-page',
  templateUrl: './caja-page.component.html',
  styleUrls: ['./caja-page.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class CajaPageComponent implements OnInit {
  puntos: CajaPunto[] = [];
  activa: CajaSesion | null = null;
  recibosActivos: Cobro[] = [];
  cargando = false;
  error = '';
  aviso = '';

  /** Apertura: punto elegido + formulario inline. */
  abriendoCodigo: string | null = null;
  fondo = '';
  obsApertura = '';
  abriendo = false;

  /** Cierre: arqueo con efectivo declarado. */
  cierreAbierto = false;
  declarado = '';
  obsCierre = '';
  cerrando = false;
  cierreError = '';

  /** Historial de sesiones. */
  sesiones: CajaSesion[] = [];
  desde = iso(new Date(new Date().getFullYear(), new Date().getMonth(), 1));
  hasta = iso(new Date());
  estado = 'todos';
  cargandoHist = false;
  recibosDe: number | null = null;
  recibosList: Cobro[] = [];
  recibosCargando = false;

  constructor(
    private readonly service: CajaHttpService,
    private readonly auth: AuthStore,
    private readonly cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.cargar();
  }

  puedeAbrir(): boolean {
    return this.auth.tienePermiso('CAJA_ABRIR');
  }

  puedeCerrar(): boolean {
    return this.auth.tienePermiso('CAJA_CERRAR');
  }

  money(n: number | null | undefined): string {
    return formatMoney(n || 0, { decimals: 2 });
  }

  cargar(): void {
    this.cargando = true;
    this.error = '';
    this.aviso = '';
    this.cdr.markForCheck();
    this.service.puntos().subscribe({
      next: lista => {
        this.puntos = lista || [];
        this.cargando = false;
        this.cdr.markForCheck();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.cargando = false;
        this.error = err?.error?.message || 'NO SE PUDIERON CARGAR LOS PUNTOS DE COBRO';
        this.cdr.markForCheck();
      }
    });
    this.cargarActiva();
    this.cargarHistorial();
  }

  private cargarActiva(): void {
    this.service.activa().subscribe({
      next: sesion => {
        this.activa = sesion;
        this.cierreAbierto = false;
        this.cierreError = '';
        if (sesion) {
          this.recibosActivos = [];
          this.service.recibos(sesion.id).subscribe({
            next: lista => {
              this.recibosActivos = lista || [];
              this.cdr.markForCheck();
            },
            error: () => this.cdr.markForCheck()
          });
        } else {
          this.recibosActivos = [];
        }
        this.cdr.markForCheck();
      },
      error: () => this.cdr.markForCheck()
    });
  }

  cargarHistorial(): void {
    this.cargandoHist = true;
    this.cdr.markForCheck();
    this.service.listar({
      desde: this.desde,
      hasta: this.hasta,
      estado: this.estado
    }).subscribe({
      next: lista => {
        this.sesiones = lista || [];
        this.cargandoHist = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.cargandoHist = false;
        this.cdr.markForCheck();
      }
    });
  }

  limpiarHistorial(): void {
    this.desde = iso(new Date(new Date().getFullYear(), new Date().getMonth(), 1));
    this.hasta = iso(new Date());
    this.estado = 'todos';
    this.cargarHistorial();
  }

  // ============ Apertura ============

  pedirAbrir(punto: CajaPunto): void {
    this.abriendoCodigo = punto.codigo;
    this.fondo = '';
    this.obsApertura = '';
    this.error = '';
    this.cdr.markForCheck();
  }

  cancelarAbrir(): void {
    this.abriendoCodigo = null;
    this.fondo = '';
    this.obsApertura = '';
    this.cdr.markForCheck();
  }

  confirmarAbrir(): void {
    if (this.abriendo || !this.abriendoCodigo) {
      return;
    }
    const fondoNum = this.fondo.trim() === '' ? null : Number(this.fondo);
    if (fondoNum !== null && (!isFinite(fondoNum) || fondoNum < 0)) {
      this.error = 'EL FONDO INICIAL NO PUEDE SER NEGATIVO';
      this.cdr.markForCheck();
      return;
    }
    this.abriendo = true;
    this.error = '';
    this.service.abrir({
      consultorioCodigo: this.abriendoCodigo,
      montoInicial: fondoNum,
      observaciones: this.obsApertura.trim() || null
    }).subscribe({
      next: () => {
        this.abriendo = false;
        this.abriendoCodigo = null;
        this.fondo = '';
        this.obsApertura = '';
        this.aviso = 'CAJA ABIERTA';
        this.cargarActiva();
        this.cargar();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.abriendo = false;
        this.error = err?.error?.message || 'NO SE PUDO ABRIR LA CAJA';
        this.cdr.markForCheck();
      }
    });
  }

  // ============ Cierre con arqueo ============

  /** Efectivo confirmado en la sesion activa (unico metodo que entra en caja). */
  get vivoEfectivo(): number {
    return redondear(this.recibosActivos
      .filter(r => r.estado === 'confirmado' && r.metodoCodigo === 'EFECTIVO')
      .reduce((s, r) => s + r.monto, 0));
  }

  get vivoOtros(): number {
    return redondear(this.recibosActivos
      .filter(r => r.estado === 'confirmado' && r.metodoCodigo !== 'EFECTIVO')
      .reduce((s, r) => s + r.monto, 0));
  }

  get vivoPendientes(): number {
    return this.recibosActivos.filter(r => r.estado === 'pendiente').length;
  }

  get vivoAnulados(): number {
    return this.recibosActivos.filter(r => r.estado === 'anulado').length;
  }

  /** Lo que debe tener la caja: fondo inicial + efectivo confirmado. */
  get esperadoArqueo(): number {
    return this.activa ? redondear(this.activa.montoInicial + this.vivoEfectivo) : 0;
  }

  /** Diferencia declarada - esperada (null si no hay monto valido declarado). */
  get diferenciaDeclarada(): number | null {
    const n = Number(this.declarado);
    if (this.declarado.trim() === '' || !isFinite(n)) {
      return null;
    }
    return redondear(n - this.esperadoArqueo);
  }

  /** Diferencia del arqueo con signo, lista para mostrar (null si no hay monto). */
  get diferenciaText(): string | null {
    const d = this.diferenciaDeclarada;
    if (d === null) {
      return null;
    }
    return (d >= 0 ? '+' : '') + this.money(d);
  }

  /** Diferencia de una sesion cerrada en el historial ('—' si no esta cerrada). */
  diferenciaHist(s: CajaSesion): string {
    if (s.diferencia === null) {
      return '—';
    }
    return (s.diferencia >= 0 ? '+' : '') + this.money(s.diferencia);
  }

  pedirCerrar(): void {
    this.cierreAbierto = true;
    this.declarado = '';
    this.obsCierre = '';
    this.cierreError = '';
    this.cdr.markForCheck();
  }

  cancelarCerrar(): void {
    this.cierreAbierto = false;
    this.declarado = '';
    this.obsCierre = '';
    this.cierreError = '';
    this.cdr.markForCheck();
  }

  confirmarCerrar(): void {
    if (this.cerrando || !this.activa) {
      return;
    }
    const n = Number(this.declarado);
    if (this.declarado.trim() === '' || !isFinite(n)) {
      this.cierreError = 'EL EFECTIVO CONTADO ES OBLIGATORIO';
      this.cdr.markForCheck();
      return;
    }
    if (n < 0) {
      this.cierreError = 'EL EFECTIVO CONTADO NO PUEDE SER NEGATIVO';
      this.cdr.markForCheck();
      return;
    }
    const diferencia = this.diferenciaDeclarada ?? 0;
    const obs = this.obsCierre.trim();
    if (diferencia !== 0 && !obs) {
      this.cierreError = 'LA DIFERENCIA DE ARQUEO REQUIERE OBSERVACIONES';
      this.cdr.markForCheck();
      return;
    }
    this.cerrando = true;
    this.cierreError = '';
    this.service.cerrar(this.activa.id, {
      montoDeclarado: n,
      observaciones: obs || null
    }).subscribe({
      next: () => {
        this.cerrando = false;
        this.cierreAbierto = false;
        this.declarado = '';
        this.obsCierre = '';
        this.aviso = 'CAJA CERRADA Y ARQUEADA';
        this.cargarActiva();
        this.cargar();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.cerrando = false;
        this.cierreError = err?.error?.message || 'NO SE PUDO CERRAR LA CAJA';
        this.cdr.markForCheck();
      }
    });
  }

  // ============ Recibos de una sesion (verificacion del arqueo) ============

  verRecibos(sesion: CajaSesion): void {
    if (this.recibosDe === sesion.id) {
      this.recibosDe = null;
      this.recibosList = [];
      this.cdr.markForCheck();
      return;
    }
    this.recibosDe = sesion.id;
    this.recibosList = [];
    this.recibosCargando = true;
    this.cdr.markForCheck();
    this.service.recibos(sesion.id).subscribe({
      next: lista => {
        this.recibosList = lista || [];
        this.recibosCargando = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.recibosDe = null;
        this.recibosCargando = false;
        this.cdr.markForCheck();
      }
    });
  }

  estadoClass(estado: string): string {
    return `estado estado--${estado}`;
  }

  puntoClass(estado: string): string {
    return `punto-estado punto-estado--${estado}`;
  }
}
