import { Injectable } from '@angular/core';
import { HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Observable } from 'rxjs';

/**
 * Marca las peticiones del SPA para que el backend no devuelva el JWT en el
 * body del login. El token viaja en la cookie HttpOnly {@code SAAS_SESSION}.
 */
@Injectable()
export class WebClientInterceptor implements HttpInterceptor {
  intercept(req: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
    return next.handle(req.clone({ setHeaders: { 'X-SaaS-Client': 'web' } }));
  }
}