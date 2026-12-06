/**
 * Reusable client-side widget for the on-demand market quote/price-history
 * endpoints (GET /api/market-digest/quote/{ticker}, /price-history/{ticker}).
 *
 * Two render modes, both tolerant of a 404 (untracked/unknown ticker or
 * provider outage) by falling back to an explicit empty state rather than a
 * spinner that never resolves:
 *   - MarketQuoteWidget.renderStatTile(containerId, ticker, { withChart }) —
 *     full stat tile (price + colored %-change), optionally with a 30-day
 *     daily-close line chart underneath.
 *   - MarketQuoteWidget.renderBadge(containerId, ticker) — compact inline
 *     "▲ 3.75%" badge only, no chart, for list rows.
 *
 * Color follows the app's existing Chart.js palette (roi-watch.html, etc.):
 * green-500 rgb(34,197,94) for up, red-500 rgb(239,68,68) for down.
 */
(function (global) {
    'use strict';

    const UP_COLOR = 'rgb(34, 197, 94)';
    const DOWN_COLOR = 'rgb(239, 68, 68)';
    const LINE_COLOR = 'rgb(59, 130, 246)';

    function fetchJson(url) {
        return fetch(url, { credentials: 'same-origin' }).then(function (res) {
            if (res.status === 404) {
                return null;
            }
            if (!res.ok) {
                throw new Error('request failed: ' + res.status);
            }
            return res.json();
        });
    }

    function formatChange(changePercent) {
        const n = Number(changePercent);
        const sign = n >= 0 ? '+' : '';
        const arrow = n >= 0 ? '▲' : '▼';
        return arrow + ' ' + sign + n.toFixed(2) + '%';
    }

    function renderBadge(containerId, ticker) {
        const el = document.getElementById(containerId);
        if (!el) return;

        fetchJson('/api/market-digest/quote/' + encodeURIComponent(ticker))
            .then(function (quote) {
                if (!quote) {
                    el.remove();
                    return;
                }
                const up = Number(quote.changePercent) >= 0;
                el.textContent = ticker + ' ' + formatChange(quote.changePercent);
                el.style.color = up ? UP_COLOR : DOWN_COLOR;
                el.classList.add('font-semibold');
            })
            .catch(function () {
                el.remove();
            });
    }

    function renderStatTile(containerId, ticker, options) {
        options = options || {};
        const container = document.getElementById(containerId);
        if (!container) return;

        fetchJson('/api/market-digest/quote/' + encodeURIComponent(ticker))
            .then(function (quote) {
                if (!quote) {
                    container.innerHTML = '<p class="text-sm text-gray-400">No market data available for ' +
                        escapeHtml(ticker) + '.</p>';
                    return;
                }

                const up = Number(quote.changePercent) >= 0;
                container.innerHTML =
                    '<div class="flex items-baseline gap-3">' +
                    '<span class="text-xs font-semibold text-gray-500 uppercase">' + escapeHtml(ticker) + '</span>' +
                    '<span class="text-2xl font-bold text-gray-900">$' + Number(quote.price).toFixed(2) + '</span>' +
                    '<span class="text-sm font-semibold" style="color:' + (up ? UP_COLOR : DOWN_COLOR) + '">' +
                    formatChange(quote.changePercent) + '</span>' +
                    '</div>' +
                    (options.withChart
                        ? '<div class="mt-3" style="position:relative; height:120px; width:100%"><canvas id="' + containerId + '-chart"></canvas></div>'
                        : '');

                if (options.withChart) {
                    loadChart(containerId + '-chart', ticker);
                }
            })
            .catch(function () {
                container.innerHTML = '<p class="text-sm text-gray-400">Market data temporarily unavailable.</p>';
            });
    }

    function loadChart(canvasId, ticker) {
        fetchJson('/api/market-digest/price-history/' + encodeURIComponent(ticker))
            .then(function (history) {
                const canvas = document.getElementById(canvasId);
                if (!canvas || !history || !history.bars || history.bars.length === 0) {
                    return;
                }
                const labels = history.bars.map(function (b) { return b.date; });
                const closes = history.bars.map(function (b) { return b.close; });

                new Chart(canvas.getContext('2d'), {
                    type: 'line',
                    data: {
                        labels: labels,
                        datasets: [{
                            label: ticker + ' close',
                            data: closes,
                            borderColor: LINE_COLOR,
                            borderWidth: 2,
                            pointRadius: 0,
                            tension: 0.15,
                            fill: false
                        }]
                    },
                    options: {
                        responsive: true,
                        maintainAspectRatio: false,
                        plugins: {
                            legend: { display: false },
                            tooltip: { mode: 'index', intersect: false }
                        },
                        interaction: { mode: 'index', intersect: false },
                        scales: {
                            y: { ticks: { callback: function (v) { return '$' + v; } } },
                            x: { ticks: { maxTicksLimit: 6 } }
                        }
                    }
                });
            })
            .catch(function () { /* chart is best-effort; stat tile already rendered */ });
    }

    function escapeHtml(s) {
        const div = document.createElement('div');
        div.textContent = s;
        return div.innerHTML;
    }

    global.MarketQuoteWidget = {
        renderStatTile: renderStatTile,
        renderBadge: renderBadge
    };
})(window);
