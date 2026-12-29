/**
 * Base URL del backend REST de la clínica (Spring Boot).
 * En la SPA servida por Spring bajo /app/ el default es /api/v1 relativo al
 * mismo origen: la URL del servidor puede cambiar sin build ni re-login.
 * Fuera de ese contexto (web local/ng serve) se conserva el descubrimiento
 * 4 canales: 1) memoria (localStorage saas_api_base) ->
 * 2) matriz 8001-8010 + 8100-8900 step 100 en 192.68.1.2 (+ localhost para simular) ->
 * 3) QR (GET /api/v1/server/qr) -> 4) manual (diálogo IP:puerto).
 * ?apiBase= y localStorage siguen siendo override; API_BASE es el default.
 */
const STORAGE_KEY = 'saas_api_base';

/**
 * Puertos que sondea el descubrimiento (canal 2 de ServerDiscoveryService) y
 * que ademas consume el selector de conexion manual. Unica fuente de verdad:
 * no debe repetirse en otros archivos ni salirse de esta lista.
 */
export const MATRIZ_PUERTOS = [
  8001, 8002, 8003, 8004, 8005, 8006, 8007, 8008, 8009, 8010,
  8100, 8200, 8300, 8400, 8500, 8600, 8700, 8800, 8900
];

/**
 * Fallback por defecto: bajo /app/ es relativo al mismo origen; en contexto
 * local/ng serve se deriva del primer puerto de la matriz para que no diverja
 * de lo que la app realmente sondea.
 */
function enSpaApp(): boolean {
  try {
    const path = window.location.pathname;
    return path === '/app' || path.startsWith('/app/');
  } catch { /* sin window o URL rara: modo local */ }
  return false;
}

/** La SPA se sirve bajo /app/ (Spring o proxy de la Estacion). */
export function esSpaEnApp(): boolean { return enSpaApp(); }

function basePorDefecto(): string {
  if (enSpaApp()) {
    return '/api/v1';
  }
  return `http://localhost:${MATRIZ_PUERTOS[0]}/api/v1`;
}

// Helper: detecta si una URL apunta a una red privada/no enrutable
export function esPrivateIP(url: string): boolean {
  try {
    const hostname = new URL(url).hostname;
    return /^(10\.\d{1,3}\.\d{1,3}\.\d{1,3}|172\.1[6-9]\.\d{1,3}\.\d{1,3}|172\.2[0-9]\.\d{1,3}\.\d{1,3}|172\.3[01]\.\d{1,3}\.\d{1,3}|192\.168\.\d{1,3}\.\d{1,3}|169\.254\.\d{1,3}\.\d{1,3})$/.test(hostname);
  } catch {
    return false;
  }
}

// Bajo /app/ el backend se alcanza por el mismo origen (/api/v1): una IP
// privada absoluta la bloquearia el navegador (PNA) o romperia la cookie.
function ignorarBaseAbsoluta(base: string): boolean {
  return enSpaApp() && esPrivateIP(base);
}

const DEFAULT_BASE = basePorDefecto();

function readStored(): string | null {
  try { return localStorage.getItem(STORAGE_KEY); } catch { return null; }
}

// `let` (no `const`): los imports son live bindings, asi que al reasignarlo
// durante el arranque (APP_INITIALIZER) todos los servicios que lo usan en sus
// metodos pasan a apuntar al puerto real del servidor.
export let API_BASE: string = (() => {
  try {
    const qp = new URLSearchParams(window.location.search).get('apiBase');
    // Si viene por ?apiBase= pero es IP privada, ignórala y usa el default
    if (qp && ignorarBaseAbsoluta(qp)) {
      return DEFAULT_BASE;
    }
    if (qp) { localStorage.setItem(STORAGE_KEY, qp); return qp; }
  } catch {}
  const stored = readStored();
  // Si hay algo guardado pero es IP privada, usa el default para que la app funcione
  if (stored && ignorarBaseAbsoluta(stored)) {
    return DEFAULT_BASE;
  }
  return stored || DEFAULT_BASE;
})();

/** Re-lee la base persistida y actualiza el live binding. */
export function refrescarApiBase(): string {
  const v = readStored();
  // Mismo blindaje que el arranque: una IP privada guardada/enviada por la
  // Estacion no debe saltarse el proxy same-origin de /app/.
  if (v && !ignorarBaseAbsoluta(v)) { API_BASE = v; }
  return API_BASE;
}

export function getApiBase(): string {
  try {
    const v = localStorage.getItem(STORAGE_KEY);
    return (v && !ignorarBaseAbsoluta(v)) ? v : API_BASE;
  } catch { return API_BASE; }
}
export function setApiBase(base: string): void {
  if (ignorarBaseAbsoluta(base)) { return; }
  try { localStorage.setItem(STORAGE_KEY, base); } catch {}
}
export const IP_SIMULADA = '192.68.1.2';
