/*
 * Behaviour of the light user layout (shell.html): capture picker and capture sheet, toasts with undo, theme switch, and a small stand-in for the
 * few Bootstrap components the shared page markup uses (modal, collapse, tab, dropdown, alert), so user pages need no Bootstrap download.
 */
(function (global) {
    'use strict';

    var doc = global.document;
    var texts = {};

    function $(id) { return doc.getElementById(id); }

    function el(tag, className, text) {
        var node = doc.createElement(tag);
        if (className) { node.className = className; }
        if (text !== undefined && text !== null) { node.textContent = text; }
        return node;
    }

    function appIcon(name) {
        var svg = icon(name);
        svg.setAttribute('class', 'ai');
        svg.firstChild.setAttribute('href', '#ai-' + name);
        return svg;
    }

    function icon(name) {
        var svg = doc.createElementNS('http://www.w3.org/2000/svg', 'svg');
        svg.setAttribute('class', 'i');
        svg.setAttribute('aria-hidden', 'true');
        var use = doc.createElementNS('http://www.w3.org/2000/svg', 'use');
        use.setAttribute('href', '#i-' + name);
        svg.appendChild(use);
        return svg;
    }

    // ---- Bootstrap stand-in -------------------------------------------------------------------------------------------------------------

    function dispatch(target, name, related) {
        var event = new CustomEvent(name, { bubbles: true, cancelable: true });
        event.relatedTarget = related || null;
        target.dispatchEvent(event);
        return event;
    }

    function instanceStore(key, create) {
        return {
            getInstance: function (target) { return target && target[key] ? target[key] : null; },
            getOrCreateInstance: function (target, options) {
                if (!target) { return null; }
                if (!target[key]) { target[key] = create(target, options || {}); }
                return target[key];
            }
        };
    }

    function Modal(target) {
        this.el = target;
    }
    Modal.prototype.show = function (related) {
        var target = this.el;
        if (target.classList.contains('show') || dispatch(target, 'show.bs.modal', related).defaultPrevented) { return; }
        target.classList.add('show');
        target.style.display = '';
        target.removeAttribute('aria-hidden');
        target.setAttribute('aria-modal', 'true');
        target.setAttribute('role', 'dialog');
        doc.body.classList.add('locked');
        var focusable = target.querySelector('input:not([type=hidden]), select, textarea, button:not(.btn-close)');
        if (focusable) { setTimeout(function () { focusable.focus(); }, 30); }
        dispatch(target, 'shown.bs.modal', related);
    };
    Modal.prototype.hide = function () {
        var target = this.el;
        if (!target.classList.contains('show') || dispatch(target, 'hide.bs.modal').defaultPrevented) { return; }
        target.classList.remove('show');
        target.setAttribute('aria-hidden', 'true');
        if (!doc.querySelector('.modal.show, .sheet.on')) { doc.body.classList.remove('locked'); }
        dispatch(target, 'hidden.bs.modal');
    };
    Modal.prototype.toggle = function (related) {
        if (this.el.classList.contains('show')) { this.hide(); } else { this.show(related); }
    };

    function Collapse(target, options) {
        this.el = target;
        this.parent = options && options.parent ? doc.querySelector(options.parent) : null;
        if (!this.parent && target.getAttribute('data-bs-parent')) { this.parent = doc.querySelector(target.getAttribute('data-bs-parent')); }
    }
    Collapse.prototype.toggleButtons = function (open) {
        var id = this.el.id;
        if (!id) { return; }
        doc.querySelectorAll('[data-bs-toggle="collapse"]').forEach(function (button) {
            var selector = button.getAttribute('data-bs-target') || button.getAttribute('href');
            if (selector === '#' + id) {
                button.classList.toggle('collapsed', !open);
                button.setAttribute('aria-expanded', open ? 'true' : 'false');
            }
        });
    };
    Collapse.prototype.show = function () {
        var self = this;
        if (self.parent) {
            self.parent.querySelectorAll('.collapse.show').forEach(function (other) {
                if (other !== self.el) { bootstrap.Collapse.getOrCreateInstance(other).hide(); }
            });
        }
        dispatch(self.el, 'show.bs.collapse');
        self.el.classList.add('show');
        self.toggleButtons(true);
        dispatch(self.el, 'shown.bs.collapse');
    };
    Collapse.prototype.hide = function () {
        dispatch(this.el, 'hide.bs.collapse');
        this.el.classList.remove('show');
        this.toggleButtons(false);
        dispatch(this.el, 'hidden.bs.collapse');
    };
    Collapse.prototype.toggle = function () {
        if (this.el.classList.contains('show')) { this.hide(); } else { this.show(); }
    };

    function Tab(target) {
        this.el = target;
    }
    Tab.prototype.show = function () {
        var link = this.el;
        var selector = link.getAttribute('data-bs-target') || link.getAttribute('href');
        var pane = selector ? doc.querySelector(selector) : null;
        var list = link.closest('.nav');
        if (list) {
            list.querySelectorAll('[data-bs-toggle="tab"], [data-bs-toggle="pill"]').forEach(function (other) {
                other.classList.remove('active');
                other.setAttribute('aria-selected', 'false');
            });
        }
        link.classList.add('active');
        link.setAttribute('aria-selected', 'true');
        if (pane && pane.parentElement) {
            Array.prototype.forEach.call(pane.parentElement.children, function (sibling) { sibling.classList.remove('active', 'show'); });
            pane.classList.add('active', 'show');
        }
        dispatch(link, 'shown.bs.tab');
    };

    function Dropdown(target) {
        this.el = target;
    }
    Dropdown.prototype.menu = function () {
        return this.el.parentElement ? this.el.parentElement.querySelector('.dropdown-menu') : null;
    };
    Dropdown.prototype.hide = function () {
        var menu = this.menu();
        if (menu) { menu.classList.remove('show'); }
        this.el.setAttribute('aria-expanded', 'false');
    };
    Dropdown.prototype.toggle = function () {
        var menu = this.menu();
        if (!menu) { return; }
        var open = !menu.classList.contains('show');
        closeDropdowns();
        menu.classList.toggle('show', open);
        this.el.setAttribute('aria-expanded', open ? 'true' : 'false');
    };

    function closeDropdowns() {
        doc.querySelectorAll('.dropdown-menu.show').forEach(function (menu) { menu.classList.remove('show'); });
        doc.querySelectorAll('[data-bs-toggle="dropdown"][aria-expanded="true"]').forEach(function (button) { button.setAttribute('aria-expanded', 'false'); });
    }

    var bootstrap = {
        Modal: Object.assign(Modal, instanceStore('__modal', function (target) { return new Modal(target); })),
        Collapse: Object.assign(Collapse, instanceStore('__collapse', function (target, options) { return new Collapse(target, options); })),
        Tab: Object.assign(Tab, instanceStore('__tab', function (target) { return new Tab(target); })),
        Dropdown: Object.assign(Dropdown, instanceStore('__dropdown', function (target) { return new Dropdown(target); }))
    };
    global.bootstrap = bootstrap;

    function targetOf(trigger) {
        var selector = trigger.getAttribute('data-bs-target') || trigger.getAttribute('href');
        return selector && selector.charAt(0) === '#' ? doc.querySelector(selector) : null;
    }

    doc.addEventListener('click', function (event) {
        var trigger = event.target.closest('[data-bs-toggle], [data-bs-dismiss]');
        if (!trigger) {
            if (!event.target.closest('.dropdown-menu')) { closeDropdowns(); }
            var openModal = event.target.classList && event.target.classList.contains('modal') && event.target.classList.contains('show') ? event.target : null;
            if (openModal && openModal.getAttribute('data-bs-backdrop') !== 'static') { bootstrap.Modal.getOrCreateInstance(openModal).hide(); }
            return;
        }
        var toggle = trigger.getAttribute('data-bs-toggle');
        var dismiss = trigger.getAttribute('data-bs-dismiss');
        if (toggle === 'modal') {
            event.preventDefault();
            var modal = targetOf(trigger);
            if (modal) { bootstrap.Modal.getOrCreateInstance(modal).show(trigger); }
        } else if (toggle === 'collapse') {
            event.preventDefault();
            var panel = targetOf(trigger);
            if (panel) { bootstrap.Collapse.getOrCreateInstance(panel).toggle(); }
        } else if (toggle === 'tab' || toggle === 'pill') {
            event.preventDefault();
            bootstrap.Tab.getOrCreateInstance(trigger).show();
        } else if (toggle === 'dropdown') {
            event.preventDefault();
            event.stopPropagation();
            bootstrap.Dropdown.getOrCreateInstance(trigger).toggle();
        } else if (dismiss === 'modal' || dismiss === 'offcanvas') {
            var container = trigger.closest(dismiss === 'modal' ? '.modal' : '.offcanvas');
            if (container && dismiss === 'modal') { bootstrap.Modal.getOrCreateInstance(container).hide(); }
            if (container && dismiss === 'offcanvas') { container.classList.remove('show'); }
        } else if (dismiss === 'alert') {
            var alert = trigger.closest('.alert');
            if (alert) { alert.classList.add('d-none'); }
        }
        if (toggle === 'offcanvas') {
            var canvas = targetOf(trigger);
            if (canvas) { canvas.classList.toggle('show'); }
        }
    });

    doc.addEventListener('keydown', function (event) {
        if (event.key !== 'Escape') { return; }
        closeDropdowns();
        var openModal = doc.querySelector('.modal.show');
        if (openModal) { bootstrap.Modal.getOrCreateInstance(openModal).hide(); return; }
        if (sheet && sheet.classList.contains('on')) { closeSheet(); }
    });

    // ---- toast with undo ----------------------------------------------------------------------------------------------------------------

    var toastTimer = null;

    function toast(message, options) {
        var box = $('toast');
        if (!box || !message) { return; }
        options = options || {};
        if (toastTimer) { clearTimeout(toastTimer); }
        box.innerHTML = '';
        box.classList.toggle('err', !!options.error);
        box.appendChild(icon(options.error ? 'alert' : 'check'));
        box.appendChild(el('span', null, message));
        if (options.actionLabel) {
            var action = el('button', null, options.actionLabel);
            action.type = 'button';
            action.setAttribute('data-testid', 'toast-action');
            action.addEventListener('click', function () {
                hideToast();
                options.action();
            });
            box.appendChild(action);
        }
        box.classList.add('on');
        toastTimer = setTimeout(function () {
            hideToast();
            if (options.onTimeout) { options.onTimeout(); }
        }, options.duration || 3500);
    }

    function hideToast() {
        var box = $('toast');
        if (box) { box.classList.remove('on'); }
        if (toastTimer) { clearTimeout(toastTimer); toastTimer = null; }
    }

    // A toast to show after a reload (e.g. "Saved" once the sheet saved an entry and the page shows the new data).
    function toastAfterReload(message) {
        try { sessionStorage.setItem('james-toast', message); } catch (e) { /* no storage: no toast */ }
    }

    function pendingToast() {
        try {
            var message = sessionStorage.getItem('james-toast');
            if (message) {
                sessionStorage.removeItem('james-toast');
                toast(message);
            }
        } catch (e) { /* no storage */ }
    }

    // Deleting is deferred while the undo toast is visible; leaving the page sends it right away.
    var pendingDelete = null;

    function sendDelete(job) {
        return fetch(job.url, { method: 'POST', headers: { 'Accept': 'application/json' }, keepalive: true })
            .then(function (response) { return response.json(); })
            .then(function (result) {
                if (!result.ok) {
                    restore(job);
                    toast(result.message || texts.networkError, { error: true });
                }
            })
            .catch(function () {
                restore(job);
                toast(texts.networkError, { error: true });
            });
    }

    function restore(job) {
        job.hidden.forEach(function (node) { node.classList.remove('d-none'); });
    }

    function flushDelete() {
        if (!pendingDelete) { return; }
        var job = pendingDelete;
        pendingDelete = null;
        sendDelete(job);
    }

    function deleteWithUndo(url, objectId) {
        flushDelete();
        var hidden = objectId ? Array.prototype.slice.call(doc.querySelectorAll('[data-object-id="' + objectId + '"]')) : [];
        hidden.forEach(function (node) { node.classList.add('d-none'); });
        var job = { url: url, hidden: hidden };
        pendingDelete = job;
        toast(texts.deleted, {
            duration: 6000,
            actionLabel: texts.undo,
            action: function () {
                pendingDelete = null;
                restore(job);
            },
            onTimeout: function () {
                if (pendingDelete === job) {
                    pendingDelete = null;
                    sendDelete(job).then(function () {
                        if (!hidden.length) { global.location.reload(); }
                    });
                }
            }
        });
    }

    global.addEventListener('pagehide', flushDelete);

    // ---- sheet: capture picker and embedded capture/edit form ---------------------------------------------------------------------------

    var sheet = null;
    var scrim = null;
    var lastFocus = null;

    function openSheet(build, formMode) {
        lastFocus = doc.activeElement;
        sheet.innerHTML = '';
        sheet.classList.toggle('form', !!formMode);
        sheet.appendChild(el('div', 'grip'));
        build(sheet);
        sheet.classList.add('on');
        scrim.classList.add('on');
        doc.body.classList.add('locked');
    }

    function closeSheet() {
        sheet.classList.remove('on');
        scrim.classList.remove('on');
        if (!doc.querySelector('.modal.show')) { doc.body.classList.remove('locked'); }
        setTimeout(function () {
            if (!sheet.classList.contains('on')) { sheet.innerHTML = ''; }
        }, 300);
        if (lastFocus && lastFocus.focus) { lastFocus.focus(); }
    }

    function sheetHeader(title, subtitle) {
        var header = el('header');
        var titles = el('div');
        var heading = el('h2', null, title);
        heading.id = 'sheet-title';
        titles.appendChild(heading);
        if (subtitle) { titles.appendChild(el('small', null, subtitle)); }
        header.appendChild(titles);
        var close = el('button', 'x');
        close.type = 'button';
        close.setAttribute('aria-label', texts.close);
        close.setAttribute('data-testid', 'sheet-close');
        close.appendChild(icon('x'));
        close.addEventListener('click', closeSheet);
        header.appendChild(close);
        return header;
    }

    function withEmbed(url) {
        return url + (url.indexOf('?') >= 0 ? '&' : '?') + 'embed=1';
    }

    function openForm(url, title, subtitle) {
        openSheet(function (container) {
            container.appendChild(sheetHeader(title, subtitle));
            var frame = el('iframe');
            frame.src = withEmbed(url);
            frame.title = title;
            frame.setAttribute('data-testid', 'sheet-frame');
            container.appendChild(frame);
            // the bar runs until the form in the sheet has loaded
            var loaded = null;
            if (global.JamesLoading) { global.JamesLoading.track(new Promise(function (resolve) { loaded = resolve; })); }
            frame.addEventListener('load', function () {
                if (loaded) { loaded(); loaded = null; }
                try {
                    var field = frame.contentDocument.querySelector('form input:not([type=hidden]), form select, form textarea');
                    if (field && global.matchMedia('(min-width: 700px)').matches) { field.focus(); }
                } catch (e) { /* cross-origin never happens, the form is same-origin */ }
            });
        }, true);
    }

    var optionsPromise = null;

    function loadOptions() {
        if (!optionsPromise) {
            optionsPromise = fetch('/ui/user/capture/options', { headers: { 'Accept': 'application/json' } })
                .then(function (response) { return response.ok ? response.json() : []; })
                .catch(function () { optionsPromise = null; return []; });
            if (global.JamesLoading) { global.JamesLoading.track(optionsPromise); }
        }
        return optionsPromise;
    }

    function openPicker() {
        openSheet(function (container) {
            container.appendChild(sheetHeader(texts.pickerTitle));
            var search = el('label', 'search');
            search.appendChild(icon('search'));
            var input = el('input');
            input.type = 'search';
            input.placeholder = texts.search;
            input.setAttribute('aria-label', texts.search);
            input.setAttribute('data-testid', 'picker-search');
            search.appendChild(input);
            container.appendChild(search);
            var list = el('div', 'pk');
            list.setAttribute('data-testid', 'picker-list');
            container.appendChild(list);
            loadOptions().then(function (apps) {
                renderPicker(list, apps, '');
                input.addEventListener('input', function () { renderPicker(list, apps, input.value); });
                if (global.matchMedia('(min-width: 700px)').matches) { input.focus(); }
            });
        });
    }

    function renderPicker(list, apps, query) {
        list.innerHTML = '';
        var needle = query.trim().toLowerCase();
        var count = 0;
        apps.forEach(function (app) {
            var appMatches = !needle || app.name.toLowerCase().indexOf(needle) >= 0;
            var entities = app.entities.filter(function (entity) { return appMatches || entity.name.toLowerCase().indexOf(needle) >= 0; });
            if (!entities.length) { return; }
            var heading = el('h3', 'c-' + app.color);
            heading.appendChild(appIcon(app.icon));
            heading.appendChild(doc.createTextNode(app.name));
            list.appendChild(heading);
            entities.forEach(function (entity) {
                count++;
                var button = el('button');
                button.type = 'button';
                button.setAttribute('data-testid', 'picker-entity');
                button.appendChild(el('span', null, entity.name));
                button.appendChild(icon('plus'));
                button.addEventListener('click', function () {
                    openForm('/ui/user/apps/' + app.installedAppId + '/data/new?entityId=' + encodeURIComponent(entity.id), entity.name, app.name);
                });
                list.appendChild(button);
            });
        });
        if (!count) { list.appendChild(el('p', 'none', apps.length ? texts.nothingFound : texts.noApps)); }
    }

    // Messages from the embedded form (same origin only).
    global.addEventListener('message', function (event) {
        if (event.origin !== global.location.origin || !event.data || typeof event.data !== 'object') { return; }
        var data = event.data;
        if (data.type === 'james-saved') {
            closeSheet();
            toastAfterReload(data.message || texts.saved);
            global.location.reload();
        } else if (data.type === 'james-delete') {
            closeSheet();
            deleteWithUndo(data.url, data.objectId);
        } else if (data.type === 'james-close') {
            closeSheet();
        } else if (data.type === 'james-navigate' && data.url) {
            global.location.href = data.url;
        }
    });

    // ---- embedded side: the form page inside the sheet reports back instead of navigating ------------------------------------------------

    var embedded = doc.body && doc.body.classList.contains('embed') && global.parent !== global;
    global.JamesShell = {
        embedded: embedded,
        toast: toast,
        // Called by the form pages after a successful save/delete; returns true when the page runs inside the sheet and the sheet took over.
        saved: function (message) {
            if (!embedded) { return false; }
            global.parent.postMessage({ type: 'james-saved', message: message }, global.location.origin);
            return true;
        },
        requestDelete: function (url, objectId) {
            if (!embedded) { return false; }
            global.parent.postMessage({ type: 'james-delete', url: url, objectId: objectId }, global.location.origin);
            return true;
        },
        close: function () {
            if (!embedded) { return false; }
            global.parent.postMessage({ type: 'james-close' }, global.location.origin);
            return true;
        },
        openForm: openForm,
        deleteWithUndo: deleteWithUndo
    };

    // ---- capture form: one-tap values and the prominent (hero) field ----------------------------------------------------------------------

    doc.addEventListener('click', function (event) {
        var chip = event.target.closest('[data-quick-value]');
        if (!chip) { return; }
        var field = chip.closest('[data-testid="property-field"]');
        var target = field ? field.querySelector('[name^="prop_"]') : null;
        if (!target) { return; }
        if (target.type === 'checkbox') {
            target.checked = chip.getAttribute('data-quick-value') === 'true';
        } else {
            target.value = chip.getAttribute('data-quick-value');
        }
        if (global.resyncUnitFields && target.classList.contains('unit-hidden-value')) { global.resyncUnitFields(field); }
        field.querySelectorAll('[data-quick-value]').forEach(function (other) { other.setAttribute('aria-pressed', other === chip ? 'true' : 'false'); });
        target.dispatchEvent(new Event('input', { bubbles: true }));
        target.dispatchEvent(new Event('change', { bubbles: true }));
    });

    // Without a field marked as hero, the first number field of a create form is shown large.
    function markHero() {
        var form = $('createDataForm');
        if (!form || form.querySelector('.hero')) { return; }
        var fields = form.querySelectorAll('[data-testid="property-field"]');
        for (var i = 0; i < fields.length; i++) {
            if (fields[i].querySelector('input[type="number"]')) {
                fields[i].classList.add('hero');
                return;
            }
        }
    }

    // ---- init ---------------------------------------------------------------------------------------------------------------------------

    function init() {
        var config = $('shell-texts');
        texts = config ? JSON.parse(config.textContent) : {};
        sheet = $('sheet');
        scrim = $('scrim');
        if (scrim) { scrim.addEventListener('click', closeSheet); }
        doc.querySelectorAll('[data-picker]').forEach(function (button) {
            button.addEventListener('click', function (event) {
                event.preventDefault();
                openPicker();
            });
        });
        // Links that open a form in the sheet; without JavaScript they open the full page.
        doc.addEventListener('click', function (event) {
            var link = event.target.closest('a[data-sheet]');
            if (!link || !sheet || embedded || event.metaKey || event.ctrlKey || event.shiftKey) { return; }
            event.preventDefault();
            openForm(link.getAttribute('href'), link.getAttribute('data-sheet-title') || link.textContent.trim(), link.getAttribute('data-sheet-subtitle'));
        });
        // Embedded cancel links close the sheet.
        if (embedded) {
            doc.querySelectorAll('[data-testid="cancel-button"], [data-testid="edit-cancel-button"]').forEach(function (link) {
                link.addEventListener('click', function (event) {
                    event.preventDefault();
                    global.JamesShell.close();
                });
            });
        }
        var themeSwitch = $('theme-switch');
        if (themeSwitch) {
            themeSwitch.checked = doc.documentElement.getAttribute('data-theme') === 'dark';
            themeSwitch.addEventListener('change', function () {
                var theme = themeSwitch.checked ? 'dark' : 'light';
                doc.documentElement.setAttribute('data-theme', theme);
                try { localStorage.setItem('theme', theme); } catch (e) { /* theme still applies for this page */ }
            });
        }
        markHero();
        pendingToast();
    }

    if (doc.readyState === 'loading') { doc.addEventListener('DOMContentLoaded', init); } else { init(); }
}(window));
