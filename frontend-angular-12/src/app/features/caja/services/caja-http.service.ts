import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_BASE } from '../../../core/config/api.config';
import { CajaPunto, CajaSesion } from '../../../core/models/caja.model';
import { Cobro } from '../../../core/models/cobro.model';

/**
 * Caja: puntos de cobro, sesion activa, historial con arqueo, apertura
 * (CAJA_ABRIR) y cierre con arqueo (CAJA_CERRAR). Las consultas son del
 * ambito de cobros (COBROS_GESTIONAR).
 */
@Injectable({ providedIn: 'root' })
export class CajaHttpService {
  constructor(private readonly http: HttpClient) {}

  puntos(): Observable<CajaPunto[]> {
    return this.http.get<CajaPunto[]>(`${API_BASE}/caja/puntos`);
  }

  /** Sesion abierta del usuario autenticado (null si no tiene caja abierta). */
  activa(): Observable<CajaSesion | null> {
    return this.http.get<CajaSesion | null>(`${API_BASE}/caja/activa`);
  }

  listar(opciones: { desde?: string; hasta?: string; estado?: string } = {}): Observable<CajaSesion[]> {
    let params = new HttpParams();
    if (opciones.desde) {
      params = params.set('desde', opciones.desde);
    }
    if (opciones.hasta) {
      params = params.set('hasta', opciones.hasta);
    }
    if (opciones.estado && opciones.estado !== 'todos') {
      params = params.set('estado', opciones.estado);
    }
    return this.http.get<CajaSesion[]>(`${API_BASE}/caja`, { params });
  }

  detail(id: number): Observable<CajaSesion> {
    return this.http.get<CajaSesion>(`${API_BASE}/caja/${id}`);
  }

  /** Recibos ligados a la sesion: con ellos se verifica el arqueo. */
  recibos(id: number): Observable<Cobro[]> {
    return this.http.get<Cobro[]>(`${API_BASE}/caja/${id}/recibos`);
  }

  abrir(draft: {
    consultorioCodigo: string;
    montoInicial: number | null;
    observaciones: string | null;
  }): Observable<CajaSesion> {
    return this.http.post<CajaSesion>(`${API_BASE}/caja/abrir`, draft);
  }

  cerrar(id: number, draft: {
    montoDeclarado: number;
    observaciones: string | null;
  }): Observable<CajaSesion> {
    return this.http.post<CajaSesion>(`${API_BASE}/caja/${id}/cerrar`, draft);
  }
}
