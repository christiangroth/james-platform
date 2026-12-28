// Service worker of the web app.
// It caches static assets so repeat visits do not download them again, shows web push notifications and opens the app when one is tapped.
// Pages, API calls, SSE streams and everything that is not a static asset keep going straight to the server.

var ASSET_CACHE = 'james-assets-v2';

self.addEventListener('install', function () {
  self.skipWaiting();
});

self.addEventListener('activate', function (event) {
  event.waitUntil(
    caches.keys()
      .then(function (names) {
        return Promise.all(names.filter(function (name) { return name !== ASSET_CACHE; }).map(function (name) { return caches.delete(name); }));
      })
      .then(function () { return self.clients.claim(); })
  );
});

// Own scripts, styles, icons and the manifest are referenced with ?v=<asset version or content hash>, so a cached response for exactly that URL never goes
// stale (cache first).
function isVersionedAsset(url) {
  return url.searchParams.has('v') && /\.(?:js|mjs|css|png|svg|ico|json)$/.test(url.pathname);
}

// Library files (webjars, no version in the URL), images and fonts: answer from the cache and refresh it in the background.
function isRevalidatedAsset(url) {
  return url.pathname.indexOf('/webjars/') === 0 || /\.(?:png|svg|ico|woff2?)$/.test(url.pathname);
}

// Drop entries of the same file with another ?v=, so the cache does not grow with every release.
function pruneOtherVersions(cache, url) {
  return cache.keys().then(function (requests) {
    return Promise.all(requests.filter(function (request) {
      var cached = new URL(request.url);
      return cached.pathname === url.pathname && cached.search !== url.search;
    }).map(function (request) { return cache.delete(request); }));
  });
}

self.addEventListener('fetch', function (event) {
  var request = event.request;
  if (request.method !== 'GET') return;
  var url = new URL(request.url);
  if (url.origin !== self.location.origin || url.pathname === '/sw.js') return;
  var versioned = isVersionedAsset(url);
  if (!versioned && !isRevalidatedAsset(url)) return;

  event.respondWith(caches.open(ASSET_CACHE).then(function (cache) {
    return cache.match(request).then(function (cached) {
      var fromNetwork = fetch(request).then(function (response) {
        if (response.ok && response.type === 'basic') {
          var stored = cache.put(request, response.clone());
          if (versioned) stored = stored.then(function () { return pruneOtherVersions(cache, url); });
          event.waitUntil(stored.catch(function () {}));
        }
        return response;
      });
      if (!cached) return fromNetwork;
      if (!versioned) event.waitUntil(fromNetwork.catch(function () {}));
      return cached;
    });
  }));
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
    self.registration.showNotification(data.title || 'James', {
      body: data.body || '',
      tag: data.tag || undefined,
      icon: '/icon-192.png?v=500847d729',
      badge: '/icon-192.png?v=500847d729',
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
