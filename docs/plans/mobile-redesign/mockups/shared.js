// Shared sample data, icons and tiny SVG charts for the four mobile mockups.
// All data is fabricated. "Now" is fixed to Sunday, 27.12.2026, 18:20.
(function () {
  'use strict';

  var apps = [
    { id: 'sport', name: 'Sport', color: '#2f7d6d',
      entities: [{ id: 'schwimmen', name: 'Schwimmen' }, { id: 'laufen', name: 'Laufen' }, { id: 'kraft', name: 'Krafttraining' }],
      reports: [{ id: 'schwimmen', name: 'Schwimmen: Verlauf' }, { id: 'woche', name: 'Trainingswoche' }],
      stat: { label: 'Schwimmen diese Woche', value: '3.250', unit: 'm', delta: '+750 m', dir: 1 } },
    { id: 'arbeit', name: 'Arbeit', color: '#3d5a99',
      entities: [{ id: 'arbeitszeit', name: 'Arbeitszeit' }, { id: 'urlaub', name: 'Urlaub' }],
      reports: [{ id: 'zeiten', name: 'Arbeitszeiten' }, { id: 'urlaub', name: 'Urlaubsplaner' }],
      stat: { label: 'Saldo', value: '+4:15', unit: 'h', delta: '+0:40 h', dir: 1 } },
    { id: 'body', name: 'Body Metrics', color: '#9a4f6b',
      entities: [{ id: 'gewicht', name: 'Gewicht' }, { id: 'blutdruck', name: 'Blutdruck' }],
      reports: [{ id: 'gewicht', name: 'Gewichtsverlauf' }],
      stat: { label: 'Gewicht', value: '82,4', unit: 'kg', delta: '−0,6 kg', dir: -1 } },
    { id: 'journal', name: 'Journal', color: '#8a6a1f',
      entities: [{ id: 'tag', name: 'Tag' }],
      reports: [{ id: 'gewohnheiten', name: 'Gewohnheiten' }],
      stat: { label: 'Lesen im Dezember', value: '21', unit: 'von 27 Tagen', delta: '78 %', dir: 0 } },
    { id: 'fahrrad', name: 'Fahrrad', color: '#5b7a2a',
      entities: [{ id: 'fahrt', name: 'Fahrt' }, { id: 'wartung', name: 'Wartung' }],
      reports: [{ id: 'km', name: 'Kilometer' }],
      stat: { label: 'Dezember', value: '214', unit: 'km', delta: '−38 km', dir: -1 } },
    { id: 'energie', name: 'Energie', color: '#a3561f',
      entities: [{ id: 'zaehler', name: 'Zählerstand' }],
      reports: [{ id: 'strom', name: 'Stromverbrauch' }],
      stat: { label: 'Strom Dezember', value: '186', unit: 'kWh', delta: 'Prognose 214', dir: 0 } },
    { id: 'finanzen', name: 'Finanzen', color: '#4b6470',
      entities: [{ id: 'buchung', name: 'Buchung' }],
      reports: [{ id: 'monat', name: 'Monatsübersicht' }, { id: 'sparquote', name: 'Sparquote' }],
      stat: { label: 'Sparquote November', value: '23', unit: '%', delta: '+4 Pkt.', dir: 1 } },
    { id: 'konzerte', name: 'Konzerte', color: '#6b4f9a',
      entities: [{ id: 'konzert', name: 'Konzert' }],
      reports: [{ id: 'jahr', name: 'Konzertjahr' }],
      stat: { label: '2026', value: '14', unit: 'Konzerte', delta: '+3', dir: 1 } }
  ];

  var byId = {};
  apps.forEach(function (a) { byId[a.id] = a; });

  // Most recent first. day: 0 = today, 1 = yesterday, ...
  var recent = [
    { app: 'sport', entity: 'Schwimmen', title: '1.500 m in 32 min', sub: 'Westbad · Kraul', time: '07:10', day: 0 },
    { app: 'body', entity: 'Gewicht', title: '82,4 kg', sub: 'morgens', time: '06:55', day: 0 },
    { app: 'journal', entity: 'Tag', title: 'Lesen, Meditation', sub: 'Stimmung 4 von 5', time: '22:40', day: 1 },
    { app: 'arbeit', entity: 'Arbeitszeit', title: '08:30–17:15 · 8:15 h', sub: 'Büro', time: '17:20', day: 1 },
    { app: 'fahrrad', entity: 'Fahrt', title: '23,4 km', sub: 'Pendeln', time: '17:55', day: 4 },
    { app: 'sport', entity: 'Schwimmen', title: '1.750 m in 37 min', sub: 'Nordbad · Gemischt', time: '07:05', day: 4 },
    { app: 'energie', entity: 'Zählerstand', title: '48.213 kWh', sub: 'Strom', time: '19:30', day: 6 }
  ];

  var dayNames = ['Heute', 'Gestern', 'Fr, 25.12.', 'Do, 24.12.', 'Mi, 23.12.', 'Di, 22.12.', 'Mo, 21.12.'];

  var notices = [
    { level: 'warning', app: 'arbeit', text: 'Arbeitszeit für Di, 22.12. fehlt', action: 'Nachtragen' },
    { level: 'info', app: 'energie', text: 'Zählerstand fällig, letzter vor 6 Tagen', action: 'Erfassen' }
  ];

  // Entity form spec for Sport / Schwimmen (as the generic renderer would see it).
  var form = {
    app: 'sport', entity: 'Schwimmen',
    fields: [
      { id: 'datum', label: 'Datum', type: 'date', value: 'Heute, 27.12.' },
      { id: 'bad', label: 'Bad', type: 'select', options: ['Westbad', 'Nordbad', 'Michaelibad'], value: 'Westbad', hint: 'wie zuletzt' },
      { id: 'distanz', label: 'Distanz', type: 'number', unit: 'm', last: 1500, step: 50, quick: [1000, 1500, 2000] },
      { id: 'dauer', label: 'Dauer', type: 'number', unit: 'min', last: 32, step: 1, quick: [25, 30, 40] },
      { id: 'lage', label: 'Lage', type: 'chips', options: ['Kraul', 'Brust', 'Rücken', 'Gemischt'], value: 'Kraul' },
      { id: 'notiz', label: 'Notiz', type: 'text', optional: true }
    ]
  };

  function computed(distanz, dauer) {
    var d = Number(distanz) || 0, t = Number(dauer) || 0;
    if (!d || !t) return { pace: '–', bahnen: d ? String(Math.round(d / 50)) : '–' };
    var s = Math.round(t * 60 / (d / 100));
    return { pace: Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0'), bahnen: String(Math.round(d / 50)) };
  }

  // Report: Schwimmen, last 12 calendar weeks.
  var weeks = ['41', '42', '43', '44', '45', '46', '47', '48', '49', '50', '51', '52'];
  var weekly = [2500, 3000, 1500, 3500, 3000, 2000, 4000, 3500, 2500, 3000, 2500, 3250];
  var movingAvg = weekly.map(function (v, i) {
    var s = weekly.slice(Math.max(0, i - 3), i + 1);
    return s.reduce(function (a, b) { return a + b; }, 0) / s.length;
  });
  var heat = [];
  var seed = 7;
  for (var i = 0; i < 84; i++) {
    seed = (seed * 9301 + 49297) % 233280;
    var r = seed / 233280;
    heat.push(r > 0.72 ? 2 : r > 0.45 ? 1 : 0);
  }
  heat[83] = 1; heat[79] = 1;

  var report = {
    app: 'sport', name: 'Schwimmen: Verlauf', period: '12 Wochen',
    kpis: [
      { label: 'Distanz', value: '35,3', unit: 'km', delta: '+12 %', dir: 1 },
      { label: 'Ø Pace', value: '2:06', unit: '/100 m', delta: '−4 s', dir: 1 },
      { label: 'Einheiten', value: '24', unit: '', delta: '2 pro Woche', dir: 0 }
    ],
    notice: { level: 'info', text: 'Ziel 3.000 m pro Woche in 7 von 12 Wochen erreicht.' },
    weeks: weeks, weekly: weekly, movingAvg: movingAvg, goal: 3000, heat: heat,
    table: [
      { date: 'So 27.12.', bad: 'Westbad', dist: '1.500', dauer: '32', pace: '2:08' },
      { date: 'Mi 23.12.', bad: 'Nordbad', dist: '1.750', dauer: '37', pace: '2:07' },
      { date: 'Mo 21.12.', bad: 'Westbad', dist: '1.000', dauer: '20', pace: '2:00' },
      { date: 'Fr 18.12.', bad: 'Westbad', dist: '1.500', dauer: '31', pace: '2:04' },
      { date: 'Di 15.12.', bad: 'Michaelibad', dist: '1.000', dauer: '22', pace: '2:12' }
    ]
  };

  var paths = {
    plus: 'M12 5v14M5 12h14',
    home: 'M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z',
    chart: 'M3 3v18h18M8 17v-5M13 17V8M18 17v-9',
    list: 'M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01',
    more: 'M5 12h.01M12 12h.01M19 12h.01',
    search: 'M11 4a7 7 0 1 0 0 14 7 7 0 1 0 0-14zM21 21l-4.3-4.3',
    check: 'M20 6 9 17l-5-5',
    right: 'm9 18 6-6-6-6',
    left: 'm15 18-6-6 6-6',
    down: 'm6 9 6 6 6-6',
    x: 'M18 6 6 18M6 6l12 12',
    bell: 'M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10.3 21a1.94 1.94 0 0 0 3.4 0',
    alert: 'M12 9v4M12 17h.01M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z',
    info: 'M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18zM12 16v-4M12 8h.01',
    clock: 'M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18zM12 7v5l3 2',
    grid: 'M3 3h7v7H3zM14 3h7v7h-7zM14 14h7v7h-7zM3 14h7v7H3z',
    history: 'M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5M12 7v5l4 2',
    user: 'M12 3a4 4 0 1 0 0 8 4 4 0 1 0 0-8zM4 21a8 8 0 0 1 16 0',
    up: 'M7 17 17 7M8 7h9v9',
    dn: 'M7 7l10 10M17 8v9H8'
  };

  function icon(name, cls) {
    return '<svg class="i' + (cls ? ' ' + cls : '') + '" viewBox="0 0 24 24" aria-hidden="true"><path d="' + paths[name] + '"/></svg>';
  }

  function fmt(n) { return Math.round(n).toLocaleString('de-DE'); }

  // Weekly bars with goal line and moving average. Colors come from CSS custom properties.
  function bars(opts) {
    var w = 320, h = opts.h || 150, padL = 30, padB = 18, padT = 8;
    var vals = report.weekly, max = 4500;
    var cw = (w - padL) / vals.length, bw = Math.max(6, cw - 8);
    var y = function (v) { return padT + (h - padT - padB) * (1 - v / max); };
    var s = '<svg class="chart" viewBox="0 0 ' + w + ' ' + h + '" role="img" aria-label="Distanz pro Woche, letzte 12 Wochen, Ziel 3.000 m">';
    [0, 2000, 4000].forEach(function (g) {
      s += '<line x1="' + padL + '" x2="' + w + '" y1="' + y(g) + '" y2="' + y(g) + '" class="c-grid"/>';
      s += '<text x="' + (padL - 6) + '" y="' + (y(g) + 3.5) + '" text-anchor="end" class="c-axis">' + (g / 1000) + (g ? ' km' : '') + '</text>';
    });
    vals.forEach(function (v, i) {
      var x = padL + i * cw + (cw - bw) / 2;
      var last = i === vals.length - 1;
      s += '<rect x="' + x + '" y="' + y(v) + '" width="' + bw + '" height="' + (y(0) - y(v)) + '" rx="2" class="' + (last ? 'c-bar c-bar-now' : 'c-bar') + '"><title>KW ' + report.weeks[i] + ': ' + fmt(v) + ' m</title></rect>';
      if (i % 3 === 2 || last) s += '<text x="' + (last ? x + bw : x + bw / 2) + '" y="' + (h - 4) + '" text-anchor="' + (last ? 'end' : 'middle') + '" class="c-axis">KW ' + report.weeks[i] + '</text>';
    });
    if (opts.avg !== false) {
      var d = report.movingAvg.map(function (v, i) { return (i ? 'L' : 'M') + (padL + i * cw + cw / 2).toFixed(1) + ' ' + y(v).toFixed(1); }).join('');
      s += '<path d="' + d + '" class="c-line"/>';
    }
    s += '<line x1="' + padL + '" x2="' + w + '" y1="' + y(report.goal) + '" y2="' + y(report.goal) + '" class="c-goal"/>';
    return s + '</svg>';
  }

  // 12 x 7 activity heatmap, columns are weeks.
  function heatmap(opts) {
    var cell = (opts && opts.cell) || 12, gap = 3, cols = 12;
    var w = cols * (cell + gap), h = 7 * (cell + gap);
    var s = '<svg class="heat" viewBox="0 0 ' + w + ' ' + h + '" role="img" aria-label="Trainingstage der letzten 12 Wochen">';
    report.heat.forEach(function (v, i) {
      var c = Math.floor(i / 7), r = i % 7;
      s += '<rect x="' + c * (cell + gap) + '" y="' + r * (cell + gap) + '" width="' + cell + '" height="' + cell + '" rx="2" class="h' + v + '"/>';
    });
    return s + '</svg>';
  }

  window.J = {
    apps: apps, app: function (id) { return byId[id]; }, recent: recent, dayNames: dayNames, notices: notices,
    form: form, computed: computed, report: report, icon: icon, bars: bars, heatmap: heatmap, fmt: fmt
  };
})();
