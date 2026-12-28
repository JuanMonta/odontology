import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable } from 'rxjs';
import { tap } from 'rxjs/operators';
import { API_BASE } from '../config/api.config';
import { MetodoPago, MetodoPagoDraft } from '../models/metodo-pago.model';

/**
 * Catalogo de metodos de pago.
 *
 * <p>{@code activos$} lo consume el formulario de cobro (permiso
 * COBROS_GESTIONAR) y {@code todos$} la pantalla de Configuracion
 * (permiso CFG_VER). Los metodos no se borran: se desactivan.
 */
@Injectable({ providedIn: 'root' })
export class MetodosPagoHttpService {
  private readonly todosSubject = new BehaviorSubject<MetodoPago[]>([]);
  private readonly activosSubject = new BehaviorSubject<MetodoPago[]>([]);

  readonly todos$: Observable<MetodoPago[]> = this.todosSubject.asObservable();
  readonly activos$: Observable<MetodoPago[]> = this.activosSubject.asObservable();

  constructor(private readonly http: HttpClient) {}

  cargarTodos(): void {
    this.http.get<MetodoPago[]>(`${API_BASE}/metodos-pago`).subscribe({
      next: list => this.todosSubject.next(list || []),
      error: () => this.todosSubject.next([])
    });
  }

  cargarActivos(): void {
    this.http.get<MetodoPago[]>(`${API_BASE}/metodos-pago/activos`).subscribe({
      next: list => this.activosSubject.next(list || []),
      error: () => this.activosSubject.next([])
    });
  }

  crear(draft: MetodoPagoDraft): Observable<MetodoPago> {
    return this.http.post<MetodoPago>(`${API_BASE}/metodos-pago`, draft).pipe(
      tap(() => this.cargarTodos())
    );
  }

  actualizar(code: string, draft: MetodoPagoDraft): Observable<MetodoPago> {
    return this.http.put<MetodoPago>(`${API_BASE}/metodos-pago/${code}`, draft).pipe(
      tap(() => this.cargarTodos())
    );
  }

  alternarEstado(code: string): Observable<MetodoPago> {
    return this.http.patch<MetodoPago>(`${API_BASE}/metodos-pago/${code}/toggle-status`, null).pipe(
      tap(() => this.cargarTodos())
    );
  }
}
