// 029 · Pantalla "Verifica tu correo".
//
// Mejora progresiva: sin JavaScript la página muestra un campo de texto
// normal para el código y funciona igual. Con JavaScript:
//   - ese campo se oculta y se sustituye por 6 cajas, una por dígito;
//   - al escribir salta sola a la siguiente caja, y con Retroceso vuelve;
//   - se puede pegar el código entero (o que el móvil lo autocomplete);
//   - al completar los 6 dígitos el formulario se envía solo;
//   - una cuenta atrás muestra cuánto le queda al código.
(function () {
    'use strict';

    var NUM_DIGITOS = 6;

    // --- Cajas del código ---------------------------------------------------
    var formulario = document.getElementById('form-verificacion');
    var campo = document.getElementById('codigo');

    if (formulario && campo) {
        var respaldo = campo.closest('.otp-respaldo');
        var contenedor = document.createElement('div');
        var cajas = [];
        var enviado = false;

        contenedor.className = 'otp';
        if (formulario.getAttribute('data-error') === 'true') {
            contenedor.className += ' otp--error';
        }
        contenedor.setAttribute('role', 'group');
        contenedor.setAttribute('aria-label', 'Código de verificación de 6 dígitos');

        for (var i = 0; i < NUM_DIGITOS; i++) {
            var caja = document.createElement('input');
            caja.type = 'text';
            caja.inputMode = 'numeric';
            caja.className = 'otp__caja';
            caja.setAttribute('aria-label', 'Dígito ' + (i + 1) + ' de ' + NUM_DIGITOS);
            // Solo la primera recibe el autocompletado del móvil (código entero).
            caja.autocomplete = i === 0 ? 'one-time-code' : 'off';
            cajas.push(caja);
            contenedor.appendChild(caja);
        }

        // El campo original sigue en el formulario (oculto): es el que se envía.
        respaldo.style.display = 'none';
        campo.removeAttribute('required');
        respaldo.parentNode.insertBefore(contenedor, respaldo);

        // Copia las cajas al campo oculto y envía si ya están los 6 dígitos.
        var sincronizar = function () {
            var codigo = '';
            cajas.forEach(function (c) {
                codigo += c.value;
                c.classList.toggle('otp__caja--llena', c.value !== '');
            });
            campo.value = codigo;
            if (codigo.length === NUM_DIGITOS && !enviado) {
                enviado = true;
                formulario.submit();
            }
        };

        // Reparte una cadena de dígitos por las cajas a partir de "desde".
        var repartir = function (digitos, desde) {
            for (var j = 0; j < digitos.length && desde + j < NUM_DIGITOS; j++) {
                cajas[desde + j].value = digitos.charAt(j);
            }
            var siguiente = Math.min(desde + digitos.length, NUM_DIGITOS - 1);
            cajas[siguiente].focus();
            sincronizar();
        };

        cajas.forEach(function (caja, indice) {
            caja.addEventListener('input', function () {
                contenedor.classList.remove('otp--error');
                var digitos = caja.value.replace(/\D/g, '');
                caja.value = '';
                if (digitos.length > 0) {
                    // Más de un dígito: autocompletado del móvil o escritura rápida.
                    repartir(digitos, indice);
                } else {
                    sincronizar();
                }
            });

            caja.addEventListener('keydown', function (e) {
                if (e.key === 'Backspace' && caja.value === '' && indice > 0) {
                    cajas[indice - 1].value = '';
                    cajas[indice - 1].focus();
                    sincronizar();
                    e.preventDefault();
                } else if (e.key === 'ArrowLeft' && indice > 0) {
                    cajas[indice - 1].focus();
                    e.preventDefault();
                } else if (e.key === 'ArrowRight' && indice < NUM_DIGITOS - 1) {
                    cajas[indice + 1].focus();
                    e.preventDefault();
                }
            });

            caja.addEventListener('paste', function (e) {
                var texto = (e.clipboardData || window.clipboardData).getData('text');
                var digitos = texto.replace(/\D/g, '');
                if (digitos.length > 0) {
                    e.preventDefault();
                    repartir(digitos, indice);
                }
            });

            caja.addEventListener('focus', function () {
                caja.select();
            });
        });

        cajas[0].focus();
    }

    // --- Cuenta atrás -------------------------------------------------------
    var cuenta = document.getElementById('cuenta-atras');

    if (cuenta) {
        var restantes = parseInt(cuenta.getAttribute('data-segundos'), 10) || 0;
        var botonReenviar = document.getElementById('btn-reenviar');

        var dosCifras = function (n) {
            return (n < 10 ? '0' : '') + n;
        };

        var pintar = function () {
            if (restantes > 0) {
                cuenta.innerHTML = 'El código caduca en <strong>'
                    + dosCifras(Math.floor(restantes / 60)) + ':'
                    + dosCifras(restantes % 60) + '</strong>';
            } else {
                cuenta.classList.add('verif-cuenta--caducada');
                cuenta.innerHTML = '<strong>El código ha caducado.</strong> Pide uno nuevo.';
                if (botonReenviar) {
                    botonReenviar.classList.add('btn-auth-secundario--destacado');
                }
            }
        };

        pintar();
        var temporizador = setInterval(function () {
            restantes--;
            pintar();
            if (restantes <= 0) {
                clearInterval(temporizador);
            }
        }, 1000);
    }
})();
