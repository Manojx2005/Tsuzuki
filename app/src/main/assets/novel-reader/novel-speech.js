// The WebView and text view use U+FFFC for a ready picture. Kotlin substitutes the spoken word.
(function () {
    if (window.__tszSpeech) return;

    var BLOCKS = 'p, li, blockquote, h1, h2, h3, h4, h5, h6, pre';
    var SKIPPED = '#tsuzuki-novel-recap, [hidden], script, style, template, noscript';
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

    // Continuous scrolling keeps several chapters in the page, and listening reads one of them at a time.
    function chapterRoot(chapterId) {
        return (chapterId != null &&
            document.querySelector('tsundoku-chapter[data-chapter-id="' + chapterId + '"]')) || null;
    }

    // The paragraph a text or picture belongs to. Text a source left outside every paragraph belongs to the box it is
    // in, but only inside a chapter: whatever the app adds to the page is outside of them.
    function ownerOf(node) {
        var parent = node.parentElement;
        var block = parent.closest(BLOCKS);
        if (block) return block;
        if (node.nodeType !== Node.TEXT_NODE) return node;
        var chapter = parent.closest('tsundoku-chapter');
        if (!chapter || parent.closest('button, select, textarea')) return null;
        while (parent !== chapter && /^(inline|contents|ruby)/.test(getComputedStyle(parent).display)) {
            parent = parent.parentElement;
        }
        return parent;
    }

    function rectsOf(node) {
        if (node.nodeType !== Node.TEXT_NODE) return node.getClientRects();
        var range = document.createRange();
        range.selectNodeContents(node);
        return range.getClientRects();
    }

    function readable(node) {
        if (node.nodeType !== Node.TEXT_NODE) return node.tagName === 'IMG' && readyPicture(node);
        return node.data.trim() && !node.parentElement.closest(SKIPPED) &&
            getComputedStyle(node.parentElement).visibility === 'visible' && rectsOf(node).length > 0;
    }

    function rendered(el) {
        return (el.innerText || '').trim().replace(/\s*\n\s*/g, ' ');
    }

    function textOf(nodes) {
        var range = document.createRange();
        var last = null;
        var text = '';
        nodes.forEach(function (node) {
            if (node.nodeType !== Node.TEXT_NODE) return;
            if (last) {
                range.setStartAfter(last);
                range.setEndBefore(node);
                if (range.cloneContents().querySelector('br')) text += ' ';
            }
            text += node.data;
            last = node;
        });
        return text.replace(/\s+/g, ' ').trim();
    }

    // Walks the text once, in reading order, and starts a new entry whenever the paragraph changes. A quote with
    // paragraphs in it is therefore not read as a whole and then again piece by piece.
    function entries(chapterId) {
        var root = chapterRoot(chapterId) || document.body;
        var walker = document.createTreeWalker(root, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
        var found = [];
        var node;
        while ((node = walker.nextNode())) {
            var owner = readable(node) && ownerOf(node);
            if (!owner) continue;
            var last = found[found.length - 1];
            if (last && last.el === owner) last.nodes.push(node);
            else found.push({ el: owner, nodes: [node] });
        }

        var divided = new Set();
        found.forEach(function (entry) {
            for (var el = entry.el.parentElement; el && el !== root.parentElement; el = el.parentElement) divided.add(el);
        });
        var blocks = found.map(function (entry) {
            var part = divided.has(entry.el);
            return {
                el: entry.el,
                // Marking a whole chapter for one loose line would also scroll to its middle.
                mark: part && !entry.el.matches(BLOCKS) ? null : entry.el,
                nodes: entry.nodes,
                text: part ? textOf(entry.nodes) : rendered(entry.el),
                images: entry.nodes.filter(function (it) { return it.nodeType !== Node.TEXT_NODE; }),
            };
        });
        if (blocks.some(function (entry) { return entry.el.tagName !== 'IMG'; })) return blocks;

        // A page without chapters and paragraphs: read what it has.
        var fallback = Array.from(root.children).filter(function (el) {
            return !el.matches(SKIPPED) &&
                el.getClientRects().length > 0 && getComputedStyle(el).visibility === 'visible';
        }).map(function (el) {
            var images = (el.tagName === 'IMG' ? [el] : Array.from(el.querySelectorAll('img'))).filter(readyPicture);
            var inside = document.createTreeWalker(el, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
            var nodes = el.tagName === 'IMG' ? images.slice() : [];
            while (inside.nextNode()) if (readable(inside.currentNode)) nodes.push(inside.currentNode);
            return { el: el, mark: el, nodes: nodes, text: rendered(el), images: images };
        }).filter(function (entry) { return entry.text || entry.images.length; });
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
        var range = document.createRange();
        var positions = [];
        var characters = 0;
        var before = null;
        entry.nodes.forEach(function (node) {
            var rects = findOffset && before === null ? rectsOf(node) : [];
            if (node.nodeType !== Node.TEXT_NODE) {
                if (visibleInViewport(rects)) before = characters + positions.length;
                positions.push(characters);
                return;
            }
            if (visibleInViewport(rects)) {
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
        });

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

    function isVisible(entry) {
        return entry.nodes.some(function (node) { return visibleInViewport(rectsOf(node)); });
    }

    function isAboveViewport(entry) {
        return entry.nodes.every(function (node) {
            return Array.from(rectsOf(node)).every(function (r) { return r.bottom <= 0 || r.right <= 0; });
        });
    }

    function capture(fromViewport, chapterId) {
        var blocks = entries(chapterId);
        activeElements = blocks.map(function (entry) { return entry.mark; });
        var paragraph = fromViewport ? blocks.findIndex(isVisible) : -1;
        // Already past the end of this chapter: go on from its last words, not from the top.
        if (fromViewport && paragraph < 0 && blocks.length && isAboveViewport(blocks[blocks.length - 1])) {
            paragraph = blocks.length - 1;
        }
        var offset = 0;
        var text = blocks.map(function (entry, index) {
            if (index !== paragraph && !entry.images.length) return entry.text;
            var result = withPictures(entry, index === paragraph);
            if (index === paragraph) offset = result.offset;
            return result.text;
        }).join('\n');
        return { text: text, paragraph: Math.max(0, paragraph), offset: offset };
    }

    window.__tszSpeech = {
        text: function (chapterId) { return capture(false, chapterId).text; },
        fromViewport: function (chapterId) { return JSON.stringify(capture(true, chapterId)); },
        elements: function () {
            return activeElements.length ? activeElements : entries().map(function (entry) { return entry.mark; });
        },
    };
})();
