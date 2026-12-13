(() => {
    const dialogo = document.querySelector('.dialogo-app');
    const contenido = dialogo.querySelector('.dialogo-contenido');
    const error = dialogo.querySelector('.dialogo-error');
    let origen;
    function abrir(control, titulo) {
        origen = control;
        dialogo.querySelector('h2').textContent = titulo;
        contenido.replaceChildren();
        error.hidden = true;
        dialogo.showModal();
    }
    function boton(texto, estilo) {
        const elemento = document.createElement('button');
        elemento.type = 'button';
        elemento.className = 'btn ' + estilo;
        elemento.textContent = texto;
        return elemento;
    }
    dialogo.querySelector('.cerrar-dialogo').onclick = () => dialogo.close();
    dialogo.addEventListener('close', () => origen?.focus());
    function confirmar(control, ejecutar) {
        abrir(control, '¿' + control.dataset.confirmar + '?');
        const mensaje = document.createElement('p');
        mensaje.textContent = control.dataset.descripcion;
        const acciones = document.createElement('div');
        acciones.className = 'dialogo-acciones';
        const cancelar = boton('Cancelar', 'btn-light');
        const aceptar = boton(control.dataset.confirmar, 'btn-danger');
        cancelar.onclick = () => dialogo.close();
        aceptar.onclick = async () => {
            aceptar.disabled = true;
            try {
                await ejecutar();
            } catch {
                error.textContent = 'No se pudo completar la acción. Vuelve a intentarlo.';
                error.hidden = false;
                aceptar.disabled = false;
            }
        };
        acciones.append(cancelar, aceptar);
        contenido.append(mensaje, acciones);
        cancelar.focus();
    }
    document.addEventListener('submit', event => {
        const form = event.target;
        if (!form.matches('form[data-confirmar]')) return;
        event.preventDefault();
        confirmar(form, () => form.submit());
        origen = event.submitter || form;
    });
    document.addEventListener('click', async event => {
        const control = event.target.closest('[data-formulario],button[data-eliminar]');
        if (!control || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        if (control.dataset.eliminar) {
            confirmar(control, async () => {
                const respuesta = await fetch(control.dataset.eliminar, {method: 'DELETE'});
                if (!respuesta.ok || respuesta.redirected) throw new Error();
                location.reload();
            });
            return;
        }
        abrir(control, control.dataset.formulario);
        contenido.textContent = 'Cargando formulario…';
        try {
            const respuesta = await fetch(control.href);
            if (!dialogo.open || origen !== control) return;
            const pagina = new DOMParser().parseFromString(await respuesta.text(), 'text/html');
            const form = pagina.querySelector('.espacio-formulario form');
            if (!respuesta.ok || !form) throw new Error();
            const cancelar = form.querySelector('a.btn');
            if (cancelar) cancelar.onclick = e => { e.preventDefault(); dialogo.close(); };
            contenido.replaceChildren(form);
            form.querySelector('input:not([type=hidden])')?.focus();
        } catch {
            if (dialogo.open && origen === control) location.assign(control.href);
        }
    });
})();
