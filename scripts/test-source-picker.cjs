// Run from the repository root: node scripts/test-source-picker.cjs [chromium executable]
const assert = require('node:assert/strict');
const { execFileSync } = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { pathToFileURL } = require('node:url');

const kotlin = fs.readFileSync(
    'app/src/main/java/eu/kanade/tachiyomi/ui/customsource/ElementSelectorScreen.kt',
    'utf8',
);
const start = kotlin.indexOf('ELEMENT_SELECTOR_JS = """') + 'ELEMENT_SELECTOR_JS = """'.length;
const picker = kotlin.slice(start, kotlin.indexOf('"""', start)).replaceAll("${'$'}", '$');

const link = (i, text = `Chapter ${i}`) => `<a href="file:///c${i}">${text}</a>`;
const rows = (count, row) => Array.from({ length: count }, (_, i) => row(i + 1)).join('');
const menu = `<ul class="menu">${rows(5, i => `<li>${link(i, 'Menu')}</li>`)}</ul>`;

// name: [page, how many chapters it has, whether the oldest is on top (null: the page does not tell)]
const pages = {
    'a plain list': [`<h1>Book</h1><p>Text</p><ul>${rows(2, i => `<li>${link(i)}</li>`)}</ul>`, 2, true],
    'a list inside wrappers, with a menu': [
        `<div id="page"><div>${menu}</div><div class="main"><ul class="chapters">${
            rows(30, i => `<li>${link(31 - i)}</li>`)}</ul></div></div>`, 30, false],
    'rows with changing classes': [
        `${menu}<div class="list">${rows(20, i => `<div class="${i % 2 ? 'odd' : 'even'} row">${link(i)}</div>`)}</div>`, 20, true],
    'a table': [`${menu}<table id="list"><tbody>${
        rows(12, i => `<tr><td>${i}</td><td>${link(i)}</td></tr>`)}</tbody></table>`, 12, true],
    'links without rows': [`${menu}<div class="list">${rows(15, i => link(200 - i, `Vol. 2 Chapter ${200 - i}`))}</div>`, 15, false],
    'two volumes': [`${menu}<div id="toc">${rows(2, v => `<h2>Volume ${v}</h2><ul class="volume">${
        rows(8 + v, i => `<li>${link(v * 100 + i)}</li>`)}</ul>`)}</div>`, 19, true],
    'names without numbers': [`<ul class="list">${['Chapter one', 'Chapter two', 'Chapter three'].map(name =>
        `<li><a href="file:///${name.slice(-3)}">${name}</a></li>`).join('')}</ul>`, 3, null],
    'no chapters': ['<h1>Book</h1><p>Text</p>', 0, null],
};

const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'tsuzuki-picker-'));
try {
    const browser = process.argv[2] ?? (process.platform === 'win32'
        ? 'C:/Program Files/Google/Chrome/Application/chrome.exe' : 'chromium');
    for (const [name, [body, count, oldestFirst]] of Object.entries(pages)) {
        const file = path.join(tmp, 'page.html');
        fs.writeFileSync(file, `<!doctype html><meta charset="utf-8"><body>${body}<script>${picker}</script><script>
            const found = window.autoDetectChapters();
            const saved = found && window.detectItemSelector(JSON.stringify([found]));
            const items = saved ? Array.from(document.querySelectorAll(saved)) : [];
            const chapters = items.filter(i => /Chapter/.test(i.textContent)).length;
            const oldestFirst = saved ? window.oldestChapterFirst(saved) : null;
            document.body.innerHTML = '<pre id="result"></pre>';
            document.getElementById('result').textContent = JSON.stringify({ found, saved, matches: items.length, chapters, oldestFirst });
        </script>`);
        const dom = execFileSync(browser, [
            '--headless', '--disable-gpu', '--disable-background-networking', '--no-first-run', '--no-default-browser-check',
            `--user-data-dir=${path.join(tmp, 'profile')}`, '--dump-dom', pathToFileURL(file).href,
        ], { encoding: 'utf8', timeout: 30000, stdio: ['ignore', 'pipe', 'pipe'] });
        const text = dom.match(/<pre id="result">([^<]+)<\/pre>/)?.[1].replaceAll('&gt;', '>');
        const result = JSON.parse(text ?? '{}');
        assert.equal(result.chapters, count, `${name}: every chapter (${text})`);
        assert.equal(result.matches, count, `${name}: nothing else (${text})`);
        assert.equal(result.oldestFirst, oldestFirst, `${name}: order (${text})`);
        console.log(`${name}: ${result.saved || 'nothing'}, ${result.matches}`);
    }
} finally {
    fs.rmSync(tmp, { recursive: true, force: true, maxRetries: 5, retryDelay: 100 });
}
