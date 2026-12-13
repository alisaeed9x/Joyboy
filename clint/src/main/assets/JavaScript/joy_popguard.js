(function () {
    if (window.__joyPopGuard) return;
    window.__joyPopGuard = true;

    function off() { try { return window.__joyPop && window.__joyPop.on() === false; } catch (e) { return false; } }

    var SLD = { co: 1, com: 1, net: 1, org: 1, gov: 1, edu: 1, ac: 1 };
    function site(h) {
        h = String(h || '').toLowerCase().replace(/^www\./, '');
        var p = h.split('.'), n = p.length;
        if (n <= 2) return h;
        if (p[n - 1].length === 2 && SLD[p[n - 2]]) return p.slice(-3).join('.');
        return p.slice(-2).join('.');
    }
    function siteOf(u) { try { return site(new URL(u, location.href).hostname); } catch (e) { return ''; } }
    function cross(u) { var s = siteOf(u); return !!s && s !== site(location.hostname); }

    var ALLOW = ['accounts.google.com', 'appleid.apple.com', 'facebook.com', 'login.microsoftonline.com', 'paypal.com', 't.me', 'wa.me', 'whatsapp.com'];
    function allowed(u) {
        try {
            var h = new URL(u, location.href).hostname.toLowerCase();
            for (var i = 0; i < ALLOW.length; i++) if (h === ALLOW[i] || h.endsWith('.' + ALLOW[i])) return true;
        } catch (e) {}
        return false;
    }

    var nativeOpen = window.open;
    function stub() {
        return { closed: true, close: function () {}, focus: function () {}, blur: function () {}, postMessage: function () {},
            document: { write: function () {}, close: function () {} }, location: { href: '', assign: function () {}, replace: function () {} } };
    }
    window.open = function (u) {
        if (off()) return nativeOpen.apply(window, arguments);
        if (u && String(u) !== 'about:blank' && (!cross(u) || allowed(u))) return nativeOpen.apply(window, arguments);
        return stub();
    };

    function anchorOf(el) {
        while (el && el !== document) { if (el.tagName === 'A' && el.href) return el; el = el.parentNode; }
        return null;
    }
    function suspicious(a, e) {
        if (!cross(a.href) || allowed(a.href)) return false;
        if (a.hasAttribute('download')) return false;
        if (e && e.isTrusted === false) return true;
        var cs, r;
        try { cs = getComputedStyle(a); r = a.getBoundingClientRect(); } catch (x) { return false; }
        var vw = innerWidth || 1, vh = innerHeight || 1;
        var big = r.width * r.height > vw * vh * 0.35;
        var pos = cs.position === 'fixed' || cs.position === 'absolute';
        var invisible = parseFloat(cs.opacity) < 0.05 || cs.visibility === 'hidden';
        var empty = !(a.textContent || '').trim() && !a.querySelector('img,svg,video,picture,canvas');
        if (invisible) return true;
        if (big && (pos || empty)) return true;
        if (pos && empty && (parseInt(cs.zIndex, 10) || 0) >= 1000) return true;
        return false;
    }
    ['click', 'auxclick', 'mousedown', 'mouseup'].forEach(function (t) {
        window.addEventListener(t, function (e) {
            if (off()) return;
            var a = anchorOf(e.target);
            if (a && suspicious(a, e)) { e.preventDefault(); e.stopImmediatePropagation(); }
        }, true);
    });

    var nativeClick = HTMLAnchorElement.prototype.click;
    HTMLAnchorElement.prototype.click = function () {
        if (!off() && this.href && !this.hasAttribute('download') && cross(this.href) && !allowed(this.href)) return;
        return nativeClick.apply(this, arguments);
    };
})();
