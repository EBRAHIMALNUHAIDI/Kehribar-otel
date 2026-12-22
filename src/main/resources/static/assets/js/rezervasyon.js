/* Customer booking page: photo picker, Turkish range calendar, live price and stock. */
(function () {
    'use strict';
    const O = window.Otel;
    const MAX_NIGHTS = 30;
    const MAX_DAYS_AHEAD = 365;
    const WEEKDAYS = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz'];

    const $ = function (id) { return document.getElementById(id); };
    const form = $('bookingForm');
    const select = $('roomType');
    const calendar = $('calendar');
    const checkInButton = $('checkInButton');
    const checkOutButton = $('checkOutButton');
    const today = O.parseDate(document.body.dataset.today);

    const state = {
        checkIn: O.addDays(today, 1),
        checkOut: O.addDays(today, 3),
        guests: 2,
        availability: new Map(),
        month: null,
        picking: 'in',
        request: 0
    };

    document.querySelectorAll('[data-money]').forEach(function (node) {
        node.textContent = O.money(Number(node.dataset.money));
    });

    /* ---------- Room type ---------- */

    function selectedType() {
        const data = select.selectedOptions[0].dataset;
        return {
            id: Number(select.value), name: data.name, rate: Number(data.rate),
            capacity: Number(data.capacity), size: Number(data.size)
        };
    }

    function pickType(id) {
        select.value = String(id);
        const type = selectedType();
        state.guests = Math.min(state.guests, type.capacity);
        document.querySelectorAll('[data-hero]').forEach(function (img) {
            img.classList.toggle('is-active', img.dataset.hero === String(id));
        });
        document.querySelectorAll('.hero-thumbs [data-pick]').forEach(function (button) {
            button.setAttribute('aria-pressed', String(button.dataset.pick === String(id)));
        });
        $('heroName').textContent = type.name;
        $('heroMeta').textContent = type.size + ' m², en fazla ' + type.capacity + ' kişi, gecelik ' + O.money(type.rate);
        render();
    }

    select.addEventListener('change', function () { pickType(select.value); });
    document.querySelectorAll('[data-pick]').forEach(function (button) {
        button.addEventListener('click', function () {
            pickType(button.dataset.pick);
            if (button.hasAttribute('data-scroll')) {
                form.scrollIntoView({block: 'center'});
                checkInButton.focus({preventScroll: true});
            }
        });
    });

    $('guestMinus').addEventListener('click', function () { state.guests--; render(); });
    $('guestPlus').addEventListener('click', function () { state.guests++; render(); });

    /* ---------- Price and stock ---------- */

    function render() {
        const type = selectedType();
        checkInButton.querySelector('[data-value]').textContent = O.shortDate(state.checkIn);
        checkOutButton.querySelector('[data-value]').textContent =
            state.checkOut ? O.shortDate(state.checkOut) : 'Tarih seçin';
        $('guestCount').textContent = state.guests;
        $('guestMinus').disabled = state.guests <= 1;
        $('guestPlus').disabled = state.guests >= type.capacity;

        const info = state.availability.get(type.id);
        const stock = $('stock');
        stock.classList.remove('is-empty');
        if (!state.checkOut) {
            $('priceDetail').textContent = 'Çıkış tarihini seçin';
            $('priceTotal').textContent = '';
            stock.textContent = '';
            $('submitButton').disabled = true;
            return;
        }
        const nights = O.nightsBetween(state.checkIn, state.checkOut);
        $('priceDetail').textContent = nights + ' gece × ' + O.money(type.rate);
        $('priceTotal').textContent = O.money(info ? info.totalPrice : nights * type.rate);
        $('submitButton').disabled = !info || info.availableRooms === 0;
        if (info) {
            stock.textContent = info.availableRooms === 0
                ? 'Bu tarihlerde ' + type.name + ' kalmadı.'
                : 'Bu tarihlerde ' + info.availableRooms + ' oda müsait.';
            stock.classList.toggle('is-empty', info.availableRooms === 0);
        } else {
            stock.textContent = '';
        }
        document.querySelectorAll('[data-stock]').forEach(function (node) {
            const item = state.availability.get(Number(node.dataset.stock));
            if (item) {
                node.textContent = O.shortDate(state.checkIn) + ' için '
                    + (item.availableRooms === 0 ? 'boş oda yok' : item.availableRooms + ' oda müsait');
            }
        });
    }

    async function loadAvailability() {
        if (!state.checkOut) {
            return;
        }
        const ticket = ++state.request;
        try {
            const list = await O.api('/api/availability?checkIn=' + O.toIso(state.checkIn)
                + '&checkOut=' + O.toIso(state.checkOut));
            if (ticket !== state.request) {
                return; // the dates changed while waiting
            }
            state.availability = new Map(list.map(function (item) { return [item.roomTypeId, item]; }));
            $('formError').textContent = '';
        } catch (error) {
            if (ticket !== state.request) {
                return;
            }
            state.availability = new Map();
            $('formError').textContent = error.message;
        }
        render();
    }

    /* ---------- Calendar ---------- */

    function openCalendar(mode) {
        state.picking = mode;
        const base = mode === 'out' && state.checkOut ? state.checkOut : state.checkIn;
        state.month = new Date(base.getFullYear(), base.getMonth(), 1);
        calendar.hidden = false;
        updateExpanded();
        drawCalendar();
        const focusTarget = calendar.querySelector('.is-edge:not(:disabled)') || calendar.querySelector('.days button:not(:disabled)');
        if (focusTarget) {
            focusTarget.focus({preventScroll: true});
        }
    }

    function closeCalendar(returnFocus) {
        if (calendar.hidden) {
            return;
        }
        calendar.hidden = true;
        updateExpanded();
        if (!state.checkOut) {
            state.checkOut = O.addDays(state.checkIn, 1);
            loadAvailability();
        }
        render();
        if (returnFocus) {
            (state.picking === 'in' ? checkInButton : checkOutButton).focus({preventScroll: true});
        }
    }

    function updateExpanded() {
        checkInButton.setAttribute('aria-expanded', String(!calendar.hidden && state.picking === 'in'));
        checkOutButton.setAttribute('aria-expanded', String(!calendar.hidden && state.picking === 'out'));
    }

    function isAllowed(day) {
        if (state.picking === 'out') {
            return day > state.checkIn && O.nightsBetween(state.checkIn, day) <= MAX_NIGHTS;
        }
        return day >= today && O.nightsBetween(today, day) <= MAX_DAYS_AHEAD;
    }

    function chooseDay(day) {
        if (state.picking === 'in') {
            state.checkIn = day;
            state.checkOut = null;
            state.picking = 'out';
            updateExpanded();
            render();
            drawCalendar();
            const next = calendar.querySelector('.days button:not(:disabled)');
            if (next) {
                next.focus({preventScroll: true});
            }
        } else {
            state.checkOut = day;
            closeCalendar(true);
            loadAvailability();
        }
    }

    function moveMonth(step) {
        state.month = new Date(state.month.getFullYear(), state.month.getMonth() + step, 1);
        drawCalendar();
    }

    function drawCalendar() {
        const first = state.month;
        const monthCount = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();
        const offset = (first.getDay() + 6) % 7; // the week starts on Monday
        const thisMonth = new Date(today.getFullYear(), today.getMonth(), 1);
        const lastDay = O.addDays(today, MAX_DAYS_AHEAD + MAX_NIGHTS);
        const nextMonth = new Date(first.getFullYear(), first.getMonth() + 1, 1);

        const previous = O.el('button', {type: 'button', 'aria-label': 'Önceki ay', disabled: first <= thisMonth,
            onclick: function () { moveMonth(-1); }}, '‹');
        const next = O.el('button', {type: 'button', 'aria-label': 'Sonraki ay', disabled: nextMonth > lastDay,
            onclick: function () { moveMonth(1); }}, '›');
        const days = [];
        for (let i = 0; i < offset; i++) {
            days.push(O.el('span'));
        }
        for (let d = 1; d <= monthCount; d++) {
            const day = new Date(first.getFullYear(), first.getMonth(), d);
            const isEdge = +day === +state.checkIn || (state.checkOut && +day === +state.checkOut);
            const inRange = state.checkOut && day > state.checkIn && day < state.checkOut;
            days.push(O.el('button', {
                type: 'button', disabled: !isAllowed(day), 'aria-label': O.fullDate(day),
                class: isEdge ? 'is-edge' : inRange ? 'in-range' : null,
                onclick: function () { chooseDay(day); }
            }, String(d)));
        }
        calendar.replaceChildren(
            O.el('p', {class: 'calendar-hint'}, state.picking === 'in' ? 'Giriş gününü seçin' : 'Çıkış gününü seçin'),
            O.el('div', {class: 'calendar-head'}, previous, O.el('strong', {}, O.monthName(first)), next),
            O.el('div', {class: 'weekdays', 'aria-hidden': 'true'}, WEEKDAYS.map(function (w) { return O.el('span', {}, w); })),
            O.el('div', {class: 'days'}, days)
        );
    }

    checkInButton.addEventListener('click', function () {
        calendar.hidden || state.picking !== 'in' ? openCalendar('in') : closeCalendar(true);
    });
    checkOutButton.addEventListener('click', function () {
        calendar.hidden || state.picking !== 'out' ? openCalendar('out') : closeCalendar(true);
    });
    document.addEventListener('mousedown', function (event) {
        if (!event.target.closest('.date-field')) {
            closeCalendar(false);
        }
    });
    calendar.addEventListener('keydown', function (event) {
        const steps = {ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7};
        if (event.key === 'Escape') {
            closeCalendar(true);
        } else if (steps[event.key] && document.activeElement.closest('.days')) {
            event.preventDefault();
            const buttons = Array.from(calendar.querySelectorAll('.days button'));
            const target = buttons[buttons.indexOf(document.activeElement) + steps[event.key]];
            if (target && !target.disabled) {
                target.focus();
            }
        }
    });

    /* ---------- Submit ---------- */

    form.addEventListener('submit', async function (event) {
        event.preventDefault();
        if (!state.checkOut) {
            return;
        }
        O.clearErrors(form);
        const button = $('submitButton');
        button.disabled = true;
        button.textContent = 'Kaydediliyor…';
        try {
            const saved = await O.api('/api/reservations', {
                roomTypeId: Number(select.value),
                checkIn: O.toIso(state.checkIn),
                checkOut: O.toIso(state.checkOut),
                guestCount: state.guests,
                guestName: $('guestName').value.trim(),
                phone: $('phone').value.trim(),
                email: $('email').value.trim()
            });
            $('successCode').textContent = saved.code;
            O.fillDetails($('successDetails'), [
                ['Misafir', saved.guestName],
                ['Oda', saved.roomType + ', No ' + saved.roomNumber],
                ['Giriş', O.fullDate(O.parseDate(saved.checkIn))],
                ['Çıkış', O.fullDate(O.parseDate(saved.checkOut))],
                ['Misafir sayısı', saved.guestCount + ' kişi'],
                ['Toplam', O.money(saved.totalPrice) + ' (' + saved.nights + ' gece)']
            ]);
            $('successDialog').showModal();
            form.reset();
            pickType(state.lastType);
        } catch (error) {
            O.showErrors(form, error);
        } finally {
            button.textContent = 'Rezervasyonu tamamla';
            await loadAvailabilityKeepingError();
        }
    });

    // Refreshes the stock after a booking attempt without hiding the error message.
    async function loadAvailabilityKeepingError() {
        const message = $('formError').textContent;
        await loadAvailability();
        if (message) {
            $('formError').textContent = message;
        }
    }

    select.addEventListener('change', function () { state.lastType = select.value; });
    document.querySelectorAll('[data-pick]').forEach(function (button) {
        button.addEventListener('click', function () { state.lastType = button.dataset.pick; });
    });

    // Start with the best suite: it is the photo already visible in the hero.
    state.lastType = select.options[select.options.length - 1].value;
    pickType(state.lastType);
    loadAvailability();
})();
