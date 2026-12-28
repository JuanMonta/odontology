export type ConfigSection = 'clinica' | 'agenda' | 'pagos' | 'sistema' | 'roles' | 'respaldo';

export interface ClinicaSettings {
  nombre: string;
  ruc: string;
  direccion: string;
  telefono: string;
  email: string;
  horarioInicio: string;
  horarioFin: string;
  duracionCita: number;
  toleranciaRetraso: number;
  diasAtencion: string[];
  moneda: 'USD';
  formatoFecha: string;
  recordatorioCitas: boolean;
  notificacionUrgente: boolean;
  avisoVencimiento: boolean;
}

export interface ConfigSectionMeta {
  id: ConfigSection;
  label: string;
  sub: string;
}
