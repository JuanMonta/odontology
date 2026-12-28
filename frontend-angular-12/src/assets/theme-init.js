/**
 * Aplica el tema guardado antes de que Angular pinte el body (evita parpadeo
 * de tema). Servido como archivo externo para permitir CSP estricta
 * (script-src 'self' sin 'unsafe-inline').
 */
(function () {
  var tema = 'carta';
  try {
    var guardado = localStorage.getItem('saas.clinica.tema');
    if (guardado === 'carta' || guardado === 'clinica' || guardado === 'concourse') {
      tema = guardado;
    }
  } catch (e) {
    // almacenamiento no disponible: tema por defecto
  }
  document.documentElement.setAttribute('data-theme', tema);
})();
