import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { Observable } from 'rxjs';
import { MetodoPago } from '../../../../core/models/metodo-pago.model';
import { MetodosPagoHttpService } from '../../../../core/services/metodos-pago-http.service';

/**
 * Catalogo de metodos de pago (Configuracion > Metodos de pago).
 * No hay borrado: desactivar conserva los recibos historicos.
 */
@Component({
  selector: 'app-configuracion-metodos-pago',
  templateUrl: './configuracion-metodos-pago.component.html',
  styleUrls: ['./configuracion-metodos-pago.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ConfiguracionMetodosPagoComponent implements OnInit {
  metodos$: Observable<MetodoPago[]>;

  creando = false;
  nuevoNombre = '';
  nuevoRequiereRef = false;
  nuevoRequiereConf = false;
  nuevoOrden: number | null = null;
  crearError = '';
  guardando = false;

  editandoCode = '';
  editNombre = '';
  editRequiereRef = false;
  editRequiereConf = false;
  editOrden: number | null = null;
  editError = '';
  alternandoCode = '';

  constructor(
    private readonly service: MetodosPagoHttpService,
    private readonly cdr: ChangeDetectorRef
  ) {
    this.metodos$ = service.todos$;
  }

  ngOnInit(): void {
    this.service.cargarTodos();
  }

  trackMetodo(_: number, m: MetodoPago): string {
    return m.code;
  }

  toggleCrear(): void {
    this.creando = !this.creando;
    if (this.creando) {
      this.contraer();
      this.crearError = '';
    }
    this.cdr.markForCheck();
  }

  onCrear(): void {
    const nombre = this.nuevoNombre.trim();
    if (!nombre) {
      this.crearError = 'EL NOMBRE DEL METODO ES OBLIGATORIO';
      this.cdr.markForCheck();
      return;
    }
    this.crearError = '';
    this.guardando = true;
    this.service.crear({
      nombre,
      requiereReferencia: this.nuevoRequiereRef,
      requiereConfirmacion: this.nuevoRequiereConf,
      orden: this.nuevoOrden
    }).subscribe({
      next: () => {
        this.creando = false;
        this.nuevoNombre = '';
        this.nuevoRequiereRef = false;
        this.nuevoRequiereConf = false;
        this.nuevoOrden = null;
        this.guardando = false;
        this.cdr.markForCheck();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.crearError = err?.error?.message || 'NO SE PUDO CREAR EL METODO';
        this.guardando = false;
        this.cdr.markForCheck();
      }
    });
  }

  onEditar(m: MetodoPago): void {
    if (this.editandoCode === m.code) {
      this.contraer();
      return;
    }
    this.creando = false;
    this.editandoCode = m.code;
    this.editNombre = m.nombre;
    this.editRequiereRef = m.requiereReferencia;
    this.editRequiereConf = m.requiereConfirmacion;
    this.editOrden = m.orden;
    this.editError = '';
    this.cdr.markForCheck();
  }

  onGuardarEdicion(): void {
    const nombre = this.editNombre.trim();
    if (!nombre) {
      this.editError = 'EL NOMBRE DEL METODO ES OBLIGATORIO';
      this.cdr.markForCheck();
      return;
    }
    this.editError = '';
    this.guardando = true;
    this.service.actualizar(this.editandoCode, {
      nombre,
      requiereReferencia: this.editRequiereRef,
      requiereConfirmacion: this.editRequiereConf,
      orden: this.editOrden
    }).subscribe({
      next: () => {
        this.editandoCode = '';
        this.guardando = false;
        this.cdr.markForCheck();
      },
      error: (err: { error?: { message?: string }; message?: string }) => {
        this.editError = err?.error?.message || 'NO SE PUDO ACTUALIZAR EL METODO';
        this.guardando = false;
        this.cdr.markForCheck();
      }
    });
  }

  onAlternar(m: MetodoPago): void {
    if (this.alternandoCode) {
      return;
    }
    this.alternandoCode = m.code;
    this.service.alternarEstado(m.code).subscribe({
      next: () => {
        this.alternandoCode = '';
        this.cdr.markForCheck();
      },
      error: () => {
        this.alternandoCode = '';
        this.cdr.markForCheck();
      }
    });
  }

  contraer(): void {
    this.editandoCode = '';
    this.editError = '';
    this.cdr.markForCheck();
  }
}
