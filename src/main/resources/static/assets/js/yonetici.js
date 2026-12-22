/* Manager dashboard: monthly figures, revenue chart and tables. */
(function () {
    'use strict';
    const O = window.Otel;
    const el = O.el;
    const $ = function (id) { return document.getElementById(id); };
    const css = getComputedStyle(document.documentElement);
    const color = function (name) { return css.getPropertyValue(name).trim(); };

    let data = null;
    let view = 'daily';
    let chart = null;
    let request = 0;

    const number = new Intl.NumberFormat('tr-TR', {maximumFractionDigits: 1});
    const percent = function (value) { return '%' + number.format(value); };

    async function load(month) {
        const ticket = ++request;
        try {
            const fresh = await O.api('/api/dashboard' + (month ? '?month=' + month : ''));
            if (ticket !== request) {
                return;
            }
            data = fresh;
            $('dashboardError').textContent = '';
            draw();
        } catch (error) {
            if (ticket === request) {
                $('dashboardError').textContent = error.message;
            }
        }
    }

    function draw() {
        const month = O.parseDate(data.month);
        const isCurrent = data.month === data.months[0];

        $('month').replaceChildren(...data.months.map(function (value) {
            return el('option', {value: value, selected: value === data.month}, O.monthName(O.parseDate(value)));
        }));

        $('revenue').textContent = O.money(data.revenue);
        const change = data.revenueChangePercent;
        $('revenueChange').textContent = change === null
            ? 'Önceki aya ait kayıt yok'
            : (isCurrent ? 'Geçen ayın aynı günlerine göre ' : 'Önceki aya göre ')
                + percent(Math.abs(change)) + (change >= 0 ? ' artış' : ' düşüş');
        $('bookings').textContent = data.bookingCount;
        $('bookingsNote').textContent = 'Bu ay girişli, ayrıca ' + data.cancelledCount + ' iptal';
        $('occupancy').textContent = percent(data.occupancyRate);
        $('occupancyNote').textContent = data.capacityNights + ' geceden ' + data.soldNights + ' tanesi satıldı';
        $('averageRate').textContent = O.money(data.averageRate);
        $('expected').textContent = isCurrent
            ? 'Ay sonuna kadar beklenen ek gelir ' + O.money(data.expectedRevenue)
            : O.monthName(month) + ' ortalaması';

        const chosen = $('categoryFilter').value || 'all';
        $('categoryFilter').replaceChildren(
            el('option', {value: 'all'}, 'Tüm kategoriler'),
            ...data.categories.map(function (c, index) { return el('option', {value: String(index)}, c.name); }));
        $('categoryFilter').value = chosen;

        $('categoryRows').replaceChildren(...data.categories.map(function (c) {
            return el('tr', {},
                el('th', {scope: 'row'}, c.name),
                el('td', {class: 'num'}, String(c.rooms)),
                el('td', {class: 'num'}, String(c.soldNights)),
                el('td', {class: 'num'}, percent(c.occupancyRate)),
                el('td', {class: 'num'}, O.money(c.revenue)));
        }));
        $('latestRows').replaceChildren(...data.latest.map(function (r) {
            return el('tr', {},
                el('td', {}, r.code),
                el('th', {scope: 'row'}, r.guestName),
                el('td', {}, r.roomNumber + ', ' + r.roomType),
                el('td', {}, O.shortDate(O.parseDate(r.checkIn))),
                el('td', {}, O.shortDate(O.parseDate(r.checkOut))),
                el('td', {}, el('span', {class: 'tag tag-' + r.status.toLowerCase()}, r.statusLabel)),
                el('td', {class: 'num'}, O.money(r.totalPrice)));
        }));
        drawChart();
    }

    /** Labels, values and tooltip titles for the chosen view. */
    function chartSeries() {
        const month = O.parseDate(data.month);
        if (view === 'category') {
            return {
                title: 'Kategoriye göre gelir, ' + O.monthName(month),
                firstColumn: 'Kategori',
                labels: data.categories.map(function (c) { return c.name; }),
                names: data.categories.map(function (c) { return c.name; }),
                values: data.categories.map(function (c) { return c.revenue; })
            };
        }
        const filter = $('categoryFilter').value;
        const values = data.days.map(function (day) {
            return filter === 'all'
                ? day.revenueByCategory.reduce(function (sum, v) { return sum + v; }, 0)
                : day.revenueByCategory[Number(filter)];
        });
        return {
            title: (filter === 'all' ? 'Günlük gelir, ' : 'Günlük gelir (' + data.categories[Number(filter)].name + '), ')
                + O.monthName(month),
            firstColumn: 'Gün',
            labels: data.days.map(function (day) { return String(day.day); }),
            names: data.days.map(function (day) {
                return O.fullDate(new Date(month.getFullYear(), month.getMonth(), day.day));
            }),
            values: values
        };
    }

    function shortMoney(value) {
        if (value >= 1000000) {
            return '₺' + number.format(value / 1000000) + ' mn';
        }
        return value >= 1000 ? '₺' + number.format(value / 1000) + ' bin' : '₺' + number.format(value);
    }

    function drawChart() {
        const series = chartSeries();
        const horizontal = view === 'category';
        $('chartTitle').textContent = series.title;
        $('categoryFilterField').hidden = horizontal;
        $('revenueChart').setAttribute('aria-label', series.title);

        $('chartTable').replaceChildren(
            el('thead', {}, el('tr', {}, el('th', {scope: 'col'}, series.firstColumn), el('th', {scope: 'col', class: 'num'}, 'Gelir'))),
            el('tbody', {}, series.names.map(function (name, i) {
                return el('tr', {}, el('td', {}, name), el('td', {class: 'num'}, O.money(series.values[i])));
            })));

        const valueAxis = {
            beginAtZero: true,
            border: {display: false},
            grid: {color: color('--line')},
            ticks: {callback: shortMoney, maxTicksLimit: 6}
        };
        const nameAxis = {border: {color: color('--line')}, grid: {display: false}, ticks: {autoSkip: true, maxRotation: 0}};

        if (chart) {
            chart.destroy();
        }
        chart = new Chart($('revenueChart'), {
            type: 'bar',
            data: {
                labels: series.labels,
                datasets: [{
                    label: 'Gelir',
                    data: series.values,
                    backgroundColor: color('--gold'),
                    hoverBackgroundColor: color('--gold-light'),
                    borderRadius: 4,
                    maxBarThickness: horizontal ? 26 : 24,
                    categoryPercentage: 0.8,
                    barPercentage: 0.9
                }]
            },
            options: {
                locale: 'tr-TR',
                indexAxis: horizontal ? 'y' : 'x',
                responsive: true,
                maintainAspectRatio: false,
                animation: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? false : {duration: 350},
                interaction: {mode: 'index', axis: horizontal ? 'y' : 'x', intersect: false},
                scales: horizontal ? {x: valueAxis, y: nameAxis} : {x: nameAxis, y: valueAxis},
                plugins: {
                    legend: {display: false},
                    tooltip: {
                        backgroundColor: color('--ivory'),
                        titleColor: color('--obsidian'),
                        bodyColor: color('--obsidian'),
                        displayColors: false,
                        padding: 12,
                        cornerRadius: 3,
                        callbacks: {
                            title: function (items) { return series.names[items[0].dataIndex]; },
                            label: function (item) { return 'Gelir: ' + O.money(item.raw); }
                        }
                    }
                }
            }
        });
    }

    $('month').addEventListener('change', function () { load($('month').value); });
    $('categoryFilter').addEventListener('change', drawChart);
    document.querySelectorAll('[data-view]').forEach(function (button) {
        button.addEventListener('click', function () {
            view = button.dataset.view;
            document.querySelectorAll('[data-view]').forEach(function (other) {
                other.setAttribute('aria-pressed', String(other === button));
            });
            if (data) {
                drawChart();
            }
        });
    });

    Chart.defaults.font.family = css.getPropertyValue('--sans');
    Chart.defaults.font.size = 13;
    Chart.defaults.color = color('--muted');
    load();
})();
