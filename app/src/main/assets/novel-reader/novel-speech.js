// The WebView and text view use U+FFFC for a ready picture. Kotlin substitutes the spoken word.
(function () {
    if (window.__tszSpeech) return;

    var BLOCKS = 'p, li, blockquote, h1, h2, h3, h4, h5, h6, pre';
    var PICTURE = '\uFFFC';
    var activeElements = [];

    function readyPicture(img) {
        return img.complete && img.naturalWidth > 0 &&
            !img.hasAttribute('data-tsuzuki-picture-failed') &&
            !img.closest('#tsuzuki-novel-recap, [hidden]') &&
            getComputedStyle(img).visibility === 'visible' && img.getClientRects().length > 0;
    }

    function visibleInViewport(rects) {
        for (var i = 0; i < rects.length; i++) {
            var r = rects[i];
            if (r.width > 0 && r.height > 0 &&
                r.bottom > 0 && r.top < window.innerHeight && r.right > 0 && r.left < window.innerWidth) return true;
        }
        return false;
    }

    function blockEntry(el) {
        var images = el.tagName === 'IMG' ? [el] : Array.from(el.querySelectorAll('img'));
        return {
            el: el,
            text: (el.innerText || '').trim().replace(/\s*\n\s*/g, ' '),
            images: images.filter(function (img) {
                var owner = img.closest(BLOCKS);
                return (!owner || owner === el) && readyPicture(img);
            }),
        };
    }

    // Continuous scrolling keeps several chapters in the page, and listening reads one of them at a time.
    function chapterRoot(chapterId) {
        return (chapterId != null &&
            document.querySelector('tsundoku-chapter[data-chapter-id="' + chapterId + '"]')) || null;
    }

    function entries(chapterId) {
        var chapter = chapterRoot(chapterId);
        var blocks = Array.from((chapter || document).querySelectorAll(BLOCKS + ', img')).filter(function (el) {
            return !el.closest('#tsuzuki-novel-recap, [hidden]') && el.getClientRects().length > 0 &&
                getComputedStyle(el).visibility === 'visible' && (el.tagName !== 'IMG' || !el.closest(BLOCKS));
        }).map(blockEntry).filter(function (entry) { return entry.text || entry.images.length; });

        if (blocks.some(function (entry) { return entry.el.tagName !== 'IMG'; })) return blocks;
        var fallback = Array.from((chapter || document.body).children).filter(function (el) {
            return !el.matches('#tsuzuki-novel-recap, script, style, template, [hidden]') &&
                el.getClientRects().length > 0 && getComputedStyle(el).visibility === 'visible';
        }).map(blockEntry).filter(function (entry) { return entry.text || entry.images.length; });
        return fallback.length ? fallback : blocks;
    }

    function indexAt(text, characters) {
        for (var i = 0; i < text.length; i++) {
            if (!/\s/.test(text[i]) && characters-- === 0) return i;
        }
        return text.length;
    }

    // innerText supplies the rendered prose. Count visible text characters to slot pictures into that
    // string without inserting DOM nodes that would disturb pagination, find, copy, or highlights.
    function withPictures(entry, findOffset) {
        var walker = document.createTreeWalker(entry.el, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
        var range = document.createRange();
        var positions = [];
        var characters = 0;
        var before = null;
        var node = entry.el;
        do {
            if (entry.images.indexOf(node) >= 0) {
                if (findOffset && before === null && visibleInViewport(node.getClientRects())) {
                    before = characters + positions.length;
                }
                positions.push(characters);
            } else if (node.nodeType === Node.TEXT_NODE && node.data.trim() &&
                getComputedStyle(node.parentElement).visibility === 'visible') {
                range.selectNodeContents(node);
                var rects = range.getClientRects();
                if (!rects.length) continue;
                if (findOffset && before === null && visibleInViewport(rects)) {
                    for (var i = 0; i < node.length; i++) {
                        if (/\s/.test(node.data[i])) continue;
                        range.setStart(node, i);
                        range.setEnd(node, i + 1);
                        if (visibleInViewport(range.getClientRects())) {
                            before = characters + positions.length + node.data.slice(0, i).replace(/\s/g, '').length;
                            break;
                        }
                    }
                }
                characters += node.data.replace(/\s/g, '').length;
            }
        } while ((node = walker.nextNode()));

        var text = '';
        var end = 0;
        var cursor = 0;
        var count = 0;
        for (var next = 0; next < positions.length; next++) {
            var wanted = positions[next];
            while (cursor < entry.text.length && count < wanted) {
                if (!/\s/.test(entry.text[cursor])) count++;
                cursor++;
            }
            text += entry.text.slice(end, cursor) + PICTURE;
            end = cursor;
        }
        text = (text + entry.text.slice(end)).replace(/\s*\uFFFC\s*/g, ' ' + PICTURE + ' ').trim();
        return { text: text, offset: before === null ? 0 : indexAt(text, before) };
    }

    function isAboveViewport(el) {
        var r = el.getBoundingClientRect();
        return r.bottom <= 0 || r.right <= 0;
    }

    function capture(fromViewport, chapterId) {
        var blocks = entries(chapterId);
        activeElements = blocks.map(function (entry) { return entry.el; });
        var paragraph = fromViewport ? activeElements.findIndex(function (el) {
            return visibleInViewport(el.getClientRects());
        }) : -1;
        // Already past the end of this chapter: go on from its last words, not from the top.
        if (fromViewport && paragraph < 0 && blocks.length && isAboveViewport(activeElements[blocks.length - 1])) {
            paragraph = blocks.length - 1;
        }
        var offset = 0;
        var text = blocks.map(function (entry, index) {
            if (entry.images.length) {
                var result = withPictures(entry, index === paragraph);
                if (index === paragraph) offset = result.offset;
                return result.text;
            }
            if (index === paragraph && window.__tszLinks) offset = window.__tszLinks.offsetOnScreen(entry.el);
            return entry.text;
        }).join('\n');
        return { text: text, paragraph: Math.max(0, paragraph), offset: offset };
    }

    window.__tszSpeech = {
        text: function (chapterId) { return capture(false, chapterId).text; },
        fromViewport: function (chapterId) { return JSON.stringify(capture(true, chapterId)); },
        elements: function () {
            return activeElements.length ? activeElements : entries().map(function (entry) { return entry.el; });
        },
    };
})();
