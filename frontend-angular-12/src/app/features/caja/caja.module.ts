import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CajaRoutingModule } from './caja-routing.module';
import { CajaPageComponent } from './pages/caja-page/caja-page.component';
import { SharedModule } from '../../shared/ui/shared.module';

@NgModule({
  declarations: [CajaPageComponent],
  imports: [CommonModule, FormsModule, CajaRoutingModule, SharedModule],
  exports: [CajaPageComponent]
})
export class CajaModule { }
