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
function basePorDefecto(): string {
  try {
    const path = window.location.pathname;
    if (path === '/app' || path.startsWith('/app/')) {
      return '/api/v1';
    }
  } catch { /* sin window o URL rara: modo local */ }
  return `http://localhost:${MATRIZ_PUERTOS[0]}/api/v1`;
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
    if (qp) { localStorage.setItem(STORAGE_KEY, qp); return qp; }
  } catch {}
  return readStored() || DEFAULT_BASE;
})();

/** Re-lee la base persistida y actualiza el live binding. */
export function refrescarApiBase(): string {
  const v = readStored();
  if (v) { API_BASE = v; }
  return API_BASE;
}

export function getApiBase(): string {
  try {
    const v = localStorage.getItem(STORAGE_KEY);
    return v || API_BASE;
  } catch { return API_BASE; }
}
export function setApiBase(base: string): void {
  try { localStorage.setItem(STORAGE_KEY, base); } catch {}
}
export const IP_SIMULADA = '192.68.1.2';
