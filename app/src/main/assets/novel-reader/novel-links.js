// Tsuzuki: opening a chapter at the place a link names, coming back to where the link was followed from, and the
// first character on screen for "Read from here".
//
// Reports to the Android JS interface:
//   onLookUpStarted(ratio)         a link inside the chapter was tapped; ratio is the place being left
//   onLookUpLanded(token, screens) land() is done
//   onLookUpMoved(screens)         scroll position in screen heights, while a place is remembered

(function () {
    if (window.__tszLinks) return;

    function pagedReader() {
        var t = window.__TSUNDOKU_OBJECT_NAME__;
        return t && t.runtime && t.runtime.pagingEnabled ? window.__tdPaged || {} : null;
    }

    function cssEscape(value) {
        if (window.CSS && CSS.escape) return CSS.escape(value);
        return String(value).replace(/["\\]/g, '\\$&');
    }

    function chapterOf(id) {
        return document.querySelector('__CHAPTER_TAG_NAME__[__CHAPTER_ID_ATTR__="' + id + '"]') || document.body;
    }

    function find(chapter, name) {
        if (!name) return null;
        return chapter.querySelector('[id="' + cssEscape(name) + '"]') ||
            chapter.querySelector('a[name="' + cssEscape(name) + '"]');
    }

    function screens() {
        var paged = pagedReader();
        return paged ? paged.lookUpTurns || 0 : window.scrollY / (window.innerHeight || 1);
    }

    // How far down the chapter the top of the screen is; in paged mode the reader's own page ratio.
    function ratio(chapter) {
        var paged = pagedReader();
        if (paged) return paged.lastRatio || 0;
        var rect = chapter.getBoundingClientRect();
        return rect.height > 0 ? Math.min(1, Math.max(0, -rect.top / rect.height)) : 0;
    }

    var links = {
        watching: false,

        ratio: function (chapterId) { return ratio(chapterOf(chapterId)); },

        has: function (chapterId, name) { return !!find(chapterOf(chapterId), name); },

        // Where the first character of `el` on screen is in its text as TTS_TEXT_EXTRACTION_JS writes it. The two
        // differ in blanks only, so the characters that aren't blank are counted.
        offsetOnScreen: function (el) {
            var width = window.innerWidth, height = window.innerHeight;
            var walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
            var range = document.createRange();
            var before = 0, node;
            search: while ((node = walker.nextNode())) {
                for (var i = 0; i < node.data.length; i++) {
                    if (/\s/.test(node.data[i])) continue;
                    range.setStart(node, i);
                    range.setEnd(node, i + 1);
                    var r = range.getClientRects()[0];
                    if (!r) continue; // hidden: not in innerText either
                    if (r.bottom > 0 && r.top < height && r.right > 0 && r.left < width) break search;
                    before++;
                }
            }
            if (!node) return 0;
            var text = el.innerText.trim().replace(/\s*\n\s*/g, ' ');
            for (var k = 0; k < text.length; k++) {
                if (/\s/.test(text[k])) continue;
                if (before-- === 0) return k;
            }
            return 0;
        },

        lookUp: function (chapter) {
            links.watching = true;
            var paged = pagedReader();
            if (paged) paged.lookUpTurns = 0;
            window.Android.onLookUpStarted(ratio(chapter));
        },

        land: function (chapterId, name, place, token) {
            var chapter = chapterOf(chapterId);
            links.watching = true;
            function finish() { window.Android.onLookUpLanded(token, screens()); }

            var paged = pagedReader();
            if (paged) {
                paged.lookUpTurns = 0;
                // -1: this restore must not lift the reader's guard, the named place comes after it.
                if (window.__tdPagedRestoreRatio) window.__tdPagedRestoreRatio(place, -1);
                var tries = 0;
                (function whenRestored() {
                    if (!paged.restored && tries++ < 25) {
                        setTimeout(whenRestored, 100);
                        return;
                    }
                    var target = find(chapter, name);
                    if (target && window.__tdPagedGoToElement) window.__tdPagedGoToElement(target);
                    finish();
                })();
                return;
            }

            function apply() {
                var target = find(chapter, name);
                if (target) {
                    target.scrollIntoView({ block: 'start' });
                } else if (place > 0) {
                    var rect = chapter.getBoundingClientRect();
                    window.scrollTo(0, window.scrollY + rect.top + rect.height * place);
                } else {
                    window.scrollTo(0, 0);
                }
            }
            apply();
            requestAnimationFrame(function () {
                apply();
                finish();
            });
        },
    };

    var framePending = false;
    window.addEventListener('scroll', function () {
        if (!links.watching || framePending || pagedReader()) return;
        framePending = true;
        requestAnimationFrame(function () {
            framePending = false;
            if (links.watching) window.Android.onLookUpMoved(screens());
        });
    }, { passive: true });

    window.__tszLinks = links;
})();
