import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable } from 'rxjs';
import { filter } from 'rxjs/operators';
import { ClinicaSettings, ConfigSectionMeta } from '../../../core/models/clinica-settings.model';
import { API_BASE } from '../../../core/config/api.config';
import { BackendStatusService } from '../../../core/services/backend-status.service';

export const CONFIG_SECTIONS: ConfigSectionMeta[] = [
  { id: 'clinica', label: 'DATOS DEL CONSULTORIO', sub: 'IDENTIDAD Y CONTACTO' },
  { id: 'agenda', label: 'AGENDA Y HORARIOS', sub: 'JORNADA Y TURNOS' },
  { id: 'pagos', label: 'METODOS DE PAGO', sub: 'CATALOGO DE COBROS' },
  { id: 'sistema', label: 'SISTEMA Y NOTIFICACIONES', sub: 'PREFERENCIAS DEL MÓDULO' },
  { id: 'roles', label: 'ROLES DE ACCESO', sub: 'CATÁLOGO DE ROLES' },
  { id: 'respaldo', label: 'RESPALDO DE BD', sub: 'SEGURIDAD · SOLO SUPERADMIN' }
];

/**
 * Consume el backend REST de configuración (spring_backend → /api/v1/configuracion).
 * Mantiene el mismo contrato Observable del mock para no tocar las vistas.
 */
@Injectable({ providedIn: 'root' })
export class ConfiguracionHttpService {
  private readonly subjects = new BehaviorSubject<ClinicaSettings | null>(null);

  readonly settings$: Observable<ClinicaSettings | null> = this.subjects.asObservable();

  constructor(private readonly http: HttpClient, status: BackendStatusService) {
    this.refresh();
    status.reconnected$.subscribe(() => this.refresh());
    status.onlineTick$
      .pipe(filter(() => this.subjects.getValue() === null))
      .subscribe(() => this.refresh());
  }

  refresh(): void {
    this.http.get<ClinicaSettings>(`${API_BASE}/configuracion`).subscribe(settings => this.subjects.next(settings));
  }

  save(settings: ClinicaSettings): void {
    this.http.put<ClinicaSettings>(`${API_BASE}/configuracion`, settings).subscribe(saved => {
      this.subjects.next(saved);
    });
  }
}
