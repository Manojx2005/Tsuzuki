// Run from the repository root: node scripts/test-paged-recap.cjs [chromium executable]
const assert = require('node:assert/strict');
const { execFileSync } = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { pathToFileURL } = require('node:url');

const assets = 'app/src/main/assets/novel-reader';
const builder = fs.readFileSync(
    'app/src/main/java/eu/kanade/tachiyomi/ui/reader/viewer/text/webview/NovelWebViewDocumentBuilder.kt',
    'utf8',
);
const cssStart = builder.indexOf('tsundoku-chapter {');
const cssEnd = builder.indexOf('/* The infinite-scroll chapter-boundary marker', cssStart);
assert.ok(cssStart >= 0 && cssEnd > cssStart, 'Missing reader CSS');
const css = builder.slice(cssStart, cssEnd).replaceAll('$TSUNDOKU_CHAPTERS_CONTAINER_ID', 'reader-pages');
const pagingTokens = {
    TSUNDOKU_OBJECT_NAME: 'fixtureReader',
    PAGED_BODY_CLASS: 'tsundoku-paged',
    PAGE_EVENT: 'page-change',
    PROGRESS_EVENT: 'reading-progress',
    CHAPTERS_CONTAINER_ID: 'reader-pages',
    PAGED_ENABLED: 'true',
    PAGED_DRAG_COMMIT_FRACTION: '0.2',
    PAGED_EDGE_COMMIT_FRACTION: '0.2',
};
const paging = fs.readFileSync(`${assets}/paged-reader.js`, 'utf8')
    .replace(/__([A-Z_]+)__/g, (match, name) => pagingTokens[name] ?? match);
const links = fs.readFileSync(`${assets}/novel-links.js`, 'utf8')
    .replaceAll('__TSUNDOKU_OBJECT_NAME__', 'fixtureReader')
    .replaceAll('__CHAPTER_TAG_NAME__', 'tsundoku-chapter')
    .replaceAll('__CHAPTER_ID_ATTR__', 'data-chapter');
const pictures = fs.readFileSync(`${assets}/failed-pictures.js`, 'utf8')
    .replaceAll('__SCHEME__', 'reader-image://')
    .replaceAll('__LABEL__', '"Picture failed"')
    .replaceAll('__RETRY__', '"Try again"');
const recap = fs.readFileSync(`${assets}/chapter-recap-card.js`, 'utf8').replace('__RECAP__', JSON.stringify({
    chapterId: '42',
    title: 'Previously',
    dismiss: 'Dismiss',
    ink: '#ffffff',
    accent: '#ff2d2d',
    tile: '#0d0d0d',
    paragraphs: [
        'The archivist waited for the second bell at the gate. '.repeat(9),
        'A lantern beside the door cast shadows across the floor. '.repeat(9),
        'The ferry left the harbor just after the morning fog cleared. '.repeat(9),
    ],
}));

const story = Array.from({ length: 40 }, (_, i) => (
    `<p data-story="${i + 1}">Paragraph ${i + 1}. The tide began to rise while the crew arranged the crates on the deck. `
    + 'There was another hour of daylight, and the captain checked the weather again. '
    + 'By the time they reached the old wharf, everyone was looking for the lantern at the end of the quay.</p>'
)).join('\n');

function fixture(withRecap, width, height) {
    const chapter = width === 390 ? `<main>${story}</main>` : `<tsundoku-chapter>${story}</tsundoku-chapter>`;
    return `<!doctype html><meta charset="utf-8">
        <style>body {margin:16px;font:18px/1.55 Georgia,serif}
        * {color:inherit !important;font-family:inherit !important;font-size:inherit !important}
        p{margin:0 0 12px} ${css}</style>
        ${chapter}<script>
        const dismissCalls = [];
        let saved;
        const progressEvents = [];
        const lookupMoves = [];
        let lookupOrigin;
        let returned;
        ${pictures}
        ${links}
        window.Android = {
            dismissNovelRecap(id) { dismissCalls.push(id); },
            onLookUpStarted(ratio) { lookupOrigin = ratio; },
            onLookUpMoved(pages) { lookupMoves.push(pages); },
            onLookUpLanded(token) { returned = { token, ratio: window.__tdPaged.lastRatio }; },
            onScrollProgress(ratio) { saved = ratio; progressEvents.push(ratio); },
        };
        ${withRecap ? recap : ''}
        addEventListener('load', async () => {
            ${paging}
            const snapshot = () => {
                const range = document.createRange();
                return Array.from(document.querySelectorAll('[data-story]'), p => {
                    range.selectNodeContents(p);
                    return Array.from(range.getClientRects())
                        .filter(r => r.right > 16 && r.left < innerWidth - 16 && r.bottom > 16 && r.top < innerHeight - 16)
                        .map(r => [p.dataset.story, r.top, r.width]);
                }).flat();
            };
            const p = window.__tdPaged;
            const card = document.getElementById('tsuzuki-novel-recap');
            const cardStyle = card ? {
                font: getComputedStyle(card).fontFamily,
                ink: getComputedStyle(card).color,
                action: getComputedStyle(card.querySelector('button')).color,
            } : null;
            window.__tdPagedRestoreRatio(0, 1);
            await new Promise(resolve => setTimeout(resolve, 450));
            const start = { page: p.pageIndex, progress: saved, lines: snapshot() };
            const totalPages = p.pageCount;
            const recapFragments = card?.getClientRects().length ?? 0;
            const originalHeight = document.body.clientHeight;
            progressEvents.length = 0;
            window.__tdPagedSetBarHeight(120);
            await new Promise(resolve => setTimeout(resolve, 260));
            const withListeningBar = {
                progress: saved,
                page: p.pageIndex,
                height: document.body.clientHeight,
                pageCount: p.pageCount,
                events: progressEvents.slice(),
            };
            window.__tdPagedSetBarHeight(0);
            await new Promise(resolve => setTimeout(resolve, 260));
            window.__tdPagedRestoreRatio(0.6, 2);
            const resumed = snapshot();
            fixtureReader.actions.nextPage();
            const turnProgress = saved;
            window.__tdPagedRestoreRatio(turnProgress, 3);
            const turned = snapshot();
            window.__tdPagedRestoreRatio(1, 4);
            const end = { lines: snapshot(), onLastPage: p.pageIndex === p.pageCount - 1 };
            window.__tdPagedRestoreRatio(turnProgress, 5);
            card?.querySelector('button').click();
            const dismissed = { page: p.pageIndex, lines: snapshot(), progress: saved };
            window.__tdPagedRestoreRatio(0.6, 6);
            await new Promise(resolve => setTimeout(resolve, 450));
            const chapter = document.querySelector('main, tsundoku-chapter');
            window.__tszLinks.lookUp(chapter);
            let anchor;
            for (let y = 24; y < innerHeight && !anchor; y += 24) {
                const candidate = document.caretRangeFromPoint(innerWidth / 2, y);
                if (candidate?.startContainer.parentElement?.closest('[data-story]')) anchor = candidate;
            }
            const stillVisible = () => {
                if (!anchor) return false;
                const character = anchor.cloneRange();
                character.setEnd(anchor.startContainer, Math.min(anchor.startOffset + 1, anchor.startContainer.length));
                const rect = character.getBoundingClientRect();
                return rect.right >= 0 && rect.left < innerWidth && rect.bottom > 0 && rect.top < innerHeight;
            };
            const picture = document.createElement('img');
            chapter.prepend(picture);
            const pictureReady = new Promise(resolve => {
                picture.addEventListener('load', resolve, { once: true });
                picture.addEventListener('error', resolve, { once: true });
            });
            const validPicture = 'data:image/svg+xml,' + encodeURIComponent(
                '<svg xmlns="http://www.w3.org/2000/svg" width="200" height="230"><rect width="200" height="230"/></svg>',
            );
            picture.src = ${withRecap} ? 'data:image/png,broken' : validPicture;
            window.__tdPagedSetBarHeight(120);
            await pictureReady;
            await new Promise(resolve => setTimeout(resolve, 380));
            const afterPicture = stillVisible();
            const pictureFailed = !!document.querySelector('tsuzuki-picture-box');
            frameElement.width = ${height};
            frameElement.height = ${width};
            await new Promise(resolve => setTimeout(resolve, 420));
            const afterResize = stillVisible();
            const layoutMoves = lookupMoves.slice();
            window.__tszLinks.land('42', '', lookupOrigin, 7);
            await new Promise(resolve => setTimeout(resolve, 450));
            fixtureReader.actions.nextPage();
            fixtureReader.actions.nextPage();
            const turnedMoves = lookupMoves.slice();
            window.__tdPagedRepaginate();
            const layoutOnly = lookupMoves.length === turnedMoves.length;
            window.__tdPagedRepaginate(0);
            const beforeSlider = p.pageIndex;
            const beforeMoves = lookupMoves.at(-1);
            window.__tdPagedRepaginate(1);
            const slider = {
                layoutOnly, pages: p.pageIndex - beforeSlider, moved: lookupMoves.at(-1) - beforeMoves,
            };
            lookupMoves.length = turnedMoves.length;
            parent.postMessage({
                slider, lookup: { lookupOrigin, afterPicture, pictureFailed, afterResize, layoutMoves, lookupMoves, returned },
                withRecap: ${withRecap}, width: ${width}, height: ${height}, start, totalPages, recapFragments,
                resumed, turned, turnProgress, dismissed, dismissCalls, end, cardStyle, originalHeight, withListeningBar,
            }, '*');
        });</script>`;
}

function continuousFixture() {
    const tokens = {
        TSUNDOKU_OBJECT_NAME: 'fixtureReader',
        CHAPTER_DIVIDER_CLASS: 'chapter-divider',
        CHAPTER_ID_ATTR: 'data-chapter',
        INFINITE_SCROLL_ENABLED: 'true',
        LOAD_THRESHOLD: '0.9',
        DONE_THRESHOLD: '0.99',
        PROGRESS_EVENT: 'reading-progress',
        PAGED_ENABLED: 'false',
    };
    const tracking = fs.readFileSync(`${assets}/scroll-tracking.js`, 'utf8')
        .replace(/__([A-Z_]+)__/g, (match, name) => tokens[name] ?? match);
    return `<!doctype html><meta charset="utf-8">
        <style>body{margin:0}.chapter{height:1400px}#inline-error{height:120px;display:block}</style>
        <div class="chapter-divider" data-chapter="1"></div><main class="chapter">Current chapter</main>
        <script>
        addEventListener('load', async () => {
            let calls = 0;
            let error;
            let beforeFailure;
            const progress = [];
            const observedChapters = [];
            window.Android = {
                onScrollUpdate() {},
                onScrollProgress(ratio) { progress.push(ratio); },
                onChapterScrollUpdate(id) { observedChapters.push(id); },
                loadNextChapter() {
                    if (error) return;
                    calls++;
                    beforeFailure = fixtureReader.runtime.chapterProgress;
                    // The Android bridge reports the load failure as an inline retry.
                    error = document.createElement('button');
                    error.id = 'inline-error';
                    error.textContent = 'Retry';
                    error.onclick = function () {
                        calls++;
                        error.remove();
                        document.body.insertAdjacentHTML('beforeend',
                            '<div class="chapter-divider" data-chapter="2"></div><main class="chapter">Next chapter</main>');
                        fixtureReader.runtime.setLoadingNext(false);
                    };
                    document.body.appendChild(error);
                    fixtureReader.runtime.setLoadingNext(false);
                },
            };
            ${tracking}
            const wait = millis => new Promise(resolve => setTimeout(resolve, millis));
            scrollTo(0, 920);
            await wait(650);
            dispatchEvent(new Event('scroll'));
            await wait(200);
            const afterFailure = { ratio: fixtureReader.runtime.chapterProgress, top: scrollY };
            const wasRetryVisible = !!document.getElementById('inline-error');
            dispatchEvent(new Event('scrollend'));
            error?.click();
            window.updateChapterBoundaries();
            await wait(250);
            dispatchEvent(new Event('scroll'));
            await wait(100);
            parent.postMessage({ continuous: true, beforeFailure, afterFailure, wasRetryVisible, calls,
                nextChapter: !!document.querySelector('[data-chapter="2"]'), observedChapters, progress }, '*');
        });
        </script>`;
}
function viewportFixture(width, height) {
    const picture = 'data:image/svg+xml,' + encodeURIComponent(
        '<svg xmlns="http://www.w3.org/2000/svg" width="300" height="1400"><rect width="300" height="1400"/></svg>',
    );
    const folded = width === 1280;
    return `<!doctype html><meta charset="utf-8">
        <style>body{margin:16px;font:18px/1.55 sans-serif} ${css}</style>
        <tsundoku-chapter><img id="tall-picture" src="${picture}"><p>Chapter text after the picture.</p></tsundoku-chapter>
        <script>
        window.Android = {};
        addEventListener('load', async () => {
            ${paging}
            window.__tdPagedRestoreRatio(0, 1);
            const wait = millis => new Promise(resolve => setTimeout(resolve, millis));
            const measure = () => {
                const picture = document.getElementById('tall-picture').getBoundingClientRect();
                const page = document.body.getBoundingClientRect();
                return { pictureTop: picture.top, pictureBottom: picture.bottom, width: innerWidth, height: innerHeight,
                    pageTop: page.top, pageBottom: page.bottom };
            };
            await wait(450);
            const initial = measure();
            let afterFold;
            if (${folded}) {
                frameElement.width = 600;
                frameElement.height = 380;
                await wait(450);
                afterFold = measure();
            }
            parent.postMessage({ viewport: true, initial, afterFold }, '*');
        });
        </script>`;
}

const viewports = [[600, 900], [753, 1205], [840, 900], [1280, 900], [830, 380]];
const sizes = [[390, 650], [753, 1205], [650, 390]];
const frames = sizes.flatMap(([width, height]) => [false, true].map(withRecap => ({
    width, height, source: fixture(withRecap, width, height),
})));
frames.push({ width: 400, height: 400, source: continuousFixture() });
for (const [width, height] of viewports) {
    frames.push({ width, height, source: viewportFixture(width, height) });
}
function editingFixture() {
    return `<!doctype html><meta charset="utf-8">
        <style>body{margin:16px;font:18px/1.55 sans-serif} ${css}</style>
        <tsundoku-chapter>${story}</tsundoku-chapter>
        <script>
        window.Android = {};
        addEventListener('load', async () => {
            ${paging}
            window.__tdPagedRestoreRatio(0, 1);
            const wait = millis => new Promise(resolve => setTimeout(resolve, millis));
            await wait(450);
            const lefts = () => new Set([...document.querySelectorAll('tsundoku-chapter p')]
                .map(paragraph => Math.round(paragraph.getBoundingClientRect().left))).size;
            window.__tdPagedSetSuspended(true);
            const upright = lefts();
            frameElement.width = 850;
            frameElement.height = 390;
            await wait(450);
            const turned = lefts();
            window.__tdPagedSetSuspended(false);
            await wait(450);
            parent.postMessage({ editing: true, upright, turned, pages: window.__tdPaged.pageCount }, '*');
        });
        </script>`;
}
frames.push({ width: 390, height: 650, source: editingFixture() });
function speechFixture() {
    const speech = fs.readFileSync(`${assets}/novel-speech.js`, 'utf8');
    const picture = 'data:image/svg+xml,' + encodeURIComponent(
        '<svg xmlns="http://www.w3.org/2000/svg" width="32" height="32"><rect width="32" height="32"/></svg>',
    );
    return `<!doctype html><meta charset="utf-8">
        <style>body{margin:0}img{width:32px;height:32px}.spacer{height:500px}</style>
        <p>Before <img src="${picture}"> after.</p>
        <div class="spacer"></div>
        <img id="standalone" src="${picture}">
        <p><img src="data:image/png,broken"><img hidden src="${picture}">Last paragraph.</p>
        <div class="spacer"></div>
        <script>
        ${speech}
        addEventListener('load', () => {
            const narrative = window.__tszSpeech.text();
            const blockTypes = window.__tszSpeech.elements().map(el => el.tagName);
            document.getElementById('standalone').scrollIntoView();
            const fromViewport = JSON.parse(window.__tszSpeech.fromViewport());
            parent.postMessage({ speech: true, narrative, blockTypes, fromViewport }, '*');
        });
        </script>`;
}
frames.push({ width: 390, height: 300, source: speechFixture() });
function twoChapterFixture() {
    return `<!doctype html><meta charset="utf-8">
        <style>body{margin:0}p{margin:0 0 200px}tsundoku-chapter{display:block}</style>
        <tsundoku-chapter data-chapter-id="1"><p>One a.</p><p>One b.</p></tsundoku-chapter>
        <tsundoku-chapter data-chapter-id="2"><p>Two a.</p><p>Two b.</p><p>Two c.</p></tsundoku-chapter>
        <script>
        ${fs.readFileSync(`${assets}/novel-speech.js`, 'utf8')}
        addEventListener('load', () => {
            const here = id => JSON.parse(window.__tszSpeech.fromViewport(id));
            const first = window.__tszSpeech.text(1);
            const highlighted = window.__tszSpeech.elements().map(el => el.innerText);
            const second = window.__tszSpeech.text(2);
            const unknown = window.__tszSpeech.text(9);
            const nextBelow = here(2).paragraph;
            document.querySelectorAll('p')[3].scrollIntoView();
            parent.postMessage({ chapters: true, first, highlighted, second, unknown, nextBelow,
                past: here(1).paragraph, inside: here(2).paragraph }, '*');
        });
        </script>`;
}
frames.push({ width: 390, height: 150, source: twoChapterFixture() });
function nestedSpeechFixture() {
    return `<!doctype html><meta charset="utf-8"><style>body{margin:0}tsundoku-chapter{display:block}</style>
        <tsundoku-chapter data-chapter-id="1">Straight in the chapter.<p>One.</p>
        <blockquote><p>Two.</p><p>Three.</p></blockquote>
        <ul><li><p>Four.</p></li><li>Five<ul><li>Six</li></ul></li></ul>
        <blockquote><p>Seven.</p>Author</blockquote>
        <div>Loose <b>o</b>ne<br>loose two<button>Button</button><p>End.</p><div style="height:400px"></div>
            <span id="late">loose three</span></div>
        <table><tr><td>Cell A</td><td>Cell B</td></tr></table><p hidden>Hidden</p></tsundoku-chapter>
        <div>Added by the app</div>
        <script>
        ${fs.readFileSync(`${assets}/novel-speech.js`, 'utf8')}
        addEventListener('load', () => {
            const text = window.__tszSpeech.text(1);
            const marked = window.__tszSpeech.elements().map(el => el && el.tagName);
            document.getElementById('late').scrollIntoView();
            const here = JSON.parse(window.__tszSpeech.fromViewport(1));
            parent.postMessage({ nested: true, text, marked, here: here.text.split('\\n')[here.paragraph] }, '*');
        });
        </script>`;
}
frames.push({ width: 390, height: 150, source: nestedSpeechFixture() });
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'tsuzuki-paged-recap-'));
try {
    const harness = path.join(tmp, 'fixture.html');
    const frameJson = JSON.stringify(frames).replaceAll('</script', '<\\/script');
    fs.writeFileSync(harness, `<!doctype html><meta charset="utf-8"><pre id="result"></pre><script>
        const results = [];
        addEventListener('message', event => {
            results.push(event.data);
            document.getElementById('result').textContent = JSON.stringify(results);
        });
        for (const { width, height, source } of ${frameJson}) {
            const frame = document.createElement('iframe');
            frame.width = width;
            frame.height = height;
            frame.srcdoc = source;
            document.body.appendChild(frame);
        }
    </script>`);

    const browser = process.argv[2] ?? (process.platform === 'win32'
        ? 'C:/Program Files/Google/Chrome/Application/chrome.exe' : 'chromium');
    const dom = execFileSync(browser, [
        '--headless', '--disable-gpu', '--disable-background-networking', '--no-first-run', '--no-default-browser-check',
        `--user-data-dir=${path.join(tmp, 'profile')}`, '--virtual-time-budget=6000', '--dump-dom', pathToFileURL(harness).href,
    ], { encoding: 'utf8', timeout: 30000, maxBuffer: 4 * 1024 * 1024, stdio: ['ignore', 'pipe', 'pipe'] });
    const results = JSON.parse(dom.match(/<pre id="result">([^<]+)<\/pre>/)?.[1] ?? '[]');
    assert.equal(results.length, frames.length, 'All fixtures must finish');
    const speech = results.find(result => result.speech);
    assert.equal(speech.narrative, 'Before \uFFFC after.\n\uFFFC\nLast paragraph.');
    assert.deepEqual(speech.blockTypes, ['P', 'IMG', 'P']);
    assert.deepEqual(speech.fromViewport, { text: speech.narrative, paragraph: 1, offset: 0 });
    console.log('WebView speech includes ready pictures in order and skips failed or hidden pictures');
    const { chapters, ...spoken } = results.find(result => result.chapters);
    assert.deepEqual(spoken, {
        first: 'One a.\nOne b.', highlighted: ['One a.', 'One b.'], second: 'Two a.\nTwo b.\nTwo c.',
        unknown: 'One a.\nOne b.\nTwo a.\nTwo b.\nTwo c.', nextBelow: 0, past: 1, inside: 1,
    });
    console.log('WebView speech reads one chapter of a continuous page');
    const nested = results.find(result => result.nested);
    assert.deepEqual(nested.text.split('\n'), [
        'Straight in the chapter.', 'One.', 'Two.', 'Three.', 'Four.', 'Five', 'Six', 'Seven.', 'Author',
        'Loose one loose two', 'End.', 'loose three', 'Cell A', 'Cell B',
    ]);
    assert.deepEqual(nested.marked, [
        null, 'P', 'P', 'P', 'P', 'LI', 'LI', 'P', 'BLOCKQUOTE', null, 'P', null, 'TD', 'TD',
    ]);
    assert.equal(nested.here, 'loose three');
    console.log('WebView speech reads every text once, also in quotes, lists, tables and outside paragraphs');
    const editing = results.find(result => result.editing);
    assert.deepEqual([editing.upright, editing.turned], [1, 1], 'Text being edited stays in one column after turning');
    assert.ok(editing.pages > 1, 'The pages come back after editing');
    console.log('Editing keeps one column after turning');
    const continuous = results.find(result => result.continuous);
    assert.ok(continuous.wasRetryVisible, 'An unfinished fast scroll reaches the failing next-chapter load');
    assert.equal(continuous.afterFailure.top, 920, 'A failed load does not move the scroll position');
    assert.equal(continuous.afterFailure.ratio, continuous.beforeFailure, 'A retry banner does not count as chapter text');
    assert.ok(continuous.observedChapters.every(id => id === '1'), 'A failed or retried chapter is not selected');
    assert.ok(continuous.progress.length > 0 && continuous.progress.every(ratio => ratio < 1), 'The incomplete chapter is never marked read');
    assert.ok(continuous.nextChapter && continuous.calls === 2, 'Retry can append the next chapter');
    console.log('Continuous chapter failure and retry passed');
    const paged = results.filter(result => !result.continuous && !result.viewport && !result.speech && !result.chapters && !result.nested
        && !result.editing);
    for (const result of paged) {
        const label = `${result.width} x ${result.height}, picture fails: ${result.withRecap}`;
        assert.equal(result.lookup.lookupOrigin, 0.6, `Remember the original link place (${label})`);
        assert.equal(result.lookup.pictureFailed, result.withRecap, `Show the failed-picture box (${label})`);
        assert.equal(result.lookup.afterPicture, true, `Keep the passage with a late picture and listening bar (${label})`);
        assert.equal(result.lookup.afterResize, true, `Keep the looked-up passage after rotation (${label})`);
        assert.deepEqual(result.lookup.returned, { token: 7, ratio: 0.6 }, `Back restores the original ratio (${label})`);
        assert.deepEqual(result.lookup.layoutMoves, [], `Layout changes are not reading on (${label})`);
        assert.deepEqual(result.lookup.lookupMoves, [1, 2], `Two user turns count as reading on (${label})`);
        assert.ok(result.slider.layoutOnly, `A new layout is not reading on (${label})`);
        assert.ok(result.slider.pages > 0, `The slider went on (${label})`);
        assert.equal(result.slider.moved, result.slider.pages, `The slider counts as reading on (${label})`);
    }
    for (const result of results.filter(result => result.viewport)) {
        for (const sample of [result.initial, result.afterFold].filter(Boolean)) {
            const label = `${sample.width} x ${sample.height}`;
            assert.ok(sample.pictureBottom > sample.pictureTop, `Picture must render at ${label}`);
            assert.ok(
                sample.pictureTop >= sample.pageTop - 1 && sample.pictureBottom <= sample.pageBottom + 1,
                `Entire picture must fit on a page at ${label}`,
            );
            console.log(`Tall picture fits at ${label}`);
        }
    }
    for (const [width, height] of sizes) {
        const plain = paged.find(result => result.width === width && !result.withRecap);
        const withCard = paged.find(result => result.width === width && result.withRecap);
        assert.ok(plain.resumed.length, 'Story did not render');
        assert.ok(withCard.recapFragments > 0, 'Recap did not render');
        assert.deepEqual(withCard.cardStyle, {font: 'monospace', ink: 'rgb(255, 255, 255)', action: 'rgb(255, 45, 45)'},
            'Reader-wide overrides must preserve Dot recap typography and action colour');
        assert.deepEqual(withCard.resumed, plain.resumed, 'Recap moved the resumed story lines');
        assert.ok(withCard.withListeningBar.height < withCard.originalHeight, 'Listening bar must reserve page height');
        assert.equal(withCard.withListeningBar.page, 0, 'The bar must keep the first recap page');
        assert.ok(withCard.withListeningBar.events.every(progress => progress === 0),
            'Listening bar must never publish story progress from a recap page');
        assert.equal(withCard.withListeningBar.progress, 0, 'Listening bar reflow must not count recap as reading');
        assert.deepEqual(withCard.start, { page: 0, progress: 0, lines: [] });
        assert.equal(withCard.totalPages - plain.totalPages, withCard.recapFragments);
        assert.deepEqual(withCard.turned, plain.turned, 'A page turn must land on the same story lines');
        assert.equal(withCard.turnProgress, plain.turnProgress, 'Page turns must save story progress');
        assert.deepEqual(withCard.dismissCalls, ['42']);
        assert.deepEqual(withCard.dismissed, plain.dismissed, 'Dismiss must keep the current story page and progress');
        assert.deepEqual(withCard.end, plain.end, 'Recap must preserve the chapter end');
        console.log(`Paged recap passed at ${width} × ${height}. Recap page count = ${withCard.recapFragments}`);
    }
} finally {
    fs.rmSync(tmp, { recursive: true, force: true, maxRetries: 5, retryDelay: 100 });
}
