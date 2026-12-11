(function () {
    'use strict';
    var lista = document.getElementById('orden-mi-dia');
    if (!lista) return;
    var origen;
    var marcada;

    function limpiarMarca() {
        if (marcada) marcada.classList.remove('mi-dia-antes', 'mi-dia-despues');
        marcada = null;
    }

    registrarArrastre(lista, '.mi-dia-asa', function (fila) {
        origen = fila;
        fila.classList.add('mi-dia-arrastrada');
    }, function () {
        if (origen) origen.classList.remove('mi-dia-arrastrada');
        origen = null;
        limpiarMarca();
    });

    function mitadSuperior(evento, fila) {
        var limites = fila.getBoundingClientRect();
        return evento.clientY < limites.top + limites.height / 2;
    }

    lista.addEventListener('dragover', function (evento) {
        var fila = evento.target.closest('tr[data-id]');
        if (!origen || !fila) return;
        evento.preventDefault();
        evento.dataTransfer.dropEffect = 'move';
        limpiarMarca();
        marcada = fila;
        fila.classList.add(mitadSuperior(evento, fila) ? 'mi-dia-antes' : 'mi-dia-despues');
    });
    lista.addEventListener('dragleave', function (evento) {
        if (!lista.contains(evento.relatedTarget)) limpiarMarca();
    });
    lista.addEventListener('drop', function (evento) {
        var fila = evento.target.closest('tr[data-id]');
        if (!origen || !fila) return;
        evento.preventDefault();
        limpiarMarca();
        var antesDe = mitadSuperior(evento, fila) ? fila : fila.nextElementSibling;
        if (antesDe === origen || antesDe === origen.nextElementSibling) return;

        var formulario = origen.querySelector('.mi-dia-orden');
        var referencia = document.createElement('input');
        referencia.type = 'hidden';
        referencia.name = 'antesDeId';
        referencia.value = antesDe ? antesDe.dataset.id : '';
        formulario.appendChild(referencia);
        formulario.submit();
    });
})();
