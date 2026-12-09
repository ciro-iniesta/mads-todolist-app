// 025 · Tablero Kanban: mover tareas entre columnas.
//
// Dos formas de mover una tarjeta, que acaban en la misma función mover():
//   - arrastrar y soltar (API de Drag and Drop de HTML5);
//   - los botones "Pendiente / En curso / Hecha" de cada tarjeta
//     (para teclado y móviles, donde el arrastre de HTML5 no funciona).
//
// La interfaz es "optimista": la tarjeta se mueve al momento y se avisa al
// servidor con fetch(). Si el servidor responde con error, vuelve a su sitio.
(function () {
    'use strict';

    var tablero = document.querySelector('.kanban');
    if (!tablero) {
        return;
    }

    var aviso = document.getElementById('kanban-aviso');
    var NOMBRES = { PENDIENTE: 'Pendiente', EN_CURSO: 'En curso', HECHA: 'Hecha' };
    var arrastrada = null;
    var temporizadorAviso = null;

    var listaDe = function (estado) {
        return tablero.querySelector('.kanban-columna__lista[data-estado="' + estado + '"]');
    };

    // Inserta la tarjeta en su lista ordenada por id, el mismo orden que
    // devuelve el servidor: así al recargar la página no "salta" de sitio.
    var insertarOrdenada = function (lista, tarjeta) {
        var id = parseInt(tarjeta.getAttribute('data-id'), 10);
        var tarjetas = lista.querySelectorAll('.kanban-tarjeta');
        for (var i = 0; i < tarjetas.length; i++) {
            if (parseInt(tarjetas[i].getAttribute('data-id'), 10) > id) {
                lista.insertBefore(tarjeta, tarjetas[i]);
                return;
            }
        }
        lista.appendChild(tarjeta);
    };

    var actualizarContadores = function () {
        tablero.querySelectorAll('.kanban-columna').forEach(function (columna) {
            var total = columna.querySelectorAll('.kanban-tarjeta').length;
            columna.querySelector('.kanban-columna__contador').textContent = total;
            columna.classList.toggle('kanban-columna--vacia', total === 0);
        });
    };

    var mostrarAviso = function (texto, esError) {
        aviso.textContent = texto;
        aviso.classList.toggle('kanban-aviso--error', !!esError);
        aviso.hidden = false;
        clearTimeout(temporizadorAviso);
        temporizadorAviso = setTimeout(function () {
            aviso.hidden = true;
        }, 2500);
    };

    var aplicarEstado = function (tarjeta, estado) {
        tarjeta.setAttribute('data-estado', estado);
        tarjeta.classList.toggle('kanban-tarjeta--hecha', estado === 'HECHA');
    };

    var mover = function (tarjeta, nuevoEstado) {
        if (!tarjeta) {
            return;
        }
        var estadoAnterior = tarjeta.getAttribute('data-estado');
        if (nuevoEstado === estadoAnterior) {
            return;
        }

        // 1. Movemos la tarjeta al momento (interfaz optimista).
        insertarOrdenada(listaDe(nuevoEstado), tarjeta);
        aplicarEstado(tarjeta, nuevoEstado);
        actualizarContadores();
        tarjeta.classList.add('kanban-tarjeta--guardando');

        // 2. Avisamos al servidor (POST /tareas/{id}/estado, como un formulario).
        var datos = new URLSearchParams();
        datos.append('estado', nuevoEstado);

        fetch('/tareas/' + tarjeta.getAttribute('data-id') + '/estado', {
            method: 'POST',
            body: datos,
            credentials: 'same-origin',
            headers: { 'Accept': 'application/json' }
        })
            .then(function (respuesta) {
                if (!respuesta.ok) {
                    throw new Error('HTTP ' + respuesta.status);
                }
                return respuesta.json();
            })
            .then(function (tarea) {
                aplicarEstado(tarjeta, tarea.estado);
                mostrarAviso('Tarea movida a «' + NOMBRES[tarea.estado] + '»', false);
            })
            .catch(function () {
                // 3. Si falla, la devolvemos a su columna y avisamos.
                insertarOrdenada(listaDe(estadoAnterior), tarjeta);
                aplicarEstado(tarjeta, estadoAnterior);
                actualizarContadores();
                mostrarAviso('No se ha podido mover la tarea. Inténtalo de nuevo.', true);
            })
            .then(function () {
                tarjeta.classList.remove('kanban-tarjeta--guardando');
            });
    };

    // --- Arrastrar y soltar --------------------------------------------------
    tablero.addEventListener('dragstart', function (e) {
        var tarjeta = e.target.closest ? e.target.closest('.kanban-tarjeta') : null;
        if (!tarjeta) {
            return;
        }
        arrastrada = tarjeta;
        tarjeta.classList.add('kanban-tarjeta--arrastrando');
        e.dataTransfer.effectAllowed = 'move';
        // Firefox no inicia el arrastre si no se guarda algún dato.
        e.dataTransfer.setData('text/plain', tarjeta.getAttribute('data-id'));
    });

    tablero.addEventListener('dragend', function () {
        if (arrastrada) {
            arrastrada.classList.remove('kanban-tarjeta--arrastrando');
        }
        arrastrada = null;
        tablero.querySelectorAll('.kanban-columna--destino').forEach(function (c) {
            c.classList.remove('kanban-columna--destino');
        });
    });

    tablero.querySelectorAll('.kanban-columna').forEach(function (columna) {
        columna.addEventListener('dragover', function (e) {
            if (!arrastrada) {
                return;
            }
            e.preventDefault(); // sin esto el navegador no permite soltar aquí
            e.dataTransfer.dropEffect = 'move';
            columna.classList.add('kanban-columna--destino');
        });

        columna.addEventListener('dragleave', function (e) {
            if (!columna.contains(e.relatedTarget)) {
                columna.classList.remove('kanban-columna--destino');
            }
        });

        columna.addEventListener('drop', function (e) {
            e.preventDefault();
            columna.classList.remove('kanban-columna--destino');
            if (arrastrada) {
                mover(arrastrada, columna.getAttribute('data-estado'));
            }
        });
    });

    // --- Botones "mover a" ---------------------------------------------------
    tablero.addEventListener('click', function (e) {
        var boton = e.target.closest ? e.target.closest('[data-mover]') : null;
        if (boton) {
            mover(boton.closest('.kanban-tarjeta'), boton.getAttribute('data-mover'));
        }
    });

    actualizarContadores();
})();
