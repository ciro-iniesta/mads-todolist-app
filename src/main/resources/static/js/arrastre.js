// El elemento que se arrastra puede ser la tarjeta o un asa de su fila.
function registrarArrastre(contenedor, selector, alIniciar, alTerminar) {
    contenedor.addEventListener('dragstart', function (evento) {
        var asa = evento.target.closest(selector);
        if (!asa) return;
        var elemento = asa.closest('[data-id]');
        evento.dataTransfer.effectAllowed = 'move';
        evento.dataTransfer.setData('text/plain', elemento.dataset.id);
        alIniciar(elemento);
    });
    contenedor.addEventListener('dragend', alTerminar);
}
