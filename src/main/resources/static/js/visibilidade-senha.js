(() => {
  const preparados = new WeakSet();

  function inicializar(raiz = document) {
    for (const botao of raiz.querySelectorAll('[data-visibilidade-senha]')) {
      if (preparados.has(botao)) continue;
      const campo = document.getElementById(botao.getAttribute('aria-controls'));
      if (!campo) continue;

      function mostrar(visivel) {
        campo.type = visivel ? 'text' : 'password';
        botao.setAttribute('aria-pressed', String(visivel));
        botao.setAttribute('aria-label', visivel ? 'Ocultar senha' : 'Mostrar senha');
      }

      if (!botao.querySelector('svg')) {
        botao.innerHTML = `
          <svg aria-hidden="true" viewBox="0 0 24 24">
            <path d="M2 12s4-6 10-6 10 6 10 6-4 6-10 6S2 12 2 12Z"></path>
            <circle cx="12" cy="12" r="3"></circle>
            <path class="olho-risco" d="M3 21 21 3"></path>
          </svg>`;
      }
      preparados.add(botao);
      botao.hidden = false;
      botao.addEventListener('click', () => mostrar(campo.type === 'password'));
      campo.form?.addEventListener('reset', () => mostrar(false));
    }
  }

  window.FirmaVisibilidadeSenha = Object.freeze({ inicializar });
  inicializar();
})();
