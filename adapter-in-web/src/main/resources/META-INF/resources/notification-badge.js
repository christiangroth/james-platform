// Keeps the navbar bell badge and the app icon badge of the installed home screen app in sync with the unread count.
(function () {
  var badge = document.getElementById('navbar-notifications-badge');
  if (!badge) return;

  function show(count) {
    badge.textContent = count;
    badge.classList.toggle('d-none', count === 0);
    if ('setAppBadge' in navigator) {
      (count > 0 ? navigator.setAppBadge(count) : navigator.clearAppBadge()).catch(function () {});
    }
  }

  window.refreshNotificationBadge = function () {
    fetch('/ui/notifications/unread-count')
      .then(function (response) { return response.ok ? response.json() : null; })
      .then(function (data) { if (data) show(data.count); })
      .catch(function () {});
  };

  show(parseInt(badge.dataset.count, 10) || 0);
  // refresh when the app comes back to the foreground or the service worker received a push
  document.addEventListener('visibilitychange', function () {
    if (document.visibilityState === 'visible') window.refreshNotificationBadge();
  });
  if ('serviceWorker' in navigator) {
    navigator.serviceWorker.addEventListener('message', function (event) {
      if (event.data && event.data.type === 'notifications-changed') window.refreshNotificationBadge();
    });
  }
})();
