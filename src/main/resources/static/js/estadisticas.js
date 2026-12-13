// 033 · Gráficos de la página de estadísticas con Chart.js.
// Los datos NO se repiten aquí: se leen de las tablas accesibles (.sr-only) y de la
// leyenda que pinta el servidor. Si Chart.js no carga, los números siguen en la página.
(function () {
    'use strict';

    // El desplegable de equipo cambia de equipo al elegirlo (sin JS hay un botón "Ver")
    var selector = document.getElementById('equipo');
    if (selector) {
        selector.addEventListener('change', function () { selector.form.submit(); });
    }

    if (typeof Chart === 'undefined') {
        return;
    }

    // Mismos colores que el resto de la app (variables de app.css)
    var css = getComputedStyle(document.documentElement);
    function variable(nombre, porDefecto) {
        return css.getPropertyValue(nombre).trim() || porDefecto;
    }
    var PRIMARIO = variable('--color-primario', '#4f46e5');
    var ACENTO = variable('--color-acento', '#7c3aed');
    var TEXTO_SUAVE = variable('--color-texto-suave', '#64748b');
    var COLORES_PRIORIDAD = [variable('--color-error', '#dc2626'), '#f59e0b', '#94a3b8'];

    Chart.defaults.font.family = variable('--fuente', 'system-ui, sans-serif');
    Chart.defaults.color = TEXTO_SUAVE;

    var TOOLTIP = {
        backgroundColor: '#1e293b',
        padding: 10,
        cornerRadius: 8,
        displayColors: false,
        titleFont: { weight: '600' }
    };

    function leerDatos(idContenedor) {
        var filas = document.querySelectorAll('#' + idContenedor + ' [data-valor]');
        return {
            etiquetas: Array.prototype.map.call(filas, function (f) { return f.dataset.etiqueta; }),
            valores: Array.prototype.map.call(filas, function (f) { return Number(f.dataset.valor); })
        };
    }

    function graficoBarras(idCanvas, idDatos, horizontal) {
        var canvas = document.getElementById(idCanvas);
        if (!canvas) { return; }
        var datos = leerDatos(idDatos);

        // Degradado índigo → violeta, como los botones de la app
        var caja = canvas.parentNode;
        var ctx = canvas.getContext('2d');
        var degradado = horizontal
            ? ctx.createLinearGradient(0, 0, caja.clientWidth || 600, 0)
            : ctx.createLinearGradient(0, caja.clientHeight || 260, 0, 0);
        degradado.addColorStop(0, PRIMARIO);
        degradado.addColorStop(1, ACENTO);

        var ejeValor = {
            beginAtZero: true,
            ticks: { precision: 0 },              // solo números enteros: son tareas
            grid: { color: '#eef2f7' },
            border: { display: false }
        };
        var ejeCategoria = { grid: { display: false }, border: { display: false } };

        new Chart(canvas, {
            type: 'bar',
            data: {
                labels: datos.etiquetas,
                datasets: [{
                    label: 'Completadas',
                    data: datos.valores,
                    backgroundColor: degradado,
                    hoverBackgroundColor: ACENTO,
                    borderRadius: 8,
                    borderSkipped: false,
                    maxBarThickness: horizontal ? 28 : 44
                }]
            },
            options: {
                indexAxis: horizontal ? 'y' : 'x',
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false }, tooltip: TOOLTIP },
                scales: horizontal ? { x: ejeValor, y: ejeCategoria } : { x: ejeCategoria, y: ejeValor }
            }
        });
    }

    function graficoCircular(idCanvas, idDatos) {
        var canvas = document.getElementById(idCanvas);
        if (!canvas) { return; }
        var datos = leerDatos(idDatos);

        new Chart(canvas, {
            type: 'doughnut',
            data: {
                labels: datos.etiquetas,
                datasets: [{
                    data: datos.valores,
                    backgroundColor: COLORES_PRIORIDAD,
                    borderColor: '#fff',
                    borderWidth: 3,
                    hoverOffset: 6
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '70%',
                // La leyenda ya está en el HTML (con los números)
                plugins: { legend: { display: false }, tooltip: TOOLTIP }
            }
        });
    }

    graficoBarras('grafico-dias', 'datos-dias', false);
    graficoCircular('grafico-prioridad', 'datos-prioridad');
    graficoBarras('grafico-miembros', 'datos-miembros', true);
})();