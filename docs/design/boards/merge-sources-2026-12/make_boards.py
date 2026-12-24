"""Boards for the "merge sources" plan (docs/PLAN-MERGE-SOURCES.md), Dot and Colour from one template. Drawn, not approved.

    python docs/design/boards/merge-sources-2026-12/make_boards.py <output folder>     run it from the repository root

Phone width is the S22's 360 dp. Colours illustrate TsuzukiTheme.tokens: build with tokens and MaterialTheme.typography.
The title, chapters, sites and numbers are invented.
"""
import os
import sys

FONT = 'file:///' + os.path.abspath('app/src/main/res/font').replace('\\', '/') + '/'
T = {
    'Dot': dict(bg='#000', tile='#0D0D0D', line='#262626', muted='#8A8A8A', acc='#FF2D2D', on='#FFF', body='SM', disp='DT', up='uppercase',
                own='#FFF', lent='#FF2D2D', none='#262626', dispw='900', ital='normal', size=30, num='DT', seg='4px', sheet='#0D0D0D'),
    'Colour': dict(bg='#1C2B4A', tile='#2E3C58', line='#46536D', muted='#C4C9D3', acc='#E9B44C', on='#1C2B4A', body='MR', disp='IS',
                   up='none', own='#E9B44C', lent='#7CC4FF', none='#46536D', dispw='400', ital='italic', size=34, num='MR', seg='2px',
                   sheet='#24334F'),
}
CSS = f"""@font-face{{font-family:SM;src:url({FONT}lnr_space_mono_bold.ttf)}}@font-face{{font-family:DT;src:url({FONT}lnr_doto.ttf);font-weight:100 900}}
@font-face{{font-family:MR;src:url({FONT}lnr_manrope.ttf);font-weight:200 800}}@font-face{{font-family:IS;src:url({FONT}lnr_instrument_serif_italic.ttf);font-style:italic}}
*{{box-sizing:border-box}}body{{margin:0;background:#3A3A3A;padding:20px;display:flex;align-items:flex-start;gap:20px;width:max-content}}
.s{{position:relative;overflow:hidden;border-radius:28px;width:360px}}svg{{display:block;flex:none}}"""

BACK = '<path d="M15 5l-7 7 7 7"/>'
SAVE = '<path d="M12 4v11M7 10l5 5 5-5M5 20h14"/>'
NEXT = '<path d="M9 5l7 7-7 7"/>'
CLOSE = '<path d="M6 6l12 12M18 6L6 18"/>'
PLUS = '<path d="M12 5v14M5 12h14"/>'
GRIP = ''.join(f'<circle cx="{x}" cy="{y}" r="1" fill="currentColor"/>' for x in (9, 15) for y in (6, 12, 18))


def icon(p, c, s=20):
    return (f'<svg width="{s}" height="{s}" viewBox="0 0 24 24" fill="none" stroke="{c}" stroke-width="2" stroke-linecap="round" '
            f'stroke-linejoin="round" color="{c}">{p}</svg>')


def text(t, s, size=14, colour='#fff', extra=''):
    return f'<div style="font:{size}px/1.350 {t["body"]};font-weight:700;color:{colour};text-transform:{t["up"]};{extra}">{s}</div>'


def tile(t, inner, extra=''):
    return f'<div style="background:{t["tile"]};border:1px solid {t["line"]};border-radius:22px;overflow:hidden;{extra}">{inner}</div>'


def title(t, s, size=None):
    return (f'<div style="font:{t["ital"]} {t["dispw"]} {size or t["size"]}px/1.100 {t["disp"]};color:#fff;text-transform:{t["up"]};'
            f'white-space:nowrap">{s}</div>')


CUT = 'white-space:nowrap;overflow:hidden;text-overflow:ellipsis'


def book_chapters(n):
    t = T[n]
    rows = [('Ch. 89 · Cold Harbour', '3d ago', 1), ('Ch. 88 · Two Keys', 'Moth Archive · 5d ago', 1),
            ('Ch. 87 · Salt Water', 'Moth Archive · 5d ago', .45), None, ('Ch. 84 · The Lower Gate', '19d ago', .45),
            ('Ch. 83 · Glasswork', '20d ago', .45)]
    out = ''
    for i, r in enumerate(rows):
        top = f'border-top:1px solid {t["line"]};' if i else ''
        if r is None:
            rule = f'<div style="flex:1;height:1px;background:{t["line"]}"></div>'
            out += (f'<div style="display:flex;align-items:center;gap:12px;height:48px;padding:0 16px;{top}">{rule}'
                    f'{text(t, "Missing 2 chapters", 12, t["muted"])}{text(t, "Find", 13, t["acc"])}{rule}</div>')
            continue
        a, b, op = r
        out += (f'<div style="display:flex;align-items:center;gap:12px;height:64px;padding:0 14px 0 16px;{top}">'
                f'<div style="flex:1;min-width:0;opacity:{op}">{text(t, a, 14, "#fff", CUT)}{text(t, b, 12, t["muted"], CUT + ";margin-top:3px")}</div>'
                f'{"" if "Moth" in b else icon(SAVE, t["muted"])}</div>')
    return (f'<div class="s" style="background:{t["bg"]};padding:16px 12px 20px"><div style="padding:0 8px 12px">{text(t, "412 chapters", 15)}'
            f'{text(t, "Missing 2 chapters", 12, t["acc"], "margin-top:2px")}</div>{tile(t, out)}</div>')


def bar(t, kind, h):
    """40 marks for 414 chapters. kind: which marks the site has ('own', 'lent') or who fills them ('all')."""
    filled = {9, 23, 24}
    absent = {37, 38}
    open_gap = 8
    out = ''
    for i in range(40):
        if kind == 'all':
            c = t['none'] if i == open_gap else t['lent'] if i in filled else t['own']
        elif kind == 'own':
            c = t['none'] if i in filled or i == open_gap else t['own']
        else:
            c = t['none'] if i in absent or i == open_gap else t['lent']
        out += f'<div style="flex:1;height:{h}px;border-radius:{t["seg"]};background:{c}"></div>'
    return f'<div style="display:flex;gap:2px">{out}</div>'


def merge_sources(n):
    t = T[n]
    head = (f'<div style="display:flex;align-items:center;gap:12px;margin-bottom:12px"><div style="width:44px;height:44px;border-radius:22px;'
            f'background:{t["tile"]};border:1px solid {t["line"]};display:grid;place-items:center">{icon(BACK, "#fff")}</div>'
            f'<div>{title(t, "Merge sources")}{text(t, "The Glass Orchard", 12, t["muted"])}</div></div>')
    total = (f'<div style="padding:12px 14px 12px"><div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">'
             f'{text(t, "Combined", 12, t["muted"])}<div style="font:900 26px/1 {t["num"]};color:{t["acc"]}">412/414</div></div>{bar(t, "all", 16)}'
             f'{text(t, "7 come from Moth Archive. 2 gaps left.", 12, t["muted"], "margin-top:9px")}</div>'
             f'<div style="display:flex;align-items:center;height:48px;padding:0 12px 0 14px;border-top:1px solid {t["line"]}">'
             f'{text(t, "3 chapters to check", 14, "#fff", "flex:1")}{icon(NEXT, t["muted"])}</div>')

    def site(k, name, line, kind):
        end = f'<div style="width:40px;height:44px;display:grid;place-items:center">{icon(CLOSE, t["muted"], 18)}</div>' if k > 1 else ''
        return tile(t, f'<div style="padding:4px 14px 13px 8px"><div style="display:flex;align-items:center;gap:8px;height:56px">'
                       f'<div style="width:28px">{icon(GRIP, t["muted"], 24)}</div><div style="width:22px;font:900 24px/1 {t["num"]};color:#fff">{k}</div>'
                       f'<div style="flex:1;min-width:0;padding-left:6px">{text(t, name, 15, "#fff", CUT)}{text(t, line, 12, t["muted"], CUT)}</div>{end}</div>'
                       f'<div style="padding-left:6px">{bar(t, kind, 8)}</div></div>', 'margin-top:8px')
    add = (f'<div style="display:flex;justify-content:center;align-items:center;gap:10px;height:52px;margin-top:8px;border-radius:22px;'
           f'border:1px dashed {t["muted"]}">{icon(PLUS, "#fff", 18)}{text(t, "Add another source")}</div>')
    return (f'<div class="s" style="background:{t["bg"]};padding:16px 12px 20px">{head}{tile(t, total)}'
            f'{text(t, "Priority · drag to reorder", 12, t["muted"], "padding:16px 8px 2px")}'
            f'{site(1, "Lantern Shelf", "Main · 405 chapters", "own")}{site(2, "Moth Archive", "398 chapters · fills 7", "lent")}{add}</div>')


def check_chapters(n):
    t = T[n]
    rows = [('Ch. 40.5 · Lamplight', 'Extra chapter, only here', 1), ('Ch. 85 (1) and 85 (2)', 'Split in two here', 0),
            ('Afterword', 'Has no number', 0)]
    out = ''
    for i, (a, b, on) in enumerate(rows):
        pill = (f'<div style="height:36px;min-width:72px;padding:0 14px;border-radius:18px;display:grid;place-items:center;'
                f'{"background:" + t["acc"] if on else "border:1px solid " + t["muted"]}">{text(t, "Added" if on else "Add", 13, t["on"] if on else "#fff")}</div>')
        out += (f'<div style="display:flex;align-items:center;gap:10px;height:64px;{"border-top:1px solid " + t["line"] if i else ""}">'
                f'<div style="flex:1;min-width:0">{text(t, a, 14, "#fff", CUT)}{text(t, b, 12, t["muted"], CUT + ";margin-top:2px")}</div>{pill}</div>')
    return (f'<div class="s" style="background:{t["sheet"]};border:1px solid {t["line"]};padding:10px 20px 18px">'
            f'<div style="width:36px;height:4px;border-radius:2px;background:{t["muted"]};margin:0 auto 14px"></div>{title(t, "3 to check", 30)}'
            f'{text(t, "From Moth Archive. Nothing is added until you choose.", 12, t["muted"], "margin:6px 0 8px")}{out}</div>')


def chapter_failed(n):
    t = T[n]

    def pill(s, on):
        return (f'<div style="height:44px;padding:0 16px;border-radius:22px;display:grid;place-items:center;'
                f'{"background:" + t["acc"] if on else "border:1px solid " + t["muted"]}">{text(t, s, 13, t["on"] if on else "#fff", "white-space:nowrap")}</div>')
    inner = (f'{text(t, "Couldn’t load · Ch. 90", 12, t["muted"])}'
             f'<div style="font:{t["ital"]} {t["dispw"]} 27px/1.150 {t["disp"]};color:#fff;text-transform:{t["up"]};margin:10px 0 8px">The page was not found</div>'
             f'{text(t, "The source may have moved or removed this page.", 13, t["muted"])}'
             f'<div style="border:1px dashed {t["muted"]}88;border-radius:12px;padding:12px;margin:12px 0 16px;font:11px {t["body"]};color:{t["muted"]}">'
             f'HTTP 404 · Lantern Shelf</div>'
             f'<div style="display:flex;flex-wrap:wrap;gap:8px">{pill("Read from another site", 1)}{pill("Retry", 0)}</div>')
    return f'<div class="s" style="background:{t["bg"]};padding:28px 16px">{tile(t, inner, "padding:18px 16px;border-radius:24px")}</div>'


if __name__ == '__main__':
    for name, draw in (('book-chapters', book_chapters), ('merge-sources', merge_sources), ('check-chapters', check_chapters),
                       ('chapter-failed', chapter_failed)):
        with open(os.path.join(sys.argv[1], name + '.html'), 'w', encoding='utf-8', newline='') as f:
            f.write(f'<!doctype html><meta charset="utf-8"><style>{CSS}</style><body>{draw("Dot")}{draw("Colour")}')
