/* Front desk: key board, check-in, check-out, walk-in and cancel. */
(function () {
    'use strict';
    const O = window.Otel;
    const el = O.el;
    const REFRESH_MS = 10000;
    const TITLES = {ALL: 'Müsait Odalar', AVAILABLE: 'Müsait Odalar', RESERVED: 'Rezerve odalar', OCCUPIED: 'Dolu odalar'};

    const $ = function (id) { return document.getElementById(id); };
    let data = null;
    let filter = 'ALL';
    let current = null; // the room or reservation shown in the open dialog
    let request = 0;

    /* ---------- Loading ---------- */

    async function load() {
        const ticket = ++request;
        try {
            const fresh = await O.api('/api/reception');
            if (ticket !== request) {
                return;
            }
            data = fresh;
            draw();
            $('refreshInfo').textContent = 'Son güncelleme ' + new Date().toLocaleTimeString('tr-TR');
        } catch (error) {
            if (ticket === request) {
                $('refreshInfo').textContent = error.message;
            }
        }
    }

    /* ---------- Drawing ---------- */

    function keyIcon(status) {
        const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
        svg.setAttribute('viewBox', '0 0 24 44');
        svg.setAttribute('class', 'key');
        svg.setAttribute('aria-hidden', 'true');
        const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
        // Free room: the key hangs on the hook. Occupied room: only the hook is left.
        path.setAttribute('d', status === 'OCCUPIED'
            ? 'M12 1v11a4 4 0 0 0 7.5 2'
            : 'M12 1v5M12 6a6 6 0 1 0 .01 0M12 18v22M12 32h6M12 39h5');
        svg.append(path);
        return svg;
    }

    function roomCell(room) {
        const today = data.today;
        const lines = [];
        let action = null;
        if (room.status === 'AVAILABLE') {
            lines.push(room.nextArrival
                ? 'En fazla ' + O.nightsBetween(O.parseDate(today), O.parseDate(room.nextArrival)) + ' gece'
                : 'En fazla ' + room.capacity + ' kişi');
            action = el('button', {type: 'button', class: 'btn btn-small', onclick: function () { openWalkIn(room); },
                'aria-label': 'Oda ' + room.number + ' için giriş yap'}, 'Giriş yap');
        } else if (room.status === 'RESERVED') {
            const arrival = findArrival(room.reservationId);
            lines.push(room.guestName);
            action = el('button', {type: 'button', class: 'btn btn-small btn-outline',
                disabled: arrival && !arrival.canCheckIn,
                onclick: function (event) { checkIn(room.reservationId, event.currentTarget); },
                'aria-label': 'Oda ' + room.number + ', ' + room.guestName + ' için giriş yap'}, 'Giriş yap');
        } else {
            lines.push(room.guestName);
            action = el('button', {type: 'button', class: 'btn btn-small btn-outline', onclick: function () { openCheckOut(room); },
                'aria-label': 'Oda ' + room.number + ', ' + room.guestName + ' için çıkış yap'}, 'Çıkış yap');
        }
        const due = room.status === 'OCCUPIED' && room.checkOut <= today;
        const dueText = room.checkOut < today ? 'Çıkışı gecikti' : 'Bugün çıkış';
        return el('li', {class: 'slot slot-' + room.status.toLowerCase()},
            el('div', {class: 'slot-top'},
                el('span', {class: 'slot-number'}, String(room.number)),
                keyIcon(room.status)),
            el('span', {class: 'slot-status'}, due ? room.statusLabel + ', ' + dueText.toLocaleLowerCase('tr-TR') : room.statusLabel),
            el('span', {class: 'slot-type'}, room.type),
            el('span', {class: 'slot-rate'}, O.money(room.nightlyRate) + ' / gece'),
            el('span', {class: 'slot-guest'}, lines[0]),
            action);
    }

    function findArrival(reservationId) {
        return data.arrivals.find(function (a) { return a.reservation.id === reservationId; });
    }

    function draw() {
        const counts = {ALL: data.rooms.length, AVAILABLE: data.available, RESERVED: data.reserved, OCCUPIED: data.occupied};
        document.querySelectorAll('[data-count]').forEach(function (node) {
            node.textContent = counts[node.dataset.count];
        });
        $('deskDate').textContent = O.fullDate(O.parseDate(data.today));
        $('boardTitle').textContent = filter === 'ALL' ? TITLES.ALL + ': ' + data.available : TITLES[filter] + ': ' + counts[filter];

        const visible = data.rooms.filter(function (room) { return filter === 'ALL' || room.status === filter; });
        const floors = Array.from(new Set(visible.map(function (room) { return room.floor; })));
        $('board').replaceChildren(...(floors.length === 0
            ? [el('p', {class: 'empty'}, 'Bu durumda oda yok.')]
            : floors.map(function (floor) {
                return el('div', {class: 'floor'},
                    el('h3', {}, floor + '. kat'),
                    el('ul', {class: 'slots'}, visible.filter(function (r) { return r.floor === floor; }).map(roomCell)));
            })));

        drawArrivals();
        drawDepartures();
    }

    function drawArrivals() {
        $('arrivals').replaceChildren(...(data.arrivals.length === 0
            ? [el('p', {class: 'empty'}, 'Bugün için bekleyen giriş yok.')]
            : data.arrivals.map(function (arrival) {
                const r = arrival.reservation;
                return el('article', {class: 'person'},
                    el('div', {class: 'person-main'},
                        el('strong', {}, r.guestName),
                        el('span', {}, 'Oda ' + r.roomNumber + ', ' + r.roomType),
                        el('span', {class: 'muted'}, r.code + ', ' + r.guestCount + ' kişi, ' + r.nights + ' gece'),
                        arrival.note ? el('span', {class: 'note'}, arrival.note) : null),
                    el('div', {class: 'person-actions'},
                        el('button', {type: 'button', class: 'btn btn-small', disabled: !arrival.canCheckIn,
                            'aria-label': r.guestName + ' için giriş yap',
                            onclick: function (event) { checkIn(r.id, event.currentTarget); }}, 'Giriş yap'),
                        el('button', {type: 'button', class: 'link-button',
                            'aria-label': r.guestName + ' rezervasyonunu iptal et',
                            onclick: function () { openCancel(r); }}, 'İptal et')));
            })));
    }

    function drawDepartures() {
        const leaving = data.rooms.filter(function (room) { return room.status === 'OCCUPIED' && room.checkOut <= data.today; });
        $('departures').replaceChildren(...(leaving.length === 0
            ? [el('p', {class: 'empty'}, 'Bugün için bekleyen çıkış yok.')]
            : leaving.map(function (room) {
                return el('article', {class: 'person'},
                    el('div', {class: 'person-main'},
                        el('strong', {}, room.guestName),
                        el('span', {}, 'Oda ' + room.number + ', ' + room.type),
                        el('span', {class: 'muted'}, 'Hesap ' + O.money(room.billTotal)),
                        room.checkOut < data.today ? el('span', {class: 'note'}, 'Çıkışı gecikti') : null),
                    el('div', {class: 'person-actions'},
                        el('button', {type: 'button', class: 'btn btn-small btn-outline',
                            'aria-label': room.guestName + ' için çıkış yap',
                            onclick: function () { openCheckOut(room); }}, 'Çıkış yap')));
            })));
    }

    document.querySelectorAll('[data-filter]').forEach(function (button) {
        button.addEventListener('click', function () {
            filter = button.dataset.filter;
            document.querySelectorAll('[data-filter]').forEach(function (other) {
                other.setAttribute('aria-pressed', String(other === button));
            });
            if (data) {
                draw();
            }
        });
    });

    /* ---------- Check-in with a reservation ---------- */

    async function checkIn(id, button) {
        button.disabled = true;
        try {
            const r = await O.api('/api/reservations/' + id + '/check-in', {});
            O.toast('Giriş yapıldı: ' + r.guestName + ', Oda ' + r.roomNumber);
        } catch (error) {
            O.toast(error.message);
        }
        await load();
    }

    /* ---------- Dialog forms ---------- */

    /** Sends the form once, closes the dialog on success and refreshes the board. */
    function connectForm(form, send) {
        form.addEventListener('submit', async function (event) {
            event.preventDefault();
            const submit = form.querySelector('[type="submit"]');
            if (submit.disabled) {
                return;
            }
            O.clearErrors(form);
            submit.disabled = true;
            try {
                const message = await send();
                form.closest('dialog').close();
                O.toast(message);
            } catch (error) {
                O.showErrors(form, error);
            } finally {
                submit.disabled = false;
            }
            await load();
        });
    }

    function openDialog(dialog) {
        O.clearErrors(dialog.querySelector('form'));
        dialog.showModal();
    }

    /* Walk-in */
    const walk = {nights: 1, guests: 1};

    function openWalkIn(room) {
        current = room;
        walk.nights = 1;
        walk.guests = Math.min(2, room.capacity);
        $('walkInTitle').textContent = 'Oda ' + room.number + ' için giriş';
        $('walkInMeta').textContent = room.type + ', en fazla ' + room.capacity + ' kişi';
        $('walkInName').value = '';
        $('walkInPhone').value = '';
        drawWalkIn();
        openDialog($('walkInDialog'));
        $('walkInName').focus();
    }

    function maxNights() {
        if (!current.nextArrival) {
            return 30;
        }
        return Math.min(30, O.nightsBetween(O.parseDate(data.today), O.parseDate(current.nextArrival)));
    }

    function drawWalkIn() {
        const limits = {nights: maxNights(), guests: current.capacity};
        document.querySelectorAll('[data-stepper]').forEach(function (stepper) {
            const name = stepper.dataset.stepper;
            stepper.querySelector('output').textContent = walk[name];
            stepper.querySelector('[data-step="-1"]').disabled = walk[name] <= 1;
            stepper.querySelector('[data-step="1"]').disabled = walk[name] >= limits[name];
        });
        const leaving = O.addDays(O.parseDate(data.today), walk.nights);
        $('walkInDetail').textContent = walk.nights + ' gece, çıkış ' + O.shortDate(leaving);
        $('walkInTotal').textContent = O.money(walk.nights * current.nightlyRate);
    }

    document.querySelectorAll('[data-stepper] button').forEach(function (button) {
        button.addEventListener('click', function () {
            walk[button.closest('[data-stepper]').dataset.stepper] += Number(button.dataset.step);
            drawWalkIn();
        });
    });

    connectForm($('walkInForm'), async function () {
        const r = await O.api('/api/rooms/' + current.number + '/walk-in', {
            guestName: $('walkInName').value.trim(),
            phone: $('walkInPhone').value.trim(),
            guestCount: walk.guests,
            nights: walk.nights
        });
        return 'Giriş yapıldı: ' + r.guestName + ', Oda ' + r.roomNumber;
    });

    /* Check-out */
    function openCheckOut(room) {
        current = room;
        $('checkOutTitle').textContent = 'Oda ' + room.number + ' için çıkış';
        O.fillDetails($('checkOutDetails'), [
            ['Misafir', room.guestName],
            ['Oda', room.type],
            ['Giriş', O.longDate(O.parseDate(room.checkIn))],
            ['Planlanan çıkış', O.longDate(O.parseDate(room.checkOut))]
        ]);
        $('checkOutDetail').textContent = room.billNights + ' gece × ' + O.money(room.billTotal / room.billNights);
        $('checkOutTotal').textContent = O.money(room.billTotal);
        openDialog($('checkOutDialog'));
    }

    connectForm($('checkOutForm'), async function () {
        const method = $('checkOutForm').querySelector('[name="payment"]:checked').value;
        const r = await O.api('/api/reservations/' + current.reservationId + '/check-out', {paymentMethod: method});
        return 'Çıkış yapıldı: Oda ' + r.roomNumber + ' müsait, tahsilat ' + O.money(r.totalPrice);
    });

    /* Cancel */
    function openCancel(reservation) {
        current = reservation;
        $('cancelText').textContent = reservation.guestName + ', Oda ' + reservation.roomNumber + ' (' + reservation.code + ')';
        openDialog($('cancelDialog'));
    }

    connectForm($('cancelForm'), async function () {
        const r = await O.api('/api/reservations/' + current.id + '/cancel', {});
        return 'Rezervasyon iptal edildi: ' + r.guestName;
    });

    /* ---------- Start and keep fresh ---------- */

    load();
    setInterval(function () {
        // An open dialog or a focused board button must not be redrawn under the user's hand.
        const busy = document.querySelector('dialog[open]')
            || (document.activeElement && document.activeElement.closest('#board, .arrivals'));
        if (!document.hidden && !busy) {
            load();
        }
    }, REFRESH_MS);
})();
