(function () {
    if (window.__joyPopupShield) return;
    try { Object.defineProperty(window, '__joyPopupShield', { value: true }); } catch (e) { window.__joyPopupShield = true; }

    var bridge = window.__joyPs;
    function on() { try { return !bridge || bridge.on(); } catch (e) { return true; } }
    function hit(kind, url) { try { if (bridge) bridge.hit(String(kind), String(url || '')); } catch (e) {} }

    var lastTrusted = 0;
    function mark(e) { if (e && e.isTrusted) lastTrusted = Date.now(); }
    ['pointerdown', 'mousedown', 'touchstart', 'click', 'keydown'].forEach(function (t) {
        window.addEventListener(t, mark, { capture: true, passive: true });
    });
    function recent() { return Date.now() - lastTrusted < 1200; }
    function activated() {
        try { return navigator.userActivation ? navigator.userActivation.isActive : recent(); } catch (e) { return recent(); }
    }

    function fakeWindow() {
        var d = { write: function () {}, writeln: function () {}, close: function () {}, open: function () {} };
        return { closed: false, close: function () {}, focus: function () {}, blur: function () {}, postMessage: function () {},
                 document: d, location: { href: '', assign: function () {}, replace: function () {} }, opener: null };
    }

    var nativeOpen = window.open;
    window.open = function () {
        if (!on()) return nativeOpen.apply(window, arguments);
        if (!(recent() && activated())) { hit('open', arguments[0]); return fakeWindow(); }
        return nativeOpen.apply(window, arguments);
    };

    var nativeAClick = HTMLAnchorElement.prototype.click;
    HTMLAnchorElement.prototype.click = function () {
        if (on() && !recent() && /^_(blank|top|parent)$/.test(this.target || '')) { hit('aclick', this.href); return; }
        return nativeAClick.apply(this, arguments);
    };

    function isTrap(el) {
        try {
            if (!el || el.nodeType !== 1) return false;
            var cs = getComputedStyle(el);
            if (cs.position !== 'fixed' && cs.position !== 'absolute') return false;
            var z = parseInt(cs.zIndex, 10);
            if (cs.position === 'fixed' ? !(z >= 1000000) : !(z >= 2147483000)) return false;
            var r = el.getBoundingClientRect();
            var vw = window.innerWidth || 1, vh = window.innerHeight || 1;
            if (r.width < vw * 0.7 || r.height < vh * 0.7) return false;
            var clear = parseFloat(cs.opacity) <= 0.03 || cs.visibility === 'hidden' ||
                ((cs.backgroundColor === 'rgba(0, 0, 0, 0)' || cs.backgroundColor === 'transparent') && cs.backgroundImage === 'none');
            if (!clear) return false;
            if ((el.innerText || '').trim().length) return false;
            if (el.querySelector('img,video,canvas,svg,input,button,textarea,select')) return false;
            return true;
        } catch (e) { return false; }
    }

    function kill(el, why) { try { el.remove(); } catch (e) { try { el.style.display = 'none'; } catch (e2) {} } hit(why, location.href); }

    document.addEventListener('click', function (e) {
        if (!on() || !e.isTrusted) return;
        var el = e.target, hops = 0;
        while (el && el !== document.documentElement && hops++ < 6) {
            if (isTrap(el)) { e.preventDefault(); e.stopImmediatePropagation(); kill(el, 'overlay'); return; }
            el = el.parentElement;
        }
    }, true);

    var scheduled = false;
    function sweep() {
        scheduled = false;
        if (!on()) return;
        var list = document.querySelectorAll('div,a,iframe,ins,span');
        for (var i = 0; i < list.length && i < 400; i++) { if (isTrap(list[i])) kill(list[i], 'overlay'); }
    }
    function schedule() { if (!scheduled) { scheduled = true; setTimeout(sweep, 900); } }
    try {
        new MutationObserver(schedule).observe(document.documentElement, { childList: true, subtree: true });
    } catch (e) {}
})();
