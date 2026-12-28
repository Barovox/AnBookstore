(() => {
  'use strict';
  document.addEventListener('submit', (event) => {
    const form = event.target;
    if (!(form instanceof HTMLFormElement) || event.defaultPrevented) return;
    if (form.dataset.confirm && !form.dataset.confirmed) {
      event.preventDefault();
      const message = document.getElementById('confirmModalMessage');
      const yes = document.getElementById('confirmModalYes');
      const modalElement = document.getElementById('confirmModal');
      if (!message || !yes || !modalElement || !window.bootstrap) {
        if (window.confirm(form.dataset.confirm)) { form.dataset.confirmed = 'true'; form.requestSubmit(); }
        return;
      }
      message.textContent = form.dataset.confirm;
      yes.onclick = () => { form.dataset.confirmed = 'true'; bootstrap.Modal.getOrCreateInstance(modalElement).hide(); form.requestSubmit(); };
      bootstrap.Modal.getOrCreateInstance(modalElement).show();
      return;
    }
    const submitter = event.submitter;
    if (submitter && submitter.dataset.allowRepeat === 'true') return;
    const button = submitter || form.querySelector('button[type="submit"],input[type="submit"]');
    if (button) { button.disabled = true; if (button.tagName === 'BUTTON') { button.dataset.originalText = button.textContent; button.textContent = 'Processing...'; } }
  });
})();
