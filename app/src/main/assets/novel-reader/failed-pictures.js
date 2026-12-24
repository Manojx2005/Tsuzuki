// Tsuzuki: a picture that does not load becomes one line with "Try again" (board pictures-2026-12).
//
// The box is a custom element with a shadow root and draws its words as generated content, so read-aloud,
// copied text and find-in-page never meet them. chapterHtml() gives a chapter back without any trace of it.

(function () {
    if (window.__tszPictures) return;

    var BOX = 'tsuzuki-picture-box';
    var FAILED = 'data-tsuzuki-picture-failed';
    var SOURCE = 'data-tsuzuki-picture-src';
    var SCHEME = '__SCHEME__';
    var LABEL = __LABEL__;
    var RETRY = __RETRY__;

    var HIDE_CSS = 'img[' + FAILED + ']{display:none!important}';
    var BOX_CSS =
        ':host{all:initial!important;display:block!important;margin:8px 0 20px!important;' +
        'break-inside:avoid!important;user-select:none!important;-webkit-user-select:none!important}' +
        '.box{display:flex;align-items:center;gap:12px;box-sizing:border-box;min-height:56px;' +
        'padding:0 6px 0 16px;border-radius:18px;background:var(--tsz-picture-fill);' +
        'border:1px solid var(--tsz-picture-line);color:var(--tsz-picture-ink);' +
        'font:700 13px/1.35 var(--tsz-picture-font,sans-serif);text-transform:var(--tsz-picture-case,none);' +
        'text-align:start}' +
        'svg{flex:none;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}' +
        '.box>svg{color:var(--tsz-picture-muted)}' +
        '.label{flex:1;min-width:0}' +
        '[data-label]::after{content:attr(data-label)}' +
        'button{all:unset;box-sizing:border-box;flex:none;display:flex;align-items:center;gap:8px;' +
        'min-height:44px;padding:0 12px;color:var(--tsz-picture-accent);cursor:pointer;' +
        '-webkit-tap-highlight-color:transparent}' +
        'button[aria-busy=true]{opacity:.5}';

    function svg(size, path) {
        var ns = 'http://www.w3.org/2000/svg';
        var icon = document.createElementNS(ns, 'svg');
        icon.setAttribute('width', size);
        icon.setAttribute('height', size);
        icon.setAttribute('viewBox', '0 0 24 24');
        icon.setAttribute('aria-hidden', 'true');
        var shape = document.createElementNS(ns, 'path');
        shape.setAttribute('d', path);
        icon.appendChild(shape);
        return icon;
    }

    function createBox(img) {
        var host = document.createElement(BOX);
        host.setAttribute('contenteditable', 'false');
        host.__picture = img;
        var root = host.attachShadow({ mode: 'open' });
        var style = document.createElement('style');
        style.textContent = BOX_CSS;
        var box = document.createElement('div');
        box.className = 'box';
        box.appendChild(svg(20, 'M4 5h16v14H4zM4 16l5-5 3 3M14 12l2-2 4 4M4 3l16 18'));
        var label = document.createElement('span');
        label.className = 'label';
        label.setAttribute('role', 'img');
        label.setAttribute('aria-label', LABEL);
        label.setAttribute('data-label', LABEL);
        box.appendChild(label);
        var button = document.createElement('button');
        button.type = 'button';
        button.setAttribute('aria-label', RETRY);
        button.appendChild(svg(18, 'M20 12a8 8 0 1 1-2.5-5.8M20 4v5h-5'));
        var action = document.createElement('span');
        action.setAttribute('data-label', RETRY);
        button.appendChild(action);
        box.appendChild(button);
        root.appendChild(style);
        root.appendChild(box);
        return host;
    }

    function boxFor(img) {
        var box = img.__pictureBox;
        return box && box.isConnected ? box : null;
    }

    function setBusy(box, busy) {
        var button = box.shadowRoot.querySelector('button');
        if (busy) button.setAttribute('aria-busy', 'true');
        else button.removeAttribute('aria-busy');
    }

    function fail(img) {
        var box = boxFor(img);
        if (box) {
            setBusy(box, false);
            return;
        }
        // Not shown anyway: hidden by the page or by the reader's own rules.
        if (!img.hasAttribute(FAILED) && getComputedStyle(img).display === 'none') return;
        if (!img.parentNode) return;
        box = createBox(img);
        img.__pictureBox = box;
        img.setAttribute(FAILED, '');
        img.parentNode.insertBefore(box, img.nextSibling);
    }

    function loaded(img) {
        if (!img.hasAttribute(FAILED)) return;
        img.removeAttribute(FAILED);
        var box = boxFor(img);
        if (box) box.remove();
        img.__pictureBox = null;
    }

    // Only chapters added by infinite scroll name their chapter in picture addresses. A retry in the first one
    // must not be looked up in whichever chapter is being read by then.
    function nameChapter(img) {
        var src = img.getAttribute('src') || '';
        if (src.indexOf(SCHEME) !== 0 || /^\d+\//.test(src.substring(SCHEME.length))) return;
        var chapter = img.closest('__CHAPTER_TAG_NAME__');
        var id = chapter && chapter.getAttribute('__CHAPTER_ID_ATTR__');
        if (!id || !/^\d+$/.test(id)) return;
        img.setAttribute(SOURCE, src);
        img.src = SCHEME + id + '/' + src.substring(SCHEME.length);
    }

    function retry(box) {
        var img = box.__picture;
        if (!img || !img.isConnected || box.shadowRoot.querySelector('[aria-busy]')) return;
        setBusy(box, true);
        nameChapter(img);
        var src = img.getAttribute('src') || '';
        var address = src.indexOf(SCHEME) === 0 ? src : (img.currentSrc || img.src);
        if (window.Android && window.Android.onPictureRetry) window.Android.onPictureRetry(address);
        // The box stays until a copy has loaded; the picture itself then comes from the memory cache.
        var copy = new Image();
        if (img.referrerPolicy) copy.referrerPolicy = img.referrerPolicy;
        if (img.crossOrigin !== null) copy.crossOrigin = img.crossOrigin;
        copy.onload = function () {
            if (img.hasAttribute('src')) img.src = img.getAttribute('src');
            else img.srcset = img.srcset;
        };
        copy.onerror = function () { setBusy(box, false); };
        copy.src = address;
        if (!address) setTimeout(function () { setBusy(box, false); }, 300);
    }

    function chapterHtml(chapter) {
        if (!chapter.querySelector(BOX + ',[' + FAILED + '],[' + SOURCE + ']')) return chapter.innerHTML;
        // An inert document: copying the pictures here does not load them again.
        var copy = document.implementation.createHTMLDocument('').importNode(chapter, true);
        copy.querySelectorAll(BOX).forEach(function (box) { box.remove(); });
        copy.querySelectorAll('[' + FAILED + ']').forEach(function (img) { img.removeAttribute(FAILED); });
        copy.querySelectorAll('[' + SOURCE + ']').forEach(function (img) {
            img.setAttribute('src', img.getAttribute(SOURCE));
            img.removeAttribute(SOURCE);
        });
        return copy.innerHTML;
    }

    // A picture without any address never reports an error.
    function scan() {
        document.querySelectorAll('img:not([src]):not([srcset])').forEach(function (img) {
            if (!img.closest('picture')) fail(img);
        });
    }

    var hide = document.createElement('style');
    hide.textContent = HIDE_CSS;
    document.head.appendChild(hide);

    window.addEventListener('error', function (e) {
        if (e.target instanceof HTMLImageElement) fail(e.target);
    }, true);
    // Unlike errors, a picture's load event stops at the document.
    document.addEventListener('load', function (e) {
        if (e.target instanceof HTMLImageElement) loaded(e.target);
    }, true);
    window.addEventListener('load', scan);
    // Capture on window: a box can sit inside a link, whose own tap must not follow.
    window.addEventListener('click', function (e) {
        var path = e.composedPath();
        var button = path.find(function (node) { return node.localName === 'button'; });
        var box = path.find(function (node) { return node.localName === BOX; });
        if (!box) return;
        e.preventDefault();
        e.stopPropagation();
        if (button) retry(box);
    }, true);

    window.__tszPictures = { chapterHtml: chapterHtml };
})();
