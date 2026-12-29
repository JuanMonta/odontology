import { Injectable } from '@angular/core';
import {
  HttpClient,
  HttpErrorResponse,
  HttpEvent,
  HttpHandler,
  HttpInterceptor,
  HttpRequest
} from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, throwError } from 'rxjs';
import { catchError, mergeMap } from 'rxjs/operators';
import { API_BASE } from '../config/api.config';
import { APP_ROUTES } from '../config/app-routes';
import { AuthStore } from './auth.store';
import { ReauthService } from './reauth.service';

/**
 * Ante 401 (sesión vencida o inválida) abre el prompt de reinicio de sesión en
  * lugar de navegar: la vista queda viva detrás del difuminado para no perder el
  * registro sin guardar. Si el usuario re-ingresa, la petición original se
  * re-dispara (la cookie HttpOnly viaja automática); si cancela, se limpia la
  * sesión y se vuelve al login.
 */
@Injectable()
export class AuthErrorInterceptor implements HttpInterceptor {
  private readonly promptAbierto = new Set<string>();
  private redirigidoPorReemplazo = false;

  constructor(
    private readonly auth: AuthStore,
    private readonly reauth: ReauthService,
    private readonly http: HttpClient,
    private readonly router: Router
  ) {}

  intercept(req: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
    return next.handle(req).pipe(
      catchError((err: HttpErrorResponse) => {
        const esApi = req.url.startsWith(API_BASE);
        const esLogin = req.url.includes('/auth/login');
        const esLogout = req.url.includes('/auth/logout');
        // /health es publico: un 401 ahi indica un problema del proxy/servidor,
        // no una sesion vencida, y no debe abrir el prompt de reingreso.
        const esHealth = req.url.includes('/health');
        const sesionActiva = this.auth.isLoggedIn();
        const enLogin = this.router.url.startsWith(APP_ROUTES.login);
        if (err.status === 401 && esApi && !esLogin && !esLogout && !esHealth && sesionActiva && !enLogin) {
          if (this.esSesionReemplazada(err)) {
            return this.bouncePorReemplazo(err);
          }
          return this.relogin(req, err);
        }
        return throwError(err);
      })
    );
  }

  /** La sesión vigente pasó a otra estación: no hay prompt de reingreso (sería
   *  un bucle); se limpia la sesión y se vuelve al login con el aviso. */
  private esSesionReemplazada(err: HttpErrorResponse): boolean {
    if (this.redirigidoPorReemplazo) {
      return false;
    }
    return !!(err.error && typeof err.error === 'object' && (err.error as { error?: string }).error === 'SESION_REEMPLAZADA');
  }

  private bouncePorReemplazo(err: HttpErrorResponse): Observable<HttpEvent<unknown>> {
      this.redirigidoPorReemplazo = true;
      void this.auth.salir().then(() => {
        const cuando = (err.error as { reemplazadaEn?: string })?.reemplazadaEn ?? '';
        const q = cuando ? `&cuando=${encodeURIComponent(cuando)}` : '';
        // La SPA web se monta en /app/; /login (sin prefijo) no existe en el servidor.
        window.location.assign(`/app/login?motivo=reemplazada${q}`);
      });
      return throwError(err);
    }

  private relogin(req: HttpRequest<unknown>, err: HttpErrorResponse): Observable<HttpEvent<unknown>> {
    const id = req.urlWithParams;
    this.promptAbierto.add(id);
    this.reauth.iniciar();

    return this.reauth.esperarResultado().pipe(
      mergeMap(resultado => {
        this.promptAbierto.delete(id);
        if (resultado === 'ok') {
          // Re-entra por HttpClient: la cookie HttpOnly viaja automática.
                    return this.http.request(req.method, req.url, {
            body: req.body,
            params: req.params,
            headers: req.headers,
            responseType: req.responseType as 'json' | 'text' | 'arraybuffer' | 'blob'
          });
        }
        this.auth.salir().then(() => window.location.assign('/app/login'));
                return throwError(err);
      })
    );
  }
}