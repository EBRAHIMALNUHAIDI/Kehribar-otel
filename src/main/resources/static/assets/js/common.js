/* Shared helpers for all pages. */
(function () {
    'use strict';

    // If a photo file is missing, show the local fallback picture instead of a broken icon.
    const FALLBACK_IMAGE = '/assets/images/yedek-gorsel.jpg';
    document.addEventListener('error', function (event) {
        const image = event.target;
        if (image instanceof HTMLImageElement && !image.dataset.fallback) {
            image.dataset.fallback = 'true';
            image.src = FALLBACK_IMAGE;
        }
    }, true);

    const moneyFormat = new Intl.NumberFormat('tr-TR', {
        style: 'currency', currency: 'TRY', minimumFractionDigits: 0, maximumFractionDigits: 2
    });
    const longDate = new Intl.DateTimeFormat('tr-TR', {day: 'numeric', month: 'long', year: 'numeric'});
    const shortDate = new Intl.DateTimeFormat('tr-TR', {day: 'numeric', month: 'long'});
    const fullDate = new Intl.DateTimeFormat('tr-TR', {day: 'numeric', month: 'long', year: 'numeric', weekday: 'long'});
    const monthName = new Intl.DateTimeFormat('tr-TR', {month: 'long', year: 'numeric'});

    /** "2026-05-01" becomes a local Date without any time zone shift. */
    function parseDate(text) {
        const parts = text.split('-').map(Number);
        return new Date(parts[0], parts[1] - 1, parts[2] || 1);
    }

    function toIso(date) {
        const two = function (n) { return String(n).padStart(2, '0'); };
        return date.getFullYear() + '-' + two(date.getMonth() + 1) + '-' + two(date.getDate());
    }

    function addDays(date, days) {
        return new Date(date.getFullYear(), date.getMonth(), date.getDate() + days);
    }

    function nightsBetween(from, to) {
        return Math.round((to - from) / 86400000);
    }

    /** Creates an element. Text is always set as text, so guest input can never run as HTML. */
    function el(tag, attributes, ...children) {
        const node = document.createElement(tag);
        for (const [name, value] of Object.entries(attributes || {})) {
            if (value === null || value === undefined || value === false) {
                continue;
            }
            if (name === 'class') {
                node.className = value;
            } else if (name === 'onclick') {
                node.addEventListener('click', value);
            } else {
                node.setAttribute(name, value === true ? '' : value);
            }
        }
        for (const child of children.flat()) {
            if (child !== null && child !== undefined) {
                node.append(child);
            }
        }
        return node;
    }

    /** Fills a <dl> from [label, value] pairs. */
    function fillDetails(list, pairs) {
        list.replaceChildren(...pairs.map(function (pair) {
            return el('div', {}, el('dt', {}, pair[0]), el('dd', {}, pair[1]));
        }));
    }

    async function api(url, body) {
        const options = body === undefined ? {} : {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify(body)
        };
        let response;
        try {
            response = await fetch(url, options);
        } catch (networkError) {
            throw Object.assign(new Error('Sunucuya ulaşılamadı. Uygulamanın çalıştığını kontrol edin.'), {fields: {}});
        }
        const data = await response.json().catch(function () { return null; });
        if (!response.ok) {
            const message = data && data.message ? data.message : 'İşlem tamamlanamadı. Sayfayı yenileyip tekrar deneyin.';
            throw Object.assign(new Error(message), {fields: (data && data.fields) || {}});
        }
        return data;
    }

    function clearErrors(form) {
        form.querySelectorAll('[data-error]').forEach(function (node) { node.textContent = ''; });
        form.querySelectorAll('[aria-invalid]').forEach(function (node) { node.removeAttribute('aria-invalid'); });
        form.querySelector('.form-error').textContent = '';
    }

    /** Shows server messages next to their fields; anything without a field goes to the bottom. */
    function showErrors(form, error) {
        let firstInput = null;
        const unplaced = [];
        for (const [field, message] of Object.entries(error.fields || {})) {
            const target = form.querySelector('[data-error="' + field + '"]');
            if (!target) {
                unplaced.push(message);
                continue;
            }
            target.textContent = message;
            const input = target.parentElement.querySelector('input');
            if (input) {
                input.setAttribute('aria-invalid', 'true');
                firstInput = firstInput || input;
            }
        }
        form.querySelector('.form-error').textContent = unplaced.length ? unplaced.join(' ') : error.message;
        if (firstInput) {
            firstInput.focus();
        }
    }

    let toastTimer = null;
    function toast(message) {
        let node = document.querySelector('.toast');
        if (!node) {
            node = el('div', {class: 'toast', role: 'status'});
            document.body.append(node);
        }
        node.textContent = message;
        node.classList.add('is-visible');
        clearTimeout(toastTimer);
        toastTimer = setTimeout(function () { node.classList.remove('is-visible'); }, 5000);
    }

    document.addEventListener('click', function (event) {
        if (event.target.closest('[data-close]')) {
            event.target.closest('dialog').close();
        }
    });

    window.Otel = {
        money: function (value) { return moneyFormat.format(value); },
        longDate: function (d) { return longDate.format(d); },
        shortDate: function (d) { return shortDate.format(d); },
        fullDate: function (d) { return fullDate.format(d); },
        monthName: function (d) { return monthName.format(d); },
        parseDate, toIso, addDays, nightsBetween, el, fillDetails, api, clearErrors, showErrors, toast
    };
})();
