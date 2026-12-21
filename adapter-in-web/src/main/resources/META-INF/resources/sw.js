// Service worker of the web app.
// No fetch handler and no caching: all requests keep going straight to the server.
// It shows web push notifications and opens the app when one is tapped.

self.addEventListener('install', function () {
  self.skipWaiting();
});

self.addEventListener('activate', function (event) {
  event.waitUntil(self.clients.claim());
});

self.addEventListener('push', function (event) {
  var data = {};
  try {
    data = event.data ? event.data.json() : {};
  } catch (e) {
    data = { body: event.data ? event.data.text() : '' };
  }
  var url = data.id ? '/ui/notifications/' + encodeURIComponent(data.id) + '/open' : (data.link || '/ui/notifications');
  var tasks = [
    self.registration.showNotification(data.title || '__PROJECT_NAME__', {
      body: data.body || '',
      tag: data.tag || undefined,
      icon: '/icon-192.png',
      badge: '/icon-192.png',
      data: { url: url }
    })
  ];
  // let open pages refresh their notification badge
  tasks.push(self.clients.matchAll({ type: 'window' }).then(function (clients) {
    clients.forEach(function (client) { client.postMessage({ type: 'notifications-changed' }); });
  }));
  if (typeof data.unreadCount === 'number' && self.navigator && 'setAppBadge' in self.navigator) {
    tasks.push(self.navigator.setAppBadge(data.unreadCount).catch(function () {}));
  }
  event.waitUntil(Promise.all(tasks));
});

self.addEventListener('notificationclick', function (event) {
  event.notification.close();
  var url = new URL((event.notification.data && event.notification.data.url) || '/ui/notifications', self.location.origin).href;
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(function (clients) {
      for (var i = 0; i < clients.length; i++) {
        var client = clients[i];
        if (new URL(client.url).origin === self.location.origin && 'focus' in client) {
          return client.focus().then(function (focused) { return (focused || client).navigate(url); });
        }
      }
      return self.clients.openWindow(url);
    })
  );
});
