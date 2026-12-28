import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FacturacionRoutingModule } from './facturacion-routing.module';
import { FacturacionPageComponent } from './pages/facturacion-page/facturacion-page.component';

@NgModule({
  declarations: [FacturacionPageComponent],
  imports: [CommonModule, FormsModule, FacturacionRoutingModule],
  exports: [FacturacionPageComponent]
})
export class FacturacionModule { }
