"""Boards for Phase 2 (P2.1 Settings, P2.2 More, P2.3 first run, P2.7 Home), Dot and Colour from one template.

    python make_boards.py <canvas folder> <static folder>

Canvas folder: `.dc.html` files plus canvas.json for the private design canvas. Static folder: plain HTML of the same
screens for screenshots. Phone size is the S22's: 360 x 780 dp; `Settings` is drawn at its whole scrolling height.
`wide.py` adds the tablet, foldable and sideways phone layouts, `browse.py` draws Browse and the source pages.
Colours illustrate TsuzukiTheme.tokens: build with tokens and MaterialTheme.typography, never with these values.
"""
import html
import json
import os
import sys

W, H = 360, 780

THEMES = {
    'Dot': dict(
        page="background-color:#000;background-image:radial-gradient(#1C1C1C 1px,transparent 1.2px);background-size:12px 12px",
        bg='#000000', tile='background:#0D0D0D;border:1px solid #262626', solid='#0D0D0D', line='#262626',
        muted='#8A8A8A', accent='#FF2D2D', onacc='#FFFFFF', selink='#000000', off='#2E2E2E', sheet='#0D0D0D',
        hero='background:#0D0D0D;border:1px solid #262626', heroink='#FFFFFF', herosub='#8A8A8A', disc='#FF2D2D',
        discink='#FFFFFF', nav='background:#111111;border:1px solid #2A2A2A', up='text-transform:uppercase;',
        disp="font-family:'Doto','DotGothic16',monospace;font-weight:900", body="'Space Mono','M PLUS 1 Code',monospace",
        num="font-family:'Doto',monospace;font-weight:900", label='letter-spacing:1.2px;', circle='background:#000000;border:1px solid #2A2A2A',
    ),
    'Colour': dict(
        page='background:#1C2B4A', bg='#1C2B4A', tile='background:#2E3C58;border:1px solid #2E3C58', solid='#2E3C58',
        line='#46536D', muted='#C4C9D3', accent='#E9B44C', onacc='#1C2B4A', selink='#1C2B4A', off='#5A657C',
        sheet='#24324F', hero='background:#E9B44C;border:1px solid #E9B44C', heroink='#1C2B4A', herosub='#33405A',
        disc='#1C2B4A', discink='#E9B44C', nav='background:#142038;border:1px solid #142038', up='',
        disp="font-family:'Instrument Serif','Noto Serif JP',serif;font-style:italic;font-weight:400",
        body="'Manrope','Zen Kaku Gothic New',sans-serif", num="font-family:'Manrope',sans-serif;font-weight:800",
        label='', circle='background:#2E3C58;border:1px solid #2E3C58',
    ),
}

FONTS = ('https://fonts.googleapis.com/css2?family=Doto:wght@900&amp;family=Space+Mono:wght@400;700&amp;'
         'family=Instrument+Serif:ital@0;1&amp;family=Manrope:wght@500;700;800&amp;family=DotGothic16&amp;'
         'family=M+PLUS+1+Code:wght@400;700&amp;family=Noto+Serif+JP:wght@600&amp;'
         'family=Zen+Kaku+Gothic+New:wght@500;700&amp;display=swap')

ICON = {
    'gear': '<circle cx="12" cy="12" r="3.2"/><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1"/>',
    'history': '<path d="M4 12a8 8 0 1 0 2.6-5.9M4 4v4h4M12 8v5l3 2"/>',
    'down': '<path d="M12 4v11M7 10l5 5 5-5M5 20h14"/>',
    'stats': '<path d="M5 20v-7M12 20V5M19 20v-10"/>',
    'label': '<path d="M4 6h10l6 6-6 6H4z"/>',
    'store': '<path d="M4 6h16v5H4zM4 13h16v5H4zM7 8.5h.01M7 15.5h.01"/>',
    'help': '<circle cx="12" cy="12" r="9"/><path d="M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.3-1 .8-1 1.7M12 17h.01"/>',
    'info': '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/>',
    'cloud': '<path d="M7 18a4 4 0 0 1-.5-8A6 6 0 0 1 18 9.5a4 4 0 0 1-.5 8.5zM12 10v5M10 13l2 2 2-2"/>',
    'eyeoff': '<path d="M3 12s3.5-6 9-6 9 6 9 6-3.500 6-9 6-9-6-9-6zM5 4l14 16"/>',
    'back': '<path d="M19 12H5M11 6l-6 6 6 6"/>',
    'search': '<circle cx="11" cy="11" r="6.500"/><path d="M20 20l-4-4"/>',
    'chev': '<path d="M9 6l6 6-6 6"/>',
    'open': '<path d="M6 9l6 6 6-6"/>',
    'close': '<path d="M6 15l6-6 6 6"/>',
    'book': '<path d="M5 4h12a2 2 0 0 1 2 2v14H7a2 2 0 0 1-2-2zM5 18a2 2 0 0 1 2-2h12"/>',
    'phones': '<path d="M5 15v-3a7 7 0 0 1 14 0v3M5 14h3v6H5zM16 14h3v6h-3z"/>',
    'player': '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M10 9l5 3-5 3z"/>',
    'lang': '<path d="M4 6h9M8.500 4v2M11 6c-1 4-4 7-7 8M6 9c1 2 3 4 5 5M12 20l4-10 4 10M13.500 17h5"/>',
    'check': '<path d="M5 12l5 5 9-10"/>',
    'compass': '<circle cx="12" cy="12" r="9"/><path d="M15.500 8.500l-2 5-5 2 2-5z"/>',
    'palette': '<circle cx="12" cy="12" r="9"/><path d="M8 10h.01M12 8h.01M16 10h.01M9 15h.01"/>',
    'lock': '<rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
    'code': '<path d="M8 8l-4 4 4 4M16 8l4 4-4 4"/>',
    'plus': '<path d="M12 5v14M5 12h14"/>',
    'up': '<path d="M12 16V5M7 10l5-5 5 5M5 20h14"/>',
    'folder': '<path d="M4 6h6l2 2h8v11H4z"/>',
    'pages': '<path d="M12 6v14M12 6c-2-1.500-5-2-8-2v14c3 0 6 .5 8 2 2-1.500 5-2 8-2V4c-3 0-6 .5-8 2z"/>',
}

CHAPTERS = [  # real names, from 3 on
    'The Bitter Truth', 'Stars Fell', 'Start Over', 'Concentrate and Try Again', 'Of Gaps And Pretending', 'Perspective', 'Cheaters',
    'Overlooked Details', 'Limiters', 'Soul Web', 'Any Second Now', 'The Sister Effect', 'Busy Friday', 'We Need To Talk', 'Sympathy for the Spider',
    'The Pact is Sealed', 'Tangled Webs', 'A Matter of Faith', 'Wheel of Fortune', 'Complications', 'Lighting the Fuse', 'Smoke and Mirrors',
    'The Unexpected', 'Soulkill', 'Cast Adrift', 'Cauldron', 'The Hunters and the Hunted', 'A Game of Shops', 'Marked', 'Alternatives', 'Gateways',
    'Unreasonable Things', 'Mistakes Have Been Made', 'A Battle of Minds', 'Slow Burn', 'Return to Cyoria', 'Suspicious Coincidences',
    'Shifting Tracks',
]


class Board:
    """Draws one screen in one theme. `live` writes canvas markup; otherwise plain HTML with `state` applied."""

    fmt, targets, inset = '', None, 31

    def __init__(self, theme, live, state=None, ja=False, size=(W, H)):
        self.w, self.h = size
        self.t, self.name, self.live, self.ja = THEMES[theme], theme, live, ja
        self.state = state or {}
        self.keys = {}

    # ---- pieces -------------------------------------------------------------------------------------------------
    def href(self, target):
        if not target:
            return '#'
        if self.targets is not None and target not in self.targets:
            return '#'
        return f'{file_name(self.fmt + target, self.name)}.dc.html' if self.live else '#'

    def icon(self, name, color, size=22):
        return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="{color}" stroke-width="1.9" '
                f'stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" style="flex:none">{ICON[name]}</svg>')

    def play(self, color, size=22):
        return f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="{color}" aria-hidden="true"><path d="M8 5l11 7-11 7z"></path></svg>'

    def text(self, s, size=15, weight=700, color='#FFFFFF', extra='', tag='div', upper=True):
        u = self.t['up'] if upper else ''
        return f'<{tag} style="margin:0;font-size:{size}px;line-height:1.35;font-weight:{weight};color:{color};{u}{extra}">{html.escape(s)}</{tag}>'

    def title(self, s, size=44, extra=''):
        return (f'<h1 style="margin:0;{self.t["disp"]};font-size:{size}px;line-height:1.04;color:#FFFFFF;'
                f'{self.t["up"]}{extra}">{html.escape(s)}</h1>')

    def kicker(self, s, extra=''):
        return self.text(s, 12, 700, self.t['muted'], self.t['label'] + extra)

    def sect(self, s):
        return self.kicker(s, 'padding:10px 8px 6px;')

    def when(self, key, value, body, default):
        """Shows `body` while state `key` is `value`."""
        self.keys.setdefault(key, default)
        if self.live:
            shown = 'true' if default == value else 'false'
            return (f'<sc-if value="{{{{ {key}_{value} }}}}" hint-placeholder-val="{{{{ {shown} }}}}">{body}</sc-if>')
        return body if self.state.get(key, default) == value else ''

    def click(self, key, value):
        return f' onClick="{{{{ set_{key}_{value} }}}}"' if self.live else ''

    def switch(self, on, ink_on_tile=True):
        t = self.t
        track, knob = (t['accent'], 'margin-left:18px') if on else (t['off'], 'margin-left:0')
        fill = t['onacc'] if on else '#FFFFFF'
        return (f'<span aria-hidden="true" style="flex:none;box-sizing:border-box;width:42px;height:24px;border-radius:12px;padding:3px;'
                f'background:{track};display:block"><span style="display:block;width:18px;height:18px;border-radius:9px;'
                f'background:{fill};{knob}"></span></span>')

    def nav(self, active):
        t = self.t
        names = [('ホーム', 'HomeOne'), ('ライブラリ', ''), ('新着', ''), ('ブラウズ', 'BrowseA'), ('その他', 'Main')] if self.ja else \
            [('Home', 'HomeOne'), ('Library', ''), ('New', ''), ('Browse', 'BrowseA'), ('More', 'Main')]
        items = ''
        for i, (n, target) in enumerate(names):
            on = i == active
            look = f'background:#FFFFFF;color:{t["selink"]}' if on else f'color:{t["muted"]}'
            items += (f'<a href="{self.href(target)}" style="flex:1 1 0;min-width:0;height:48px;border-radius:24px;display:flex;align-items:center;'
                      f'justify-content:center;font-size:11px;font-weight:700;text-decoration:none;{t["up"]}{look}">{n}</a>')
        return (f'<div style="position:absolute;left:0;right:0;bottom:0;height:{47 + self.inset}px;background:{t["bg"]}"></div>'
                f'<nav aria-label="Main" style="position:absolute;left:16px;right:16px;bottom:{self.inset}px;height:62px;box-sizing:border-box;border-radius:31px;'
                f'padding:6px;display:flex;align-items:center;{t["nav"]}">{items}</nav>')

    def header(self, s, back, end=''):
        t = self.t
        return (f'<div style="display:flex;align-items:center;gap:8px;padding:36px 12px 8px">'
                f'<a href="{self.href(back)}" aria-label="Back" style="flex:none;width:48px;height:48px;border-radius:24px;display:flex;align-items:center;'
                f'justify-content:center;box-sizing:border-box;{t["circle"]}">{self.icon("back", "#FFFFFF")}</a><div style="flex:1;min-width:0;padding:0 4px">{self.title(s, self.fit_title(s, 200 if end else 250, 36))}</div>{end}</div>')

    def segments(self, key, options, default, top=0):
        t, out = self.t, ''
        for value, name in options:
            for on in (True, False):
                look = f'background:#FFFFFF;color:{t["selink"]}' if on else 'background:transparent;color:#FFFFFF'
                b = (f'<button type="button"{self.click(key, value)} style="flex:1;height:42px;border:0;border-radius:21px;font-family:inherit;'
                     f'font-size:13px;font-weight:700;cursor:pointer;{t["up"]}{look}">{name}</button>')
                self.keys.setdefault(key, default)
                if self.live:
                    cond = f'{key}_{value}' if on else f'{key}_not_{value}'
                    shown = 'true' if (default == value) == on else 'false'
                    out += f'<sc-if value="{{{{ {cond} }}}}" hint-placeholder-val="{{{{ {shown} }}}}">{b}</sc-if>'
                elif (self.state.get(key, default) == value) == on:
                    out += b
        return f'<div style="display:flex;padding:3px;margin:{top}px 0 0;border-radius:24px;{t["tile"]}">{out}</div>'

    def rows(self, items):
        """Settings rows: (name, value or True/False, optional hint)."""
        t, out = self.t, ''
        for name, value, *hint in items:
            right = self.switch(value) if isinstance(value, bool) else self.text(value, 13, 700, t['accent'], 'text-align:right;flex:none;')
            sub = self.text(hint[0], 12, 500, t['muted']) if hint else ''
            out += (f'<button type="button" style="width:100%;min-height:48px;box-sizing:border-box;padding:4px 14px;display:flex;align-items:center;gap:12px;'
                    f'justify-content:space-between;background:transparent;border:0;font-family:inherit;text-align:left;cursor:pointer">'
                    f'<span style="min-width:0">{self.text(name, 14, 700)}{sub}</span>{right}</button>')
        return f'<div style="border-radius:20px;padding:2px 0;{t["tile"]}">{out}</div>'

    fold_open = 'no'

    def fold(self, key, hint, body):
        """The Advanced options row; opens in place."""
        t = self.t

        def bar(opened):
            return (f'<button type="button"{self.click(key, "no" if opened else "yes")} aria-expanded="{str(opened).lower()}" style="width:100%;min-height:52px;'
                    f'margin-top:8px;box-sizing:border-box;padding:6px 14px;display:flex;align-items:center;gap:12px;justify-content:space-between;'
                    f'border-radius:24px;font-family:inherit;text-align:left;cursor:pointer;{t["tile"]}"><span style="min-width:0">'
                    f'{self.text("Advanced options", 14, 700)}{self.text(hint, 11, 500, t["muted"], "white-space:nowrap;overflow:hidden;text-overflow:ellipsis;")}</span>'
                    f'{self.icon("close" if opened else "open", t["accent"])}</button>')
        return self.when(key, 'no', bar(False), self.fold_open) + self.when(key, 'yes', bar(True) + f'<div style="height:8px"></div>{body}', self.fold_open)

    def fit_title(self, s, room, most=34):
        """Display titles as large as their row allows (Doto is 0.6 em wide, Instrument Serif italic about 0.42)."""
        return max(18, min(most, int(room / (len(s) * (.6 if self.name == 'Dot' else .42)))))

    def cover(self, title, w, h, art=0, extra='', size=15, colours=None):
        """Drawn stand-ins in the style of the first boards: a spine, one shape, the title in serif."""
        a, z = colours or [('#3A4F86', '#E9B44C'), ('#6B4E3A', '#F0C9A0'), ('#2F5A5A', '#A9D6C8')][art % 3]
        rings = ''.join(f'<circle cx="62" cy="66" r="{q}" fill="none" stroke="{z}" stroke-width="2.2" opacity="{1 - q / 90:.2f}"></circle>' for q in (5, 14, 24, 34, 45, 57))
        rain = ''.join(f'<path d="M{q} 0L{q - 90} 130" stroke="{z}" stroke-width="2.4" opacity=".5"></path>' for q in range(30, 220, 17))
        waves = ''.join(f'<path d="M0 {q}q15 -13 30 0t30 0t30 0t30 0" fill="none" stroke="{z}" stroke-width="2.6" opacity="{1.1 - (q - 40) / 110:.2f}"></path>' for q in range(40, 118, 13))
        art_svg = [
            f'<circle cx="62" cy="58" r="30" fill="{z}"></circle><circle cx="74" cy="50" r="26" fill="{a}"></circle><circle cx="96" cy="24" r="1.8" fill="{z}"></circle><circle cx="26" cy="98" r="1.8" fill="{z}"></circle>',
            f'<circle cx="62" cy="70" r="31" fill="{z}"></circle><path d="M0 84h120" stroke="{a}" stroke-width="5"></path><path d="M0 96h120" stroke="{z}" stroke-width="2" opacity=".6"></path>',
            f'<path d="M32 104V60a30 30 0 0 1 60 0v44H76V60a14 14 0 0 0-28 0v44z" fill="{z}"></path>',
            rings, f'{rain}<circle cx="84" cy="44" r="17" fill="{z}"></circle>', waves,
            f'<path d="M18 106L58 34l40 72z" fill="{z}"></path><path d="M58 106l28-48 28 48z" fill="{z}" opacity=".45"></path>',
        ][art % 7]
        return (f'<div style="position:relative;width:{w}px;height:{h}px;flex:none;border-radius:6px 8px 8px 6px;overflow:hidden;background:{a};{extra}">'
                f'<svg viewBox="0 0 120 180" width="{w}" height="{h}" preserveAspectRatio="xMidYMin slice" aria-hidden="true" style="position:absolute;left:0;top:0">{art_svg}</svg>'
                f'<span aria-hidden="true" style="position:absolute;left:0;top:0;bottom:0;width:{max(4, round(w * .05))}px;background:rgba(0,0,0,.28);border-right:1px solid rgba(255,255,255,.16)"></span>'
                f'<div style="position:absolute;left:{max(10, round(w * .11))}px;right:8px;bottom:10px;font-family:\'Instrument Serif\',serif;font-size:{size}px;line-height:1.1;color:#FFFFFF">{html.escape(title)}</div></div>')

    def progress(self, p, on_hero):
        t = self.t
        if self.name == 'Dot':
            here = round(p * 17)
            dots = ''.join(f'<span style="width:6px;height:6px;border-radius:3px;background:{"#FF2D2D" if i == here else "#FFFFFF" if i < here else "#2E2E2E"}"></span>' for i in range(18))
            return f'<div aria-hidden="true" style="display:flex;justify-content:space-between">{dots}</div>'
        return (f'<div aria-hidden="true" style="height:6px;border-radius:3px;background:#C79A41"><div style="width:{max(3, round(p * 100))}%;height:6px;'
                f'border-radius:3px;background:{t["heroink"]}"></div></div>')

    def phone(self, body, height=None, nav=None):
        t = self.t
        bar = self.nav(nav) if nav is not None else ''
        return (f'<div style="position:relative;width:{self.w}px;height:{height or self.h}px;box-sizing:border-box;overflow:hidden;color:#FFFFFF;font-family:{t["body"]};{t["page"]}">'
                f'{body}{bar}</div>')

    # ---- screens ------------------------------------------------------------------------------------------------
    def more(self, anime_off=False):
        t, ja = self.t, self.ja
        L = (lambda en, jp: jp) if ja else (lambda en, jp: en)

        def shape(top, name):
            return f'<span style="display:flex;justify-content:space-between;align-items:center;width:100%;height:24px">{top}</span>{self.text(name, 12 if self.w < 340 else 13, 700, extra="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;")}'
        look = f'min-width:0;min-height:68px;box-sizing:border-box;padding:9px {11 if self.w < 340 else 14}px;border-radius:22px;display:flex;flex-direction:column;justify-content:space-between;{t["tile"]}'

        def toggle(icon, name, on):
            return f'<button type="button" aria-pressed="{str(on).lower()}" style="{look};font-family:inherit;text-align:left;cursor:pointer">{shape(self.icon(icon, "#FFFFFF") + self.switch(on), name)}</button>'

        def tile(icon, name, target='', value=''):
            v = f'<span style="{t["num"]};font-size:26px;line-height:1;color:{t["accent"]}">{value}</span>' if value else ''
            return f'<a href="{self.href(target)}" style="{look};text-decoration:none">{shape(self.icon(icon, "#FFFFFF") + v, name)}</a>'
        g = ''.join([
            toggle('cloud', L('Downloaded only', 'ダウンロード済みのみ'), False), toggle('eyeoff', L('Incognito mode', 'シークレットモード'), False),
            tile('gear', L('Settings', '設定'), 'Settings'), tile('history', L('History', '履歴')),
            tile('down', L('Download queue', 'ダウンロードキュー'), '', '3'), tile('stats', L('Statistics', '統計情報')),
            tile('label', L('Categories', 'カテゴリー')), tile('store', L('Data and storage', 'データとストレージ')),
            tile('help', L('Help', 'ヘルプ')), tile('info', L('About', 'アプリについて')),
        ])
        if anime_off:
            g += (f'<a href="#" style="grid-column:span 2;min-height:56px;box-sizing:border-box;padding:6px 14px;border-radius:22px;display:flex;align-items:center;gap:14px;text-decoration:none;{t["tile"]}">'
                  f'{self.icon("player", "#FFFFFF")}<span style="flex:1">{self.text(L("Anime", "アニメ"), 14, 700)}</span>{self.icon("chev", t["muted"], 20)}</a>')
        body = (f'<div style="padding:40px 12px 0"><div style="padding:0 4px 10px">{self.title(L("More", "その他"), 40)}</div>'
                f'<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:6px">{g}</div></div>')
        return self.phone(body, nav=4)

    def settings(self):
        t = self.t

        def row(icon, name, target='', switch=None, value=''):
            right = self.switch(switch) if switch is not None else value + self.icon('chev', t['muted'], 18)
            return (f'<a href="{self.href(target)}" style="min-height:48px;box-sizing:border-box;padding:4px 14px;display:flex;align-items:center;gap:14px;text-decoration:none">'
                    f'{self.icon(icon, "#FFFFFF", 20)}<span style="flex:1;min-width:0">{self.text(name, 14, 700)}</span>{right}</a>')

        def swatch(dot):
            on = (self.name == 'Dot') == dot
            bg, a, c = ('#000000', '#FFFFFF', '#FF2D2D') if dot else ('#1C2B4A', '#5A657C', '#E9B44C')
            return (f'<span style="flex:none;width:38px;height:26px;box-sizing:border-box;border-radius:9px;border:2px solid {t["accent"] if on else t["line"]};background:{bg};display:flex;align-items:center;justify-content:center;gap:3px">'
                    f'<span style="width:14px;height:6px;border-radius:3px;background:{a}"></span><span style="width:6px;height:6px;border-radius:3px;background:{c}"></span></span>')
        themes = f'<span role="img" aria-label="Theme: {self.name}" style="flex:none;display:flex;gap:6px">{swatch(False)}{swatch(True)}</span>'

        def group(rows):
            return f'<div style="margin-bottom:8px;border-radius:22px;padding:2px 0;{t["tile"]}">{"".join(rows)}</div>'
        find = f'<a href="#" aria-label="Search settings" style="flex:none;width:48px;height:48px;border-radius:24px;display:flex;align-items:center;justify-content:center;box-sizing:border-box;{t["circle"]}">{self.icon("search", "#FFFFFF", 20)}</a>'
        body = (
            self.header('Settings', 'Main', find) + '<div style="padding:0 12px">'
            + group([row('pages', 'Reader', 'SettingsReader'), row('phones', 'Listen'), row('player', 'Player'), row('lang', 'Translation')])
            + group([row('book', 'Library'), row('down', 'Downloads', 'SettingsDownloads'), row('check', 'Tracking'), row('compass', 'Browse')])
            + group([row('palette', 'Appearance', value=themes), row('player', 'Anime (beta)', switch=True), row('store', 'Data and storage'), row('lock', 'Security and privacy'),
                     row('code', 'Advanced'), row('info', 'About')])
            + '</div>')
        return self.phone(body, None if self.w == 600 else SETTINGS_H)

    def scroll(self, body, whole):
        box = '' if whole else f'height:{self.h - 92}px;overflow-y:auto;'
        return f'<div style="{box}padding:0 12px 24px;box-sizing:border-box">{body}</div>'

    def reader(self, whole=0):
        return self.phone(self.header('Reader', 'Settings') + self.scroll(self.reader_page(), whole), whole)

    def reader_page(self):
        common_n = (self.sect('Text') + self.rows([('Font size', '18'), ('Font', 'Literata'), ('Line spacing', '1.6'), ('Page colour', 'Book')])
                    + self.sect('While reading') + self.rows([('Turn pages like a book', False), ('Volume keys scroll', True), ('Tap to scroll', True), ('Keep screen on', True)]))
        common_m = (self.sect('Pages') + self.rows([('Reading mode', 'Long strip'), ('Background', 'Black'), ('Tap zones', 'Default'), ('Crop borders', False)])
                    + self.sect('While reading') + self.rows([('Show page number', True), ('Volume keys turn pages', True), ('Fullscreen', True), ('Keep screen on', True)]))
        adv_n = self.rows([('Status bar', 'Off'), ('Margins', '16'), ('Paragraph spacing', '1.0'), ('Auto-scroll', False), ('Mark as read at', '95%'), ('Hide chapter title', False), ('Use the source’s styles', False)])
        adv_m = self.rows([('Zoom start', 'Automatic'), ('Split wide pages', False), ('Rotate wide pages', False), ('Skip read chapters', False), ('Flash on page change', False)])
        return (self.segments('tab', [('novels', 'Novels'), ('manga', 'Manga')], 'novels')
                + self.when('tab', 'novels', common_n + self.fold('more', 'Margins, status bar, page source', adv_n), 'novels')
                + self.when('tab', 'manga', common_m + self.fold('more', 'Zoom, wide pages, e-ink flash', adv_m), 'novels'))

    def downloads(self, whole=0):
        def books():
            return self.sect('Novels and manga') + self.rows([
                ('Only on Wi-Fi', True), ('Download new chapters', False), ('Delete after reading', 'Off'), ('Download while reading', 'Next 2')])
        anime = self.sect('Anime') + self.rows([('Only on Wi-Fi', True), ('Download new episodes', False), ('Delete after watching', False), ('Download while watching', 'Off')])
        body = (self.segments('tab', [('novels', 'Novels'), ('manga', 'Manga'), ('anime', 'Anime')], 'novels')
                + self.when('tab', 'novels', books() + self.sect('Novels') + self.rows([('Save pictures', True), ('Books at once', '2')])
                            + self.fold('more', 'Waiting times, compression, picture size', self.rows([('Wait between requests', '1 s'), ('Picture quality', '80%'), ('Compression', 'Normal')])), 'novels')
                + self.when('tab', 'manga', books() + self.sect('Manga') + self.rows([('Save as CBZ', True), ('Split tall images', True)])
                            + self.fold('more', 'Sources and pages at once, categories', self.rows([('Sources at once', '5'), ('Pages at once', '5'), ('Leave out categories', 'None')])), 'novels')
                + self.when('tab', 'anime', anime, 'novels'))
        return self.phone(self.header('Downloads', 'Settings') + self.scroll(body, whole), whole)

    def media(self, search=True):
        t = self.t
        seg = (f'<div style="display:flex;padding:3px;border-radius:27px;box-sizing:border-box;{t["nav"]}">'
               f'<button type="button" aria-pressed="true" style="height:42px;padding:0 18px;border:0;border-radius:21px;background:#FFFFFF;color:{t["selink"]};font-family:inherit;font-size:12px;font-weight:700;cursor:pointer;{t["up"]}">Read</button>'
               f'<button type="button" aria-pressed="false" style="height:42px;padding:0 18px;border:0;border-radius:23px;background:transparent;color:{t["muted"]};font-family:inherit;font-size:13px;font-weight:700;cursor:pointer;{t["up"]}">Watch</button></div>')
        find = (f'<button type="button" aria-label="Search" style="width:48px;height:48px;border-radius:24px;display:flex;align-items:center;justify-content:center;cursor:pointer;{t["circle"]}">'
                f'{self.icon("search", "#FFFFFF", 20)}</button>') if search else ''
        return f'<div style="display:flex;justify-content:space-between;align-items:center;padding:36px 12px 0">{seg}{find}</div>'

    def first(self, step):
        t = self.t
        if step == 0:
            k, head, text = 'Welcome', 'An empty shelf, for now.', 'Tsuzuki comes without sources. Add a source list you trust, or bring in what you already have.'
            icon, big, small, target = 'plus', 'Add a source list', 'Paste its web address', 'AddList'
        else:
            k, head, text = '1 source list added', 'Now pick your sources.', 'Install the sources you want from your list. Then you can search them for a title.'
            icon, big, small, target = 'down', 'Choose sources', 'From the list you added', 'BrowsePick'

        def small_tile(ic, name, sub):
            return (f'<a href="#" style="min-height:92px;box-sizing:border-box;padding:12px 14px;border-radius:22px;display:flex;flex-direction:column;justify-content:space-between;gap:8px;text-decoration:none;{t["tile"]}">'
                    f'{self.icon(ic, "#FFFFFF")}<span>{self.text(name, 14, 700)}{self.text(sub, 11, 500, t["muted"])}</span></a>')
        body = (self.media(False) + '<div style="padding:18px 12px 0"><div style="padding:0 6px;display:flex;flex-direction:column;gap:6px">'
                + self.kicker(k) + self.title(head, 38 if self.w < 340 else 46) + self.text(text, 13, 500, t['muted'], 'line-height:1.55;') + '</div>'
                f'<a href="{self.href(target)}" style="margin-top:14px;min-height:68px;box-sizing:border-box;padding:8px 14px;border-radius:20px;display:flex;align-items:center;gap:14px;text-decoration:none;{t["hero"]}">'
                f'<span style="flex:none;width:48px;height:48px;border-radius:24px;background:{t["disc"]};display:flex;align-items:center;justify-content:center">{self.icon(icon, t["discink"], 24)}</span>'
                f'<span style="min-width:0">{self.text(big, 17, 700, t["heroink"])}{self.text(small, 12, 700, t["herosub"])}</span></a>'
                f'<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:6px;margin-top:6px">{small_tile("up", "Restore a backup", "LNReader, Mihon, Aniyomi")}{small_tile("folder", "Open a file", "EPUB on this device")}</div></div>')
        return self.phone(body, nav=0)

    def add_list(self):
        t = self.t

        def row(ic, name, sub):
            return (f'<button type="button" style="width:100%;min-height:56px;box-sizing:border-box;padding:6px 14px;display:flex;align-items:center;gap:14px;border-radius:20px;font-family:inherit;text-align:left;cursor:pointer;{t["tile"]}">'
                    f'{self.icon(ic, "#FFFFFF")}<span style="flex:1;min-width:0">{self.text(name, 15, 700)}{self.text(sub, 12, 500, t["muted"])}</span>{self.icon("chev", t["muted"], 20)}</button>')
        under = self.first(0)
        inner = under[under.index('>') + 1:under.rindex('</div>')].replace('<h1 ', '<p ').replace('</h1>', '</p>')
        inner = inner.replace('<a href="', '<span data-href="').replace('</a>', '</span>').replace('<button type="button"', '<span').replace('height:42px;padding:0 18px;', 'height:42px;padding:0 18px;display:flex;align-items:center;').replace('</button>', '</span>').replace('<nav aria-label="Main"', '<div').replace('</nav>', '</div>')
        inner = inner.replace(' aria-pressed="true"', '').replace(' aria-pressed="false"', '')
        sheet = (f'<div aria-hidden="true" style="position:absolute;inset:0">{inner}</div><div style="position:absolute;inset:0;background:rgba(0,0,0,.62)"></div>'
                 f'<div role="dialog" aria-label="Add a source list" style="position:absolute;left:0;right:0;bottom:0;box-sizing:border-box;padding:12px 16px 36px;border-radius:28px 28px 0 0;background:{t["sheet"]};border-top:1px solid {t["line"]};display:flex;flex-direction:column;gap:8px">'
                 f'<span aria-hidden="true" style="align-self:center;width:36px;height:4px;border-radius:2px;background:{t["off"]}"></span>'
                 f'<div style="padding:10px 4px 8px">{self.title("What is the list for?", 24)}</div>'
                 + row('book', 'Novels', 'LNReader plugin lists') + row('pages', 'Manga', 'Mihon extension lists') + row('player', 'Anime', 'Aniyomi extension lists')
                 + self.text('Extensions run code on your phone. Only add lists from people you trust.', 12, 500, t['muted'], 'padding:8px 4px 0;line-height:1.5;') + '</div>')
        return self.phone(sheet)

    def up_next(self, count, extra='', columns=1):
        t = self.t
        chapters = list(enumerate(CHAPTERS, 3))[:count]
        rows = ''.join(
            f'<button type="button" style="width:100%;min-height:48px;padding:0 16px;display:flex;align-items:center;gap:12px;background:transparent;border:0;font-family:inherit;text-align:left;cursor:pointer">'
            f'<span style="{t["num"]};width:24px;font-size:18px;color:#FFFFFF">{n}</span><span style="flex:1;min-width:0">{self.text(c, 13, 700, extra="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;")}</span></button>'
            for n, c in chapters)
        if columns > 1:
            rows = f'<div style="display:grid;grid-template-columns:repeat({columns},minmax(0,1fr))">{rows}</div>'
        return (f'<div style="border-radius:20px;padding:2px 0 4px;{t["tile"]}{extra}"><div style="display:flex;justify-content:space-between;align-items:center;padding:0 16px">{self.kicker("Up next")}'
                f'<a href="#" style="min-height:44px;display:flex;align-items:center;color:{t["accent"]};font-size:12px;font-weight:700;text-decoration:none;{t["up"]}">All chapters →</a></div>{rows}</div>')

    def fit(self, start, end=None):
        """How many 48 dp chapter rows fit between `start` and the navigation."""
        return max(1, ((end or self.h - 101) - start - 50) // 48)

    def home(self, few):
        t = self.t
        name, chapter, meta = 'Mother of Learning', '2. Life’s Little Problems', '109 chapters · Royal Road'
        cw, ch = (96, 140) if self.w < 340 else (112, 164)
        pips = ''.join(f'<span style="width:6px;height:6px;border-radius:3px;background:{t["accent"] if i == 0 else t["off"]}"></span>' for i in range(3)) if few else ''
        if few:
            art = (f'<div style="position:relative;width:{cw + 18}px;height:{ch + 8}px;flex:none"><div style="position:absolute;left:16px;top:8px;transform:rotate(5deg)">{self.cover("", cw - 6, ch - 6, 1)}</div>'
                   f'<div style="position:absolute;left:2px;top:4px;transform:rotate(-3deg)">{self.cover(name, cw, ch, 0, size=16)}</div></div>')
        else:
            art = f'<a href="#" aria-label="Open Mother of Learning" style="flex:none;display:block;text-decoration:none">{self.cover(name, cw, ch, 0, size=17)}</a>'
        resume = (f'<button type="button" style="margin-top:auto;width:100%;min-height:52px;box-sizing:border-box;padding:4px 14px 4px 5px;border-radius:26px;display:flex;align-items:center;gap:10px;font-family:inherit;text-align:left;cursor:pointer;{t["hero"]}">'
                  f'<span style="flex:none;width:40px;height:40px;border-radius:20px;background:{t["disc"]};display:flex;align-items:center;justify-content:center">{self.play(t["discink"], 20)}</span>'
                  f'<span style="flex:1;min-width:0;display:flex;flex-direction:column;gap:6px">{self.text("Resume · 1%", 12, 700, t["heroink"])}{self.progress(.01, True)}</span></button>')
        hero = (f'<div style="display:flex;gap:14px;padding:10px 12px 0">{art}<div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:5px">'
                + (f'<div aria-hidden="true" style="display:flex;gap:5px">{pips}</div>' if few else '') + self.title(name, 21 if self.w < 340 else 28)
                + self.text(chapter, 12, 700, t['muted'] if self.name == 'Dot' else '#FFFFFF') + ('' if few else self.text(meta, 11, 500, t['muted'])) + resume + '</div></div>')
        low = ''
        if few:
            low = (f'<button type="button" style="width:100%;height:48px;box-sizing:border-box;padding:0 14px;border-radius:20px;display:flex;align-items:center;gap:12px;font-family:inherit;text-align:left;cursor:pointer;{t["tile"]}">'
                   f'<span style="{t["num"]};font-size:26px;line-height:1;color:{t["accent"]}">12</span><span style="flex:1">{self.text("New chapters", 14, 700)}</span>{self.icon("chev", t["muted"], 18)}</button>')
        low += self.up_next(self.fit(333 if few else 269))
        body = self.media() + hero + f'<div style="display:flex;flex-direction:column;gap:8px;padding:12px 12px 0">{low}</div>'
        return self.phone(body, nav=0)


SETTINGS_H = 812
def opened(draw):
    def run(b):
        b.fold_open = 'yes'
        return draw(b)
    return run


SCREENS = [
    # file, title, height, draw, interactive
    ('Main', 'P2.2 More', H, lambda b: b.more(), False),
    ('MoreAnimeOff', 'P2.2 More while anime is off', H, lambda b: b.more(True), False),
    ('Settings', 'P2.1 Settings (whole page)', SETTINGS_H, lambda b: b.settings(), False),
    ('SettingsReader', 'P2.1 Settings › Reader', H, lambda b: b.reader(), True),
    ('SettingsReaderOpen', 'P2.1 Reader, advanced options open', 1040, opened(lambda b: b.reader(1040)), True),
    ('SettingsDownloads', 'P2.1 Settings › Downloads', H, lambda b: b.downloads(), True),
    ('FirstRun', 'P2.3 First run: no source list', H, lambda b: b.first(0), False),
    ('AddList', 'P2.3 First run: which kind of list', H, lambda b: b.add_list(), False),
    ('FirstRunListAdded', 'P2.3 First run: list added', H, lambda b: b.first(1), False),
    ('HomeOne', 'P2.7 Home with one book', H, lambda b: b.home(False), False),
    ('HomeFew', 'P2.7 Home with a few books', H, lambda b: b.home(True), False),
]
VALUES = {'tab': ['novels', 'manga', 'anime'], 'more': ['no', 'yes']}


def head(title, live):
    support = '<script src="./support.js"></script>\n' if live else ''
    return f'<!doctype html>\n<html lang="en">\n<head>\n<meta charset="utf-8">\n<title>{html.escape(title)}</title>\n{support}'


def file_name(name, theme):
    return name if theme == 'Dot' else ('ColourMore' if name == 'Main' else 'Colour' + name)


STYLE = '<style>\nbody{margin:0}\na{color:#FFFFFF}a:hover{color:#FFFFFF}\n</style>'


def write(path, text):
    with open(path, 'w', encoding='utf8', newline='\n') as f:
        f.write(text)


def write_canvas(path, title, b, body, w, h):
    vals = ''.join(
        f"v['{k}_{v}']=s.{k}==='{v}';v['{k}_not_{v}']=s.{k}!=='{v}';v['set_{k}_{v}']=()=>this.setState({{{k}:'{v}'}});\n"
        for k in b.keys for v in VALUES[k])
    write(path, head(title, True) + (
        f'</head>\n<body>\n<x-dc>\n<helmet>\n<link href="{FONTS}" rel="stylesheet">\n{STYLE}\n</helmet>\n{body}\n</x-dc>\n'
        f'<script type="text/x-dc" data-dc-script data-props=\'{{"$preview":{{"width":{w},"height":{h}}}}}\'>\n'
        f'class Component extends DCLogic {{\nstate={json.dumps(b.keys)};\nrenderVals(){{\nconst s=this.state,v={{}};\n{vals}return v;\n}}\n}}\n</script>\n</body>\n</html>\n'))


def write_static(folder, name, title, body, w, h):
    """The size in the file name (`Name@360x780.html`) tells the screenshot script how large to draw."""
    write(os.path.join(folder, f'{name}@{w}x{h}.html'),
          head(title, False) + f'<link href="{FONTS}" rel="stylesheet">\n{STYLE}\n</head>\n<body>{body}</body>\n</html>\n')


def main(canvas, static):
    from wide import BROWSE, FORMATS, PAGES
    for folder in (canvas, static):
        os.makedirs(folder, exist_ok=True)
        for old in os.listdir(folder):
            if old.endswith('.html'):
                os.remove(os.path.join(folder, old))
    boards, order, notes = {}, [], {}
    groups = [dict(page='phone', fmt='', kind=Board, size=(W, H), screens=SCREENS)] + FORMATS + BROWSE
    top = {}
    for g in groups:
        w = g['size'][0]
        tall = max(s[2] for s in g['screens'])
        targets = {s[0] for o in groups if o['fmt'] == g['fmt'] for s in o['screens']}
        for theme in THEMES:
            y = top.get(g['page'], 0)
            notes[f'{g["page"]}{g["fmt"]}{theme}'] = dict(
                x=0, y=y - 230, text=f'{g.get("name", "Phone 360 × 780")} · {theme}', kind='title1', page=g['page'], maxW=max(1200, len(g['screens']) * (w + 80) - 80))
            for i, (name, title, h, draw, interactive) in enumerate(g['screens']):
                fn = file_name(g['fmt'] + name, theme)

                def board(live, state=None):
                    b = g['kind'](theme, live, state, size=g['size'])
                    b.fmt, b.targets = g['fmt'], targets
                    return b
                b = board(True)
                write_canvas(os.path.join(canvas, fn + '.dc.html'), f'{title}, {theme}', b, draw(b), w, h)
                boards[fn + '.dc.html'] = dict(x=i * (w + 80), y=y, w=w, h=h, title=f'{title} · {theme}', page=g['page'], radius=28,
                                               **({'is_interactive': True} if interactive else {}))
                order.append(fn + '.dc.html')
                write_static(static, fn, title, draw(board(False)), w, h)
                if interactive and not g['fmt']:
                    for tab in ['manga'] + (['anime'] if 'Downloads' in name else []):
                        write_static(static, f'{fn}-{tab}', title, draw(board(False, {'tab': tab})), w, h)
            top[g['page']] = y + tall + 420
    # Fit checks only: other phone sizes and Japanese labels, not part of the canvas.
    for w, h in ((320, 640), (360, 640), (412, 915)):
        for name, _, _, draw, _ in SCREENS + BROWSE[0]['screens']:
            if name in ('Main', 'FirstRun', 'AddList', 'HomeOne', 'HomeFew', 'SettingsReader', 'Settings', 'BrowseA', 'BrowseAMany', 'BrowseB', 'SourcePage', 'SourceDown', 'ManageSources', 'AddSources', 'SourceHealth'):
                write_static(static, f'check-{name}', name, draw(Board('Dot', False, size=(w, h))), w, h)
    write_static(static, 'Main-ja', 'More in Japanese', Board('Dot', False, ja=True).more(), W, H)
    write_static(static, 'MoreAnimeOff-ja', 'More in Japanese, anime off', Board('Dot', False, ja=True).more(True), W, H)
    write(os.path.join(canvas, 'canvas.json'), json.dumps(dict(
        v=3, createdOnFiles=dict(v=1, at='2026-12-24T12:00:00Z'), title='Tsuzuki easier screens: Settings, More, first run, Home and Browse',
        launch=dict(view='canvas', page='phone'), pages=PAGES, boards=boards, order=order, notes=notes, designSystems=[]), ensure_ascii=False, indent=1) + '\n')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
