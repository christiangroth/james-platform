// Loading feedback for all pages (styles in shell.css, section "Loading feedback"). Loaded synchronously in <head>, so window.JamesLoading exists before any page script.
// - A thin bar at the top shows running work; it only appears after a short delay, so fast operations do not flicker. Parallel operations are counted.
// - Leaving the page (link click, form submit, beforeunload) starts the bar automatically; a return from the back-forward cache resets it.
// - ready() ends the boot state of pages rendered with html[data-loading] (pages that render their content client side): the loader fades out, the content fades in.
// window.fetch is deliberately not wrapped: pages that poll would make the bar flicker. Pages track their own requests with track().
(function () {
  if (window.JamesLoading) return;
  var root = document.documentElement, DELAY = 150, LEAVE_TIMEOUT = 15000, BOOT_TIMEOUT = 20000;
  var count = 0, showTimer = null, leaveTimer = null, leaving = false, bar = null;

  function element() {
    if (!bar) {
      bar = document.createElement('div');
      bar.className = 'load-bar';
      bar.setAttribute('aria-hidden', 'true');
      bar.setAttribute('data-testid', 'load-bar');
      (document.body || root).appendChild(bar);
    }
    return bar;
  }

  function start() {
    count++;
    if (count === 1 && !showTimer) showTimer = setTimeout(function () { showTimer = null; if (count > 0) element().classList.add('on'); }, DELAY);
  }

  function done() {
    if (count > 0) count--;
    if (count > 0) return;
    clearTimeout(showTimer); showTimer = null;
    if (bar) bar.classList.remove('on');
  }

  function track(promise) {
    start();
    return Promise.resolve(promise).finally(done);
  }

  function ready() {
    if (!root.hasAttribute('data-loading')) return;
    root.removeAttribute('data-loading');
    root.setAttribute('data-loaded', '');
    setTimeout(function () {
      root.removeAttribute('data-loaded');
      var loader = document.querySelector('.boot-loader');
      if (loader) loader.remove();
    }, 800);
  }

  // Navigation away: the bar runs until the next page replaces this one. If the page stays (download, mailto, aborted navigation), it ends by itself.
  function leave() {
    if (leaving) return;
    leaving = true;
    start();
    leaveTimer = setTimeout(reset, LEAVE_TIMEOUT);
  }

  function reset() {
    clearTimeout(leaveTimer); leaveTimer = null;
    leaving = false; count = 0;
    done();
  }

  function isNavigation(e) {
    if (e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return false;
    var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
    if (!a || a.hasAttribute('download')) return false;
    var target = a.getAttribute('target');
    if (target && target !== '_self') return false;
    var url;
    try { url = new URL(a.href, location.href); } catch (err) { return false; }
    if (url.origin !== location.origin || !/^https?:$/.test(url.protocol)) return false;
    return !(url.hash && url.pathname === location.pathname && url.search === location.search);
  }

  // Checked after all handlers ran: only navigations nobody prevented count.
  document.addEventListener('click', function (e) {
    if (!isNavigation(e)) return;
    setTimeout(function () { if (!e.defaultPrevented) leave(); }, 0);
  });
  document.addEventListener('submit', function (e) {
    var form = e.target, target = form.getAttribute('target');
    if (form.getAttribute('method') === 'dialog' || (target && target !== '_self')) return;
    setTimeout(function () { if (!e.defaultPrevented) leave(); }, 0);
  });
  addEventListener('beforeunload', leave);
  addEventListener('pageshow', function (e) { if (e.persisted) { reset(); ready(); } });

  // Safety net: a page that never calls ready() (script error) still shows its content eventually.
  if (root.hasAttribute('data-loading')) setTimeout(ready, BOOT_TIMEOUT);

  window.JamesLoading = { start: start, done: done, track: track, ready: ready };
})();
