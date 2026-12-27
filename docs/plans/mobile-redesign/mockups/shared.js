// Shared sample data, form specs, icons and tiny SVG charts for the mobile mockups.
// All data is fabricated. "Now" is fixed to Sunday, 27.12.2026, 18:20.
(function () {
  'use strict';

  var apps = [
    { id: 'sport', name: 'Sport', color: '#2f7d6d',
      entities: [{ id: 'schwimmen', name: 'Schwimmen', form: 'schwimmen' }, { id: 'laufen', name: 'Laufen' }, { id: 'kraft', name: 'Krafttraining' }],
      reports: [{ id: 'schwimmen', name: 'Schwimmen: Verlauf' }, { id: 'woche', name: 'Trainingswoche' }],
      stat: { label: 'Schwimmen diese Woche', value: '3.250', unit: 'm', delta: '+750 m', dir: 1, report: 'schwimmen' } },
    { id: 'arbeit', name: 'Arbeit', color: '#3d5a99',
      entities: [{ id: 'arbeitszeit', name: 'Arbeitszeit', form: 'arbeitszeit' }, { id: 'urlaub', name: 'Urlaub' }],
      reports: [{ id: 'arbeit', name: 'Arbeitszeiten' }, { id: 'urlaub', name: 'Urlaubsplaner' }],
      stat: { label: 'Saldo', value: '+4:15', unit: 'h', delta: '+0:40 h', dir: 1, report: 'arbeit' } },
    { id: 'body', name: 'Body Metrics', color: '#9a4f6b',
      entities: [{ id: 'gewicht', name: 'Gewicht', form: 'gewicht' }, { id: 'blutdruck', name: 'Blutdruck' }],
      reports: [{ id: 'gewicht', name: 'Gewichtsverlauf' }],
      stat: { label: 'Gewicht', value: '82,4', unit: 'kg', delta: '−0,6 kg', dir: -1 } },
    { id: 'journal', name: 'Journal', color: '#8a6a1f',
      entities: [{ id: 'tag', name: 'Tag', form: 'journal' }],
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

  function pad(n) { return String(n).padStart(2, '0'); }
  function fmt(n, dec) { return Number(n).toLocaleString('de-DE', { minimumFractionDigits: dec || 0, maximumFractionDigits: dec || 0 }); }
  function hm(min) { var s = min < 0 ? '−' : ''; min = Math.abs(Math.round(min)); return s + Math.floor(min / 60) + ':' + pad(min % 60); }
  function toMin(t) { var p = String(t || '').split(':'); return p.length === 2 ? (+p[0]) * 60 + (+p[1]) : NaN; }

  // Entity form specs, as the generic renderer would see them: property types, units, smart defaults ("last") and computed props.
  // Field types: date, number, select, chips (single choice), multi (several choices), rating, timerange, toggle, text.
  var forms = {
    schwimmen: {
      app: 'sport', entity: 'Schwimmen',
      fields: [
        { id: 'datum', label: 'Datum', type: 'date', value: 'Heute, 27.12.' },
        { id: 'bad', label: 'Bad', type: 'select', options: ['Westbad', 'Nordbad', 'Michaelibad'], value: 'Westbad', hint: 'wie zuletzt' },
        { id: 'distanz', label: 'Distanz', type: 'number', unit: 'm', last: 1500, step: 50, quick: [1000, 1500, 2000], hero: true },
        { id: 'dauer', label: 'Dauer', type: 'number', unit: 'min', last: 32, step: 1, quick: [25, 30, 40], hero: true },
        { id: 'lage', label: 'Lage', type: 'chips', options: ['Kraul', 'Brust', 'Rücken', 'Gemischt'], value: 'Kraul' },
        { id: 'notiz', label: 'Notiz', type: 'text', optional: true }
      ],
      computed: function (v) {
        var d = +v.distanz || 0, t = +v.dauer || 0, pace = '–';
        if (d && t) { var s = Math.round(t * 60 / (d / 100)); pace = Math.floor(s / 60) + ':' + pad(s % 60); }
        return [['Pace pro 100 m', pace], ['Bahnen (50 m)', d ? fmt(d / 50) : '–']];
      },
      summary: function (v) { return fmt(v.distanz) + ' m in ' + v.dauer + ' min'; }
    },
    gewicht: {
      app: 'body', entity: 'Gewicht',
      fields: [
        { id: 'datum', label: 'Datum', type: 'date', value: 'Heute, 27.12.' },
        { id: 'gewicht', label: 'Gewicht', type: 'number', unit: 'kg', last: 82.4, step: 0.1, dec: 1, quick: [], hero: true },
        { id: 'zeit', label: 'Zeitpunkt', type: 'chips', options: ['morgens', 'abends'], value: 'morgens' }
      ],
      computed: function (v) {
        var g = +v.gewicht || 0;
        return [['Zum letzten Eintrag', g ? (g - 82.4 >= 0 ? '+' : '−') + fmt(Math.abs(g - 82.4), 1) + ' kg' : '–'], ['Ø 7 Tage', '82,7 kg']];
      },
      summary: function (v) { return fmt(v.gewicht, 1) + ' kg'; }
    },
    journal: {
      app: 'journal', entity: 'Tag', title: 'Journal: Tag',
      fields: [
        { id: 'datum', label: 'Datum', type: 'date', value: 'Heute, 27.12.' },
        { id: 'stimmung', label: 'Stimmung', type: 'rating', max: 5, value: 0, hero: true },
        { id: 'gewohnheiten', label: 'Gewohnheiten', type: 'multi', options: ['Lesen', 'Meditation', 'Sport', 'Kein Alkohol', 'Früh ins Bett'], value: ['Sport'], hint: 'Sport vom Schwimmen' },
        { id: 'arbeitstag', label: 'Arbeitstag', type: 'toggle', value: false },
        { id: 'notiz', label: 'Notiz', type: 'text', optional: true, multiline: true }
      ],
      computed: function (v) {
        var n = (v.gewohnheiten || []).length;
        return [['Gewohnheiten', n + ' von 5'], ['Lesen-Serie', (v.gewohnheiten || []).indexOf('Lesen') >= 0 ? '4 Tage' : 'endet heute']];
      },
      summary: function (v) { return (v.gewohnheiten || []).join(', ') || 'ohne Gewohnheiten'; }
    },
    arbeitszeit: {
      app: 'arbeit', entity: 'Arbeitszeit',
      fields: [
        { id: 'datum', label: 'Datum', type: 'date', value: 'Di, 22.12.', hint: 'fehlender Tag' },
        { id: 'zeitraum', label: 'Zeitraum', type: 'timerange', from: '08:30', to: '17:00', hero: true },
        { id: 'pause', label: 'Pause', type: 'number', unit: 'min', last: 30, step: 5, quick: [0, 30, 45] },
        { id: 'ort', label: 'Ort', type: 'chips', options: ['Büro', 'Homeoffice', 'Kunde'], value: 'Homeoffice' }
      ],
      computed: function (v) {
        var d = toMin(v.zeitraumTo) - toMin(v.zeitraumFrom) - (+v.pause || 0);
        if (isNaN(d)) return [['Arbeitszeit', '–'], ['Saldo des Tages', '–']];
        return [['Arbeitszeit', hm(d) + ' h'], ['Saldo des Tages (Soll 7:48)', (d - 468 >= 0 ? '+' : '') + hm(d - 468) + ' h']];
      },
      summary: function (v) { return v.zeitraumFrom + '–' + v.zeitraumTo; }
    }
  };

  // Initial values of a form: smart defaults (last entry) where the spec has them.
  function defaults(key) {
    var v = {};
    forms[key].fields.forEach(function (f) {
      if (f.type === 'number') v[f.id] = f.last;
      else if (f.type === 'timerange') { v[f.id + 'From'] = f.from; v[f.id + 'To'] = f.to; }
      else if (f.type === 'multi') v[f.id] = f.value.slice();
      else v[f.id] = f.value === undefined ? '' : f.value;
    });
    return v;
  }

  // Most recent first. day: 0 = today, 1 = yesterday, ...
  var recent = [
    { app: 'sport', form: 'schwimmen', entity: 'Schwimmen', title: '1.500 m in 32 min', sub: 'Westbad · Kraul', time: '07:10', day: 0 },
    { app: 'body', form: 'gewicht', entity: 'Gewicht', title: '82,4 kg', sub: 'morgens', time: '06:55', day: 0 },
    { app: 'journal', form: 'journal', entity: 'Tag', title: 'Lesen, Meditation', sub: 'Stimmung 4 von 5', time: '22:40', day: 1 },
    { app: 'arbeit', form: 'arbeitszeit', entity: 'Arbeitszeit', title: '08:30–17:15 · 8:15 h', sub: 'Büro', time: '17:20', day: 1 },
    { app: 'fahrrad', entity: 'Fahrt', title: '23,4 km', sub: 'Pendeln', time: '17:55', day: 4 },
    { app: 'sport', form: 'schwimmen', entity: 'Schwimmen', title: '1.750 m in 37 min', sub: 'Nordbad · Gemischt', time: '07:05', day: 4 },
    { app: 'energie', entity: 'Zählerstand', title: '48.213 kWh', sub: 'Strom', time: '19:30', day: 6 }
  ];
  var dayNames = ['Heute', 'Gestern', 'Fr, 25.12.', 'Do, 24.12.', 'Mi, 23.12.', 'Di, 22.12.', 'Mo, 21.12.'];

  // Entity entry lists (newest first), as the entity detail page shows them via the display text.
  var entries = {
    schwimmen: [
      { id: 's1', when: 'So 27.12., 07:10', title: '1.500 m in 32 min', sub: 'Westbad · Kraul · Pace 2:08' },
      { id: 's2', when: 'Mi 23.12., 07:05', title: '1.750 m in 37 min', sub: 'Nordbad · Gemischt · Pace 2:07' },
      { id: 's3', when: 'Mo 21.12., 07:00', title: '1.000 m in 20 min', sub: 'Westbad · Kraul · Pace 2:00' },
      { id: 's4', when: 'Fr 18.12., 06:55', title: '1.500 m in 31 min', sub: 'Westbad · Kraul · Pace 2:04' },
      { id: 's5', when: 'Di 15.12., 07:20', title: '1.000 m in 22 min', sub: 'Michaelibad · Brust · Pace 2:12' },
      { id: 's6', when: 'Sa 12.12., 10:05', title: '2.000 m in 43 min', sub: 'Westbad · Gemischt · Pace 2:09' }
    ],
    arbeitszeit: [
      { id: 'a1', when: 'Sa 26.12.', title: '08:30–17:15 · 8:15 h', sub: 'Büro · Saldo +0:27 h' },
      { id: 'a2', when: 'Mi 23.12.', title: '08:00–16:30 · 8:00 h', sub: 'Homeoffice · Saldo +0:12 h' },
      { id: 'a3', when: 'Mo 21.12.', title: '08:15–17:30 · 8:45 h', sub: 'Büro · Saldo +0:57 h' }
    ]
  };

  var notices = [
    { level: 'warning', app: 'arbeit', text: 'Arbeitszeit für Di, 22.12. fehlt', action: 'Nachtragen', form: 'arbeitszeit' },
    { level: 'info', app: 'energie', text: 'Zählerstand fällig, letzter vor 6 Tagen', action: 'Erfassen', form: null }
  ];

  var notifications = [
    { title: 'Arbeit 1.3.0 installiert', body: 'Neu: Saldo pro Monat und Urlaubsübersicht.', when: 'vor 2 Std.', unread: true },
    { title: 'Import „Garmin Schwimmen“ fertig', body: '2 neue Einträge übernommen.', when: 'heute, 06:00', unread: true },
    { title: 'Ziel erreicht', body: 'Schwimmen: 3.000 m diese Woche.', when: 'heute, 07:12', unread: false }
  ];

  // Reports. Every report: kpis, notice, chart (bars + optional line/goal), optional heatmap, table, optional variable (select).
  var swimWeekly = [2500, 3000, 1500, 3500, 3000, 2000, 4000, 3500, 2500, 3000, 2500, 3250];
  function moving(vals, n) {
    return vals.map(function (v, i) { var s = vals.slice(Math.max(0, i - n + 1), i + 1); return s.reduce(function (a, b) { return a + b; }, 0) / s.length; });
  }
  var heat = [], seed = 7;
  for (var i = 0; i < 84; i++) { seed = (seed * 9301 + 49297) % 233280; var r = seed / 233280; heat.push(r > 0.72 ? 2 : r > 0.45 ? 1 : 0); }
  heat[83] = 1; heat[79] = 1;

  var reports = {
    schwimmen: {
      app: 'sport', name: 'Schwimmen: Verlauf', periods: ['4 Wochen', '12 Wochen', 'Jahr'], period: 1,
      kpis: [
        { label: 'Distanz', value: '35,3', unit: 'km', delta: '+12 %', dir: 1 },
        { label: 'Ø Pace', value: '2:06', unit: '/100 m', delta: '−4 s', dir: 1 },
        { label: 'Einheiten', value: '24', unit: '', delta: '2 pro Woche', dir: 0 }
      ],
      headline: { label: 'Schwimmen, diese Woche', value: '3.250', unit: 'm', note: 'Ziel 3.000 m erreicht', rest: 'in 7 von 12 Wochen' },
      notice: { level: 'info', text: 'Ziel 3.000 m pro Woche in 7 von 12 Wochen erreicht.' },
      chart: { title: 'Distanz pro Woche', labels: ['41', '42', '43', '44', '45', '46', '47', '48', '49', '50', '51', '52'].map(function (w) { return 'KW ' + w; }),
        values: swimWeekly, line: moving(swimWeekly, 4), goal: 3000, max: 4500, ticks: [0, 2000, 4000], tick: function (v) { return v ? (v / 1000) + ' km' : '0'; },
        tip: function (v) { return fmt(v) + ' m'; }, lineLabel: 'Ø 4 Wochen', goalLabel: 'Ziel 3.000 m' },
      heat: { title: 'Trainingstage', values: heat },
      table: { cols: ['Datum', 'Bad', 'm', 'Pace'], align: ['', '', 'r', 'r'], rows: [
        ['So 27.12.', 'Westbad', '1.500', '2:08'], ['Mi 23.12.', 'Nordbad', '1.750', '2:07'], ['Mo 21.12.', 'Westbad', '1.000', '2:00'],
        ['Fr 18.12.', 'Westbad', '1.500', '2:04'], ['Di 15.12.', 'Michaelibad', '1.000', '2:12']] },
      entries: 'schwimmen'
    },
    arbeit: {
      app: 'arbeit', name: 'Arbeitszeiten', variable: { label: 'Monat', options: ['Oktober 2026', 'November 2026', 'Dezember 2026'], value: 2 },
      kpis: [
        { label: 'Saldo gesamt', value: '+4:15', unit: 'h', delta: '+0:40 h im Dez.', dir: 1 },
        { label: 'Dezember', value: '118:30', unit: 'h', delta: 'Soll 117:00', dir: 0 },
        { label: 'Urlaub übrig', value: '6', unit: 'Tage', delta: 'von 30', dir: 0 }
      ],
      headline: { label: 'Saldo, Stand heute', value: '+4:15', unit: 'h', note: 'Dezember +0:40 h', rest: '1 Tag fehlt (Di 22.12.)' },
      notice: { level: 'warning', text: 'Arbeitszeit für Di, 22.12. fehlt.', action: 'Nachtragen', form: 'arbeitszeit' },
      chart: { title: 'Stunden pro Woche', labels: ['KW 49', 'KW 50', 'KW 51', 'KW 52'], values: [40.5, 38.25, 41, 24.25], goal: 39, max: 45,
        ticks: [0, 20, 40], tick: function (v) { return v + ' h'; }, tip: function (v) { return hm(v * 60) + ' h'; }, goalLabel: 'Soll 39 h' },
      table: { cols: ['Tag', 'Ort', 'Ist', 'Saldo'], align: ['', '', 'r', 'r'], rows: [
        ['Sa 26.12.', 'Büro', '8:15', '+0:27'], ['Di 22.12.', '–', 'fehlt', ''], ['Mi 23.12.', 'Homeoffice', '8:00', '+0:12'],
        ['Mo 21.12.', 'Büro', '8:45', '+0:57'], ['Fr 18.12.', 'Büro', '7:30', '−0:18']] },
      entries: 'arbeitszeit'
    }
  };

  var paths = {
    plus: 'M12 5v14M5 12h14', home: 'M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z',
    chart: 'M3 3v18h18M8 17v-5M13 17V8M18 17v-9', list: 'M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01',
    more: 'M5 12h.01M12 12h.01M19 12h.01', search: 'M11 4a7 7 0 1 0 0 14 7 7 0 1 0 0-14zM21 21l-4.3-4.3',
    check: 'M20 6 9 17l-5-5', right: 'm9 18 6-6-6-6', left: 'm15 18-6-6 6-6', down: 'm6 9 6 6 6-6', x: 'M18 6 6 18M6 6l12 12',
    bell: 'M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10.3 21a1.94 1.94 0 0 0 3.4 0',
    alert: 'M12 9v4M12 17h.01M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z',
    info: 'M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18zM12 16v-4M12 8h.01', clock: 'M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18zM12 7v5l3 2',
    trash: 'M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6', edit: 'M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z',
    star: 'm12 3 2.8 5.7 6.2.9-4.5 4.4 1 6.2L12 17.3 6.5 20.2l1-6.2L3 9.6l6.2-.9z', wifi: 'M2 2l20 20M8.5 16.4a5 5 0 0 1 7 0M12 20h.01M5 12.9a10 10 0 0 1 5.2-2.8M19 12.9a10 10 0 0 0-2.3-1.6M2 8.8a15 15 0 0 1 4.2-2.6M22 8.8A15 15 0 0 0 11.3 5',
    copy: 'M9 9h11v11H9zM5 15H4V4h11v1', store: 'M3 9h18l-1.5-5h-15zM5 9v11h14V9M9 20v-6h6v6'
  };
  function icon(name, cls) {
    return '<svg class="i' + (cls ? ' ' + cls : '') + '" viewBox="0 0 24 24" aria-hidden="true"><path d="' + paths[name] + '"/></svg>';
  }

  // Bars with optional goal line and moving average line. Colors come from CSS classes.
  function bars(c, opts) {
    opts = opts || {};
    var w = Math.max(280, Math.round(opts.w || 320)), h = opts.h || 150, padL = 32, padB = 18, padT = 8, vals = c.values;
    var cw = (w - padL) / vals.length, bw = Math.min(40, Math.max(6, cw - 8));
    var y = function (v) { return padT + (h - padT - padB) * (1 - v / c.max); };
    var s = '<svg class="chart" viewBox="0 0 ' + w + ' ' + h + '" role="img" aria-label="' + c.title + (c.goalLabel ? ', ' + c.goalLabel : '') + '">';
    c.ticks.forEach(function (g) {
      s += '<line x1="' + padL + '" x2="' + w + '" y1="' + y(g) + '" y2="' + y(g) + '" class="c-grid"/>';
      s += '<text x="' + (padL - 6) + '" y="' + (y(g) + 3.5) + '" text-anchor="end" class="c-axis">' + c.tick(g) + '</text>';
    });
    var every = cw < 34 ? 3 : 1;
    vals.forEach(function (v, i) {
      var x = padL + i * cw + (cw - bw) / 2, last = i === vals.length - 1;
      s += '<rect x="' + x + '" y="' + y(v) + '" width="' + bw + '" height="' + (y(0) - y(v)) + '" rx="2" class="' + (last ? 'c-bar c-bar-now' : 'c-bar') + '"><title>' + c.labels[i] + ': ' + c.tip(v) + '</title></rect>';
      if (i % every === every - 1 || last) {
        var edge = last && every > 1;
        s += '<text x="' + (edge ? x + bw : x + bw / 2) + '" y="' + (h - 4) + '" text-anchor="' + (edge ? 'end' : 'middle') + '" class="c-axis">' + c.labels[i] + '</text>';
      }
    });
    if (c.line && opts.line !== false) {
      s += '<path d="' + c.line.map(function (v, i) { return (i ? 'L' : 'M') + (padL + i * cw + cw / 2).toFixed(1) + ' ' + y(v).toFixed(1); }).join('') + '" class="c-line"/>';
    }
    if (c.goal) s += '<line x1="' + padL + '" x2="' + w + '" y1="' + y(c.goal) + '" y2="' + y(c.goal) + '" class="c-goal"/>';
    return s + '</svg>';
  }

  // 12 x 7 activity heatmap, columns are weeks.
  function heatmap(values, cell) {
    cell = cell || 20; var gap = 3, cols = Math.ceil(values.length / 7);
    var s = '<svg class="heat" viewBox="0 0 ' + cols * (cell + gap) + ' ' + 7 * (cell + gap) + '" role="img" aria-label="Trainingstage der letzten 12 Wochen">';
    values.forEach(function (v, i) {
      s += '<rect x="' + Math.floor(i / 7) * (cell + gap) + '" y="' + (i % 7) * (cell + gap) + '" width="' + cell + '" height="' + cell + '" rx="2" class="h' + v + '"/>';
    });
    return s + '</svg>';
  }

  // Charts render with the real container width, so text stays at its pixel size on phones, tablets and desktops.
  // Markup: <div data-chart="<report key>" data-h="150"></div>; re-rendered on resize.
  function mountCharts(root) {
    (root || document).querySelectorAll('[data-chart]').forEach(function (el) {
      var w = el.clientWidth || 320;
      if (el._w === w && el.firstChild) return;
      el._w = w;
      el.innerHTML = bars(reports[el.dataset.chart].chart, { w: w, h: +(el.dataset.h || 150), line: el.dataset.line !== 'off' });
    });
  }
  var resizeFrame;
  window.addEventListener('resize', function () {
    cancelAnimationFrame(resizeFrame);
    resizeFrame = requestAnimationFrame(function () { mountCharts(document); });
  });

  function esc(s) { return String(s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]; }); }

  window.J = {
    apps: apps, app: function (id) { return byId[id]; }, recent: recent, dayNames: dayNames, notices: notices, notifications: notifications,
    forms: forms, defaults: defaults, entries: entries, reports: reports, icon: icon, bars: bars, heatmap: heatmap, mountCharts: mountCharts, fmt: fmt, hm: hm, esc: esc
  };
})();
