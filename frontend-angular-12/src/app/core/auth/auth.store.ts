import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { Usuario, UsuarioRol } from '../models/usuario.model';
import { AuthApiService } from '../../features/auth/services/auth-api.service';
import { borradorKey, limpiarDatosDeSesion, limpiarTokenLegacy } from './session-local-storage';

const USER_KEY = 'sas_odonto_usuario';

/**
 * Fuente única de la sesión activa. El JWT viaja en la cookie HttpOnly
 * {@code SAAS_SESSION} y no se expone al JavaScript; el usuario se mantiene en
 * memoria y en localStorage solo la ficha de UI (sin token). Al desloguear se
 * limpia todo y la app vuelve al muelle de login.
 */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private userSubject: BehaviorSubject<Usuario | null>;

  constructor(private readonly authApi: AuthApiService) {
    limpiarTokenLegacy();
    // Limpiar usuario legacy de WebView2 ANTES de leer la sesión,
    // para que readUser() no tome datos caducados de WebView2 localStorage.
    try {
      localStorage.removeItem('sas_odonto_usuario');
    } catch {
      // almacenamiento no disponible
    }
    // Ahora sí inicializar el BehaviorSubject con la sesión limpia.
    this.userSubject = new BehaviorSubject<Usuario | null>(this.readUser());
  }

  get usuario(): Usuario | null {
    return this.userSubject.getValue();
  }

  isLoggedIn(): boolean {
    return !!this.userSubject.getValue();
  }

  usuario$(): Observable<Usuario | null> {
    return this.userSubject.asObservable();
  }

  esAdmin(): Observable<boolean> {
    return this.userSubject.pipe(map(u => !!u && u.role === 'administrador'));
  }

  /** Permisos RBAC de la sesión (vienen del usuario en el login o /me). */
  permisos(): string[] {
    return this.userSubject.getValue()?.perms ?? [];
  }

  tienePermiso(permiso: string): boolean {
    const perms = this.permisos();
    return perms.includes('SUPER_ADMIN') || perms.includes(permiso);
  }

  tienePermiso$(permiso: string): Observable<boolean> {
    return this.userSubject.pipe(map(() => this.tienePermiso(permiso)));
  }

  esSuperAdmin(): boolean {
    return this.permisos().includes('SUPER_ADMIN');
  }

  async login(username: string, password: string): Promise<void> {
    const res = await this.authApi.login(username, password).toPromise();
    // Enriquece con la ficha vinculada (odontologoCodigo) vía /me; la cookie
    // HttpOnly ya fue creada por el backend.
    let user: Usuario;
    try {
      const me = await this.authApi.me().toPromise();
      user = {
        ...me,
        perms: me.perms?.length ? me.perms : res.perms,
        debeCambiarClave: me.debeCambiarClave ?? false
      };
    } catch {
      user = {
        id: res.code,
        code: res.code,
        username: res.username,
        name: res.name,
        role: res.role,
        status: 'activo',
        lastAccess: '',
        phone: '',
        odontologoCodigo: null,
        email: null,
        debeCambiarClave: false,
        perms: res.perms
      };
    }
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    this.userSubject.next(user);
    limpiarTokenLegacy();
  }

  logout(): void {
    limpiarDatosDeSesion();
    this.userSubject.next(null);
  }

  /** Salida completa: invalida la sesión en el servidor (cookie) y limpia el cliente. */
async salir(): Promise<void> {
    try {
      await this.authApi.logout().toPromise();
    } catch {
      // La sesión puede ya no existir; igual se limpia el cliente.
    }
    this.logout();
  }

  refrescar(usuario: Usuario): void {
    localStorage.setItem(USER_KEY, JSON.stringify(usuario));
    this.userSubject.next(usuario);
  }

  private readUser(): Usuario | null {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) {
      return null;
    }
    try {
      const parsed = JSON.parse(raw);
      // Ficha legacy (anterior a la cookie HttpOnly): no guardaba `perms`.
      // Si se acepta, la app se cree logueada pero el PermisoGuard la rebota
      // en bucle hacia el dashboard y deja la pantalla en blanco. Se descarta
      // para que el login vuelva a pedir credenciales y reconstruya la ficha.
      if (!Array.isArray(parsed.perms) || parsed.perms.length === 0) {
        localStorage.removeItem(USER_KEY);
        return null;
      }
      return {
        id: parsed.id ?? parsed.code ?? '',
        code: parsed.code ?? '',
        username: parsed.username ?? '',
        name: parsed.name ?? '',
        role: parsed.role as UsuarioRol,
        status: 'activo',
        lastAccess: '',
        phone: '',
        odontologoCodigo: parsed.odontologoCodigo ?? null,
        email: parsed.email ?? null,
        debeCambiarClave: parsed.debeCambiarClave ?? false,
        perms: Array.isArray(parsed.perms) ? parsed.perms : []
      };
    } catch {
      return null;
    }
  }
}