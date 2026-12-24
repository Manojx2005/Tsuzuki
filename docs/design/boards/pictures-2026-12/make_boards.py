"""Boards for the three small picture features (P1.5b, P3.6, P3.7), Dot and Colour from one template.

    python make_boards.py <output folder>     writes failed-picture.html, chapter-pictures.html, seek-preview.html

Phone width is the S22's 360 dp. Colours illustrate TsuzukiTheme.tokens: build with tokens and MaterialTheme.typography.
Pictures are drawn shapes, not real covers.
"""
import os
import sys

FONT = 'file:///' + os.path.abspath('app/src/main/res/font').replace('\\', '/') + '/'
T = {
    'Dot': dict(bg='#000', tile='#0D0D0D', line='#262626', muted='#8A8A8A', acc='#FF2D2D', on='#FFF', body='SM', disp='DT', up='uppercase',
                discn='#FFF', page='#000', ink='#DADADA', dispw='900', ital='normal', off='#333'),
    'Colour': dict(bg='#1C2B4A', tile='#2E3C58', line='#46536D', muted='#C4C9D3', acc='#E9B44C', on='#1C2B4A', body='MR', disp='IS',
                   up='none', discn='#1C2B4A', page='#1C2B4A', ink='#E8EAF0', dispw='400', ital='italic', off='#5A657C'),
}
CSS = f"""@font-face{{font-family:SM;src:url({FONT}lnr_space_mono_bold.ttf)}}@font-face{{font-family:DT;src:url({FONT}lnr_doto.ttf);font-weight:100 900}}
@font-face{{font-family:MR;src:url({FONT}lnr_manrope.ttf);font-weight:200 800}}@font-face{{font-family:IS;src:url({FONT}lnr_instrument_serif_italic.ttf);font-style:italic}}
@font-face{{font-family:LT;src:url({FONT}lnr_literata.ttf)}}*{{box-sizing:border-box}}body{{margin:0;background:#3A3A3A;padding:20px;display:flex;gap:20px;width:max-content}}
.s{{position:relative;overflow:hidden;border-radius:28px}}svg{{display:block;flex:none}}"""


def art(w, h, i, r=10):
    a, b, c = [('#3B4A6B', '#7C5C8A', '#E7B98A'), ('#22483F', '#4F8C6B', '#D9E3A0'), ('#5A2B33', '#A6524A', '#F0B36E'),
               ('#23304F', '#476C9B', '#C9DCEB'), ('#46355E', '#8D6BA8', '#F3C7C0')][i % 5]
    return (f'<svg width="{w}" height="{h}" viewBox="0 0 160 90" preserveAspectRatio="xMidYMid slice" style="border-radius:{r}px">'
            f'<rect width="160" height="90" fill="{a}"/><circle cx="{40 + 22 * i}" cy="32" r="17" fill="{c}"/>'
            f'<path d="M0 90L{42 + i * 6} 40 84 72 {116 - i * 4} 48 160 82V90z" fill="{b}"/></svg>')


def icon(p, c, s=20):
    return (f'<svg width="{s}" height="{s}" viewBox="0 0 24 24" fill="none" stroke="{c}" stroke-width="2" stroke-linecap="round" '
            f'stroke-linejoin="round">{p}</svg>')


BROKEN = '<path d="M4 5h16v14H4zM4 16l5-5 3 3M14 12l2-2 4 4M4 3l16 18"/>'
RETRY = '<path d="M20 12a8 8 0 1 1-2.500-5.800M20 4v5h-5"/>'
SAVE = '<path d="M12 4v11M7 10l5 5 5-5M5 20h14"/>'


def failed(n):
    t = T[n]
    p = f"font:17px/29px LT;color:{t['ink']};margin:0 0 20px"
    box = (f'<div style="display:flex;align-items:center;gap:12px;height:56px;padding:0 6px 0 16px;margin:0 0 20px;border-radius:18px;'
           f'background:{t["tile"]};border:1px solid {t["line"]};font:13px {t["body"]};font-weight:700;color:#fff;text-transform:{t["up"]}">'
           f'{icon(BROKEN, t["muted"])}<span style="flex:1">Picture didn’t load</span>'
           f'<span style="display:flex;gap:8px;align-items:center;height:44px;padding:0 12px;color:{t["acc"]}">{icon(RETRY, t["acc"], 18)}Try again</span></div>')
    return (f'<div class="s" style="width:360px;height:560px;background:{t["page"]};padding:26px 24px">'
            f'<p style="{p}">The ledger lay open on the reading desk, its pages the colour of weak tea.</p>{box}'
            f'<p style="{p}">Ilse had tried three times to burn it. Three times the flame had curled away from the paper.</p>'
            f'<div style="margin:0 0 20px">{art(312, 150, 3, 0)}</div>'
            f'<p style="{p}">She said the names now, under her breath, one after another.</p></div>')


def chapters(n):
    t = T[n]
    rows = [('Ch. 96 · The Last Floor', '2h ago · 64 pages', 0, 1), ('Ch. 95 · Wet Paper', '6d ago', 1, 1), ('Ch. 94 · Seals', '13d ago', 2, 0.45),
            ('Ch. 93 · Brushfire', '20d ago', None, 1), ('Ch. 92 · Low Tide', '27d ago', 4, 1)]
    out = ''
    for i, (a, b, k, op) in enumerate(rows):
        pic = f'<div style="opacity:{op}">{art(80, 45, k)}</div>' if k is not None else ''
        out += (f'<div style="display:flex;align-items:center;gap:12px;height:64px;padding:0 14px 0 {10 if pic else 16}px;'
                f'{"border-top:1px solid " + t["line"] if i else ""}">{pic}<div style="flex:1;min-width:0;opacity:{op}"><div style="font:14px {t["body"]};font-weight:700;color:#fff;'
                f'white-space:nowrap;overflow:hidden;text-overflow:ellipsis;text-transform:{t["up"]}">{a}</div><div style="font:12px {t["body"]};'
                f'margin-top:4px;color:{t["muted"]};text-transform:{t["up"]}">{b}</div></div>{icon(SAVE, t["muted"])}</div>')
    return (f'<div class="s" style="width:360px;height:410px;background:{t["bg"]};padding:20px 12px"><div style="font:13px {t["body"]};font-weight:700;'
            f'color:{t["muted"]};padding:4px 8px 14px;text-transform:{t["up"]}">96 chapters</div>'
            f'<div style="background:{t["tile"]};border:1px solid {t["line"]};border-radius:22px;overflow:hidden">{out}</div></div>')


def player(n):
    t = T[n]
    x0, x1, at = 74, 700, 0.62
    x = x0 + (x1 - x0) * at
    if n == 'Dot':
        bar = ''.join(f'<div style="position:absolute;left:{x0 + (x1 - x0) * i / 39 - 3:.1f}px;top:297px;width:6px;height:6px;border-radius:3px;'
                      f'background:{"#fff" if i / 39 < at - .012 else t["acc"] if i / 39 < at + .014 else "#3a3a3a"}"></div>' for i in range(40))
    else:
        bar = (f'<div style="position:absolute;left:{x0}px;top:298px;width:{x1 - x0}px;height:4px;border-radius:2px;background:#ffffff44"></div>'
               f'<div style="position:absolute;left:{x0}px;top:298px;width:{x - x0}px;height:4px;border-radius:2px;background:{t["acc"]}"></div>'
               f'<div style="position:absolute;left:{x - 8}px;top:292px;width:16px;height:16px;border-radius:8px;background:{t["acc"]}"></div>')
    lab = f"position:absolute;font:13px {t['body']};font-weight:700;color:#fff"
    return (f'<div class="s" style="width:780px;height:360px;background:#111"><div style="opacity:.45">{art(780, 360, 0, 0)}</div>'
            f'<div style="position:absolute;inset:0;background:linear-gradient(#0008,#0000 35%,#0000 55%,#000c)"></div>'
            f'<div style="position:absolute;left:{x - 80}px;top:168px;width:160px;text-align:center"><div style="border:2px solid #fff;border-radius:14px;'
            f'overflow:hidden;height:90px">{art(156, 86, 2, 11)}</div><div style="font:15px {t["body"]};font-weight:700;color:#fff;margin-top:6px">14:42</div></div>'
            f'{bar}<div style="{lab};left:20px;top:291px">11:06</div><div style="{lab};left:712px;top:291px">-12:40</div></div>')


if __name__ == '__main__':
    for name, draw, col in (('failed-picture', failed, 'row'), ('chapter-pictures', chapters, 'row'), ('seek-preview', player, 'column')):
        with open(os.path.join(sys.argv[1], name + '.html'), 'w', encoding='utf-8', newline='') as f:
            f.write(f'<!doctype html><meta charset="utf-8"><style>{CSS}body{{flex-direction:{col}}}</style><body>{draw("Dot")}{draw("Colour")}')
