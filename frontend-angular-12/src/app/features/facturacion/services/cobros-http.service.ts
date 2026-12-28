import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_BASE } from '../../../core/config/api.config';
import { AccountEntry } from '../../../core/models/patient.model';
import { Cobro } from '../../../core/models/cobro.model';

/**
 * Recibos de pago del modulo FACTURACION.
 * El alta se hace desde el expediente del paciente; aqui se consultan,
 * confirman (transferencias/DeUna) y anulan (con motivo).
 */
@Injectable({ providedIn: 'root' })
export class CobrosHttpService {
  constructor(private readonly http: HttpClient) {}

  listar(opciones: { desde?: string; hasta?: string; estado?: string; q?: string } = {}): Observable<Cobro[]> {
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
    if (opciones.q) {
      params = params.set('q', opciones.q);
    }
    return this.http.get<Cobro[]>(`${API_BASE}/cobros`, { params });
  }

  confirmar(cobro: Cobro): Observable<AccountEntry> {
    return this.http.patch<AccountEntry>(
      `${API_BASE}/pacientes/${cobro.pacienteId}/abonos/${cobro.id}/confirmar`,
      null
    );
  }

  anular(cobro: Cobro, motivo: string): Observable<AccountEntry> {
    return this.http.patch<AccountEntry>(
      `${API_BASE}/pacientes/${cobro.pacienteId}/abonos/${cobro.id}/anular`,
      { motivo }
    );
  }
}
