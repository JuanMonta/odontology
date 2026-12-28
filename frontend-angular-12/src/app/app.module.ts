import { NgModule, APP_INITIALIZER } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { HttpClientModule, HTTP_INTERCEPTORS } from '@angular/common/http';
import { FormsModule } from '@angular/forms';

import { AppRoutingModule } from './app-routing.module';
import { AppComponent } from './app.component';
import { MainLayoutModule } from './layouts/main-layout/main-layout.module';
import { WebClientInterceptor } from './core/auth/web-client.interceptor';
import { AuthErrorInterceptor } from './core/auth/auth-error.interceptor';
import { ReauthModalComponent } from './core/auth/reauth-modal/reauth-modal.component';
import { ReconexionInterceptor } from './core/services/reconexion.interceptor';
import { ServerDiscoveryService } from './core/services/server-discovery.service';
import { DesktopGuardService } from './core/services/desktop-guard.service';
import { ThemeService } from './core/services/theme.service';

@NgModule({
  declarations: [
    AppComponent,
    ReauthModalComponent
  ],
  imports: [
    BrowserModule,
    HttpClientModule,
    FormsModule,
    AppRoutingModule,
    MainLayoutModule
  ],
  providers: [
    // Primero en la cadena: ante un corte de red (status 0) busca el servidor en
    // la subred, reescribe la URL y reintenta UNA vez. Va antes de
        // WebClient/AuthError para que el reintento vuelva a pasar por ellos
        // (cabecera web, 401, etc.).
    { provide: HTTP_INTERCEPTORS, useClass: ReconexionInterceptor, multi: true },
    { provide: HTTP_INTERCEPTORS, useClass: WebClientInterceptor, multi: true },
    { provide: HTTP_INTERCEPTORS, useClass: AuthErrorInterceptor, multi: true },
    // Tema visual: instancia el servicio al arrancar para que lea el tema del
    // operador en cuanto inicia sesion. El atributo data-theme ya viene puesto
    // por el script de index.html, asi que aqui no hay destello.
    {
      provide: APP_INITIALIZER,
      useFactory: (tema: ThemeService) => () => tema.iniciar(),
      deps: [ThemeService],
      multi: true
    },
    // Resuelve la base del backend ANTES de arrancar la app: sin esto los
    // servicios usarian el puerto por defecto (8000) en vez del de la matriz.
    {
      provide: APP_INITIALIZER,
      useFactory: (descubrimiento: ServerDiscoveryService) => () => descubrimiento.inicializar(),
      deps: [ServerDiscoveryService],
      multi: true
    },
    // Apaga los comportamientos de navegador (menu contextual, zoom, arrastre de
    // archivos) antes de que se pinte la primera vista, para que la estacion se
    // sienta como una aplicacion de escritorio y no como una pestana mas.
    {
      provide: APP_INITIALIZER,
      useFactory: (guard: DesktopGuardService) => () => guard.instalar(),
      deps: [DesktopGuardService],
      multi: true
    }
  ],
  bootstrap: [AppComponent]
})
export class AppModule { }
