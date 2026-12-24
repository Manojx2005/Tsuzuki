"""Tablet, foldable and sideways phone layouts for the same screens (owner, 2026-12-24).

The app picks the navigation from the device's smallest width (rail from 700 dp upright, 600 dp sideways; otherwise the
bottom pill) and Home's layout from the width of the content area. These formats cover each pair that really occurs.
"""
from browse import BOTH, PHONE
from make_boards import Board, H, W

RAIL = 96


class Wide(Board):
    rail, side = True, 20

    @property
    def inner(self):
        return self.w - (RAIL if self.rail else 0)

    # ---- frame --------------------------------------------------------------------------------------------------
    def rail_bar(self, active):
        t, dot = self.t, self.name == 'Dot'
        ribbon = ''.join(f'<circle cx="{x}" cy="{y}" r="1.7" fill="{"#FF2D2D" if y == 13 else "#FFFFFF"}"></circle>' for y in (13, 18, 23, 28, 33) for x in (19, 24, 29)
                         if not (y == 33 and x == 24)) if dot else f'<path d="M17 12h14v24l-7-6-7 6z" fill="{t["onacc"]}"></path>'
        logo = (f'<div style="width:48px;height:48px;border-radius:16px;box-sizing:border-box;overflow:hidden;background:{"#000000;border:1px solid #2E2E2E" if dot else t["accent"]}">'
                f'<svg width="48" height="48" viewBox="0 0 48 48" role="img" aria-label="Tsuzuki" style="display:block">{ribbon}</svg></div>')
        items = ''
        icons = {'Home': '<path d="M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z"/>', 'New': '<path d="M6 16v-5a6 6 0 0 1 12 0v5l1.500 2h-15zM10 20.500h4"/>',
                 'More': '<path d="M6 12h.01M12 12h.01M18 12h.01"/>'}
        for i, (name, icon, target) in enumerate([('Home', '', 'HomeOne'), ('Library', 'pages', ''), ('New', '', ''), ('Browse', 'compass', 'BrowseA'), ('More', '', 'Main')]):
            on = i == active
            color = t['onacc'] if on else '#B3B3B3' if dot else t['muted']
            svg = self.icon(icon, color) if icon else (f'<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="{color}" stroke-width="{3 if name == "More" else 1.9}" stroke-linecap="round" '
                                                      f'stroke-linejoin="round" aria-hidden="true">{icons[name]}</svg>')
            items += (f'<a href="{self.href(target)}" style="width:100%;height:56px;display:flex;flex-direction:column;align-items:center;gap:4px;text-decoration:none">'
                      f'<span style="width:56px;height:32px;border-radius:16px;display:flex;align-items:center;justify-content:center;{"background:" + t["accent"] if on else ""}">{svg}</span>'
                      f'<span style="font-size:{10 if dot else 12}px;font-weight:700;color:{"#FFFFFF" if on else color};{t["up"]}{"letter-spacing:1px" if dot else ""}">{name}</span></a>')
        look = 'background:#000000;border-right:1px solid #262626' if dot else f'background:{t["solid"]}'
        return (f'<nav aria-label="Main" style="flex:none;width:{RAIL}px;height:{self.h}px;box-sizing:border-box;padding:32px 0 20px;display:flex;flex-direction:column;align-items:center;gap:10px;{look}">{logo}'
                f'<button type="button" aria-label="Search" style="margin:6px 0 12px;width:56px;height:56px;border-radius:18px;display:flex;align-items:center;justify-content:center;cursor:pointer;'
                f'{"background:#000000;border:1px solid #2E2E2E" if dot else "background:#46536D;border:0"}">{self.icon("search", "#FFFFFF")}</button>{items}'
                f'<a href="{self.href("Settings")}" aria-label="Settings" style="margin-top:auto;width:48px;height:48px;display:flex;align-items:center;justify-content:center">{self.icon("gear", t["muted"])}</a></nav>')

    def frame(self, body, active):
        t = self.t
        if not self.rail:
            return self.phone(body, nav=active)
        return (f'<div style="position:relative;width:{self.w}px;height:{self.h}px;box-sizing:border-box;overflow:hidden;display:flex;color:#FFFFFF;font-family:{t["body"]};{t["page"]}">'
                f'{self.rail_bar(active)}<div style="position:relative;flex:1;min-width:0;height:{self.h}px">{body}</div></div>')

    def switch_row(self, title='', size=46, search=False):
        """Greeting on the left, Read/Watch on the right. Search joins it only where there is no rail."""
        seg = self.media(search)
        seg = seg.replace('padding:36px 12px 0', 'gap:8px;flex:none')
        return f'<div style="display:flex;justify-content:space-between;align-items:center;gap:16px">{self.title(title, size) if title else self.kicker("Thu, 24 Dec · 1 book")}{seg}</div>'

    # ---- Home ---------------------------------------------------------------------------------------------------
    def hero(self, few, height, cw, size, about=False):
        t = self.t
        ch = round(cw * 1.47)
        back = f'<div style="position:absolute;left:{round(cw * .16)}px;top:6px;transform:rotate(5deg)">{self.cover("", cw - 6, ch - 6, 1)}</div>' if few else ''
        front = self.cover('Mother of Learning', cw, ch, 0, size=round(cw / 7))
        art = (f'<div style="position:relative;flex:none;width:{cw + (round(cw * .22) if few else 0)}px;height:{ch}px">{back}<div style="position:relative;{"transform:rotate(-3deg)" if few else ""}">{front}</div></div>')
        pips = ''.join(f'<span style="width:7px;height:7px;border-radius:4px;background:{(t["accent"] if self.name == "Dot" else t["heroink"]) if i == 0 else t["herosub"]};opacity:{1 if i == 0 else .5}"></span>' for i in range(3))
        dots = f'<div aria-hidden="true" style="display:flex;gap:6px">{pips}</div>' if few else ''
        hint = self.text('Tap or swipe to switch' if few else '109 chapters · Royal Road', 13, 500, t['herosub'])
        title = self.title('Mother of Learning', size).replace('color:#FFFFFF', f'color:{t["heroink"]}')
        play = (f'<button type="button" aria-label="Resume" style="flex:none;width:60px;height:60px;border:0;border-radius:30px;background:{t["disc"]};display:flex;align-items:center;justify-content:center;cursor:pointer">{self.play(t["discink"], 26)}</button>')
        return (f'<div style="height:{height}px;box-sizing:border-box;padding:16px 18px;border-radius:24px;display:flex;align-items:center;gap:22px;{t["hero"]}">{art}'
                f'<div style="flex:1;min-width:0;height:100%;max-height:{max(ch, 180)}px;display:flex;flex-direction:column;gap:9px">{dots}{title}'
                f'{self.text("2. Life’s Little Problems", 15, 700, t["heroink"])}{hint}'
                f'<div style="margin-top:auto;display:flex;align-items:center;gap:18px"><div style="flex:1;display:flex;flex-direction:column;gap:9px">{self.text("Resume · 1%", 14, 700, t["heroink"])}{self.progress(.01, True)}</div>{play}</div></div></div>')

    def stat(self, value, name, accent, extra=''):
        t = self.t
        return (f'<button type="button" style="min-height:56px;box-sizing:border-box;padding:4px 16px;border-radius:20px;display:flex;align-items:center;gap:16px;font-family:inherit;text-align:left;cursor:pointer;{t["tile"]};{extra}">'
                f'<span style="{t["num"]};font-size:28px;line-height:1;color:{t["accent"] if accent else "#FFFFFF"}">{value}</span>{self.text(name, 14, 700)}</button>')

    def home(self, few):
        stats = self.stat('12', 'New chapters', True) + self.stat('3', 'Books', False)
        if self.h < 480:  # phone on its side
            row = self.switch_row(search=True).replace('1 book', '3 books' if few else '1 book')
            t = self.t
            resume = (f'<button type="button" style="width:100%;height:74px;box-sizing:border-box;padding:10px 16px 10px 12px;border-radius:24px;display:flex;align-items:center;gap:14px;font-family:inherit;text-align:left;cursor:pointer;{t["hero"]}">'
                      f'<span style="flex:none;width:52px;height:52px;border-radius:26px;background:{t["disc"]};display:flex;align-items:center;justify-content:center">{self.play(t["discink"])}</span>'
                      f'<span style="flex:1;min-width:0;display:flex;flex-direction:column;gap:9px">{self.text("Resume · 1%", 14, 700, t["heroink"])}{self.progress(.01, True)}</span></button>')
            body = (f'<div style="padding:10px 32px 0">{row}<div style="display:flex;gap:24px;padding-top:10px"><div style="flex:1;min-width:0;display:flex;gap:16px">{self.cover("Mother of Learning", 124, 186, 0, size=18)}'
                    f'<div style="min-width:0;display:flex;flex-direction:column;gap:7px">{self.title("Mother of Learning", 28)}{self.text("2. Life’s Little Problems", 13, 700, t["muted"])}{self.text("109 chapters · Royal Road", 12, 500, t["muted"])}</div></div>'
                    f'<div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:8px">{resume}{self.up_next(1)}</div></div></div>')
            return self.frame(body, 0)
        books = '3 books' if few else '1 book'
        when = self.kicker(f'Thu, 24 Dec · {books}')
        tall, cols = self.h > 1000 or self.inner >= 1000, 3 if self.inner >= 1000 else 2
        high, cover, words = (270, 152, 36) if tall else (216, 122, 28)
        body = (f'<div style="padding:{24 if self.rail else 36}px {self.side}px 0;display:flex;flex-direction:column;gap:8px">{self.switch_row("Tonight", 46, not self.rail)}{when}'
                f'{self.hero(few, high, cover, words)}'
                + (f'<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px">{stats}</div>' if few else '')
                + self.up_next(cols * self.fit((122 if self.rail else 134) + high + (64 if few else 0), self.h - 20 if self.rail else None), columns=cols) + '</div>')
        return self.frame(body, 0)

    # ---- More ---------------------------------------------------------------------------------------------------
    def more(self):
        t = self.t
        short = self.h < 480
        four = self.inner - 2 * self.side >= 740
        size = 56 if short else 76

        def tile(icon, name, target='', value='', toggle=False):
            end = self.switch(False) if toggle else f'<span style="{t["num"]};font-size:24px;line-height:1;color:{t["accent"]}">{value}</span>' if value else ''
            tag = 'button type="button" aria-pressed="false"' if toggle else f'a href="{self.href(target)}"'
            span = 'grid-column:span 2;' if toggle and four else ''
            flat = short or (toggle and four)
            inner = (f'{self.icon(icon, "#FFFFFF")}<span style="flex:1;min-width:0">{self.text(name, 13 if short else 14, 700)}</span>{end}' if flat else
                     f'<span style="display:flex;justify-content:space-between;align-items:center;width:100%">{self.icon(icon, "#FFFFFF")}{end}</span>{self.text(name, 15, 700)}')
            way = 'align-items:center;gap:12px' if flat else 'flex-direction:column;justify-content:space-between;gap:8px'
            high = 56 if flat else size
            return (f'<{tag} style="{span}min-height:{high}px;box-sizing:border-box;padding:{6 if flat else 11}px 16px;border-radius:22px;display:flex;{way};font-family:inherit;text-align:left;'
                    f'text-decoration:none;cursor:pointer;{t["tile"]}">{inner}</{tag.split()[0]}>')
        g = ''.join([tile('cloud', 'Downloaded only', toggle=True), tile('eyeoff', 'Incognito mode', toggle=True), tile('gear', 'Settings', 'Settings'), tile('history', 'History'),
                     tile('down', 'Download queue', '', '3'), tile('stats', 'Statistics'), tile('label', 'Categories'), tile('store', 'Data and storage'), tile('help', 'Help'), tile('info', 'About')])
        top = 12 if short else 24 if self.rail else 40
        body = (f'<div style="padding:{top}px {self.side}px 0"><div style="padding:0 4px {6 if short else 10}px">{self.title("More", 30 if short else 48)}</div>'
                f'<div style="display:grid;grid-template-columns:repeat({4 if four else 2},minmax(0,1fr));gap:{8 if short else 10}px">{g}</div></div>')
        return self.frame(body, 4)

    # ---- Settings -----------------------------------------------------------------------------------------------
    def settings(self):
        t = self.t
        if not self.rail:  # upright foldable: one column, kept to a comfortable width
            keep, self.w = self.w, 600
            one = super().settings()
            self.w = keep
            inner = one[one.index('>') + 1:one.rindex('</div>')]
            return self.phone(f'<div style="width:600px;margin:0 auto">{inner}</div>')
        width = max(280, min(360, round(self.inner * .42)))
        groups = [('Read and watch', [('pages', 'Reader'), ('phones', 'Listen'), ('player', 'Player'), ('lang', 'Translation')]),
                  ('Library', [('book', 'Library'), ('down', 'Downloads'), ('check', 'Tracking'), ('compass', 'Browse')]),
                  ('App', [('palette', 'Appearance'), ('player', 'Anime (beta)'), ('store', 'Data and storage'), ('lock', 'Security and privacy'), ('code', 'Advanced'), ('info', 'About')])]
        out = ''
        for name, rows in groups:
            out += '<div style="height:10px"></div>'
            for icon, label in rows:
                on = label == 'Reader'
                ring = f'background:{t["solid"]};border:1.5px solid {t["accent"]}' if on else 'border:1.5px solid transparent'
                end = self.switch(True) if label.startswith('Anime') else ''
                out += (f'<a href="#" style="min-height:48px;box-sizing:border-box;padding:6px 16px;border-radius:18px;display:flex;align-items:center;gap:14px;text-decoration:none;{ring}">'
                        f'{self.icon(icon, "#FFFFFF" if on else t["muted"])}<span style="flex:1;min-width:0">{self.text(label, 14, 700)}</span>{end}</a>')
        pane = 'background:#070707;border-right:1px solid #262626' if self.name == 'Dot' else 'background:#17233C'
        left = (f'<div style="flex:none;width:{width}px;height:{self.h}px;box-sizing:border-box;padding:24px 12px 0;overflow:hidden;{pane}"><div style="padding:0 6px 6px">{self.title("Settings", 38)}</div>{out}</div>')
        right = (f'<div style="flex:1;min-width:0;height:{self.h}px;box-sizing:border-box;overflow-y:auto;padding:24px 20px 20px"><div style="max-width:640px;margin:0 auto">'
                 f'<div style="padding:0 4px 10px">{self.title("Reader", 38)}</div>{self.reader_page()}</div></div>')
        return self.frame(f'<div style="display:flex;height:{self.h}px">{left}{right}</div>', 4)

    # ---- First run ----------------------------------------------------------------------------------------------
    def first(self, step=0):
        t = self.t
        text = self.text('Tsuzuki comes without sources. Add a source list you trust, or bring in what you already have.', 16, 500, t['muted'], 'line-height:1.55;max-width:520px;')

        def small(ic, name, sub):
            return (f'<a href="#" style="min-height:64px;box-sizing:border-box;padding:8px 16px;border-radius:20px;display:flex;align-items:center;gap:14px;text-decoration:none;{t["tile"]}">'
                    f'{self.icon(ic, "#FFFFFF", 24)}<span>{self.text(name, 15, 700)}{self.text(sub, 12, 500, t["muted"])}</span></a>')
        tiles = (f'<a href="{self.href("AddList")}" style="min-height:80px;box-sizing:border-box;padding:12px 18px;border-radius:24px;display:flex;align-items:center;gap:16px;text-decoration:none;{t["hero"]}">'
                 f'<span style="flex:none;width:52px;height:52px;border-radius:26px;background:{t["disc"]};display:flex;align-items:center;justify-content:center">{self.icon("plus", t["discink"], 30)}</span>'
                 f'<span style="min-width:0">{self.text("Add a source list", 19, 700, t["heroink"])}{self.text("Paste its web address", 13, 700, t["herosub"])}</span></a>'
                 f'<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;margin-top:8px">{small("up", "Restore a backup", "LNReader, Mihon, Aniyomi")}{small("folder", "Open a file", "EPUB on this device")}</div>')
        row = f'<div style="display:flex;justify-content:flex-end">{self.media(False).replace("padding:36px 12px 0", "flex:none")}</div>'
        words = f'<div style="display:flex;flex-direction:column;gap:14px">{self.kicker("Welcome")}{self.title("An empty shelf, for now.", 58)}{text}</div>'
        top = 32 if self.rail else 40
        if self.inner >= 1000:
            body = (f'<div style="height:{self.h}px;box-sizing:border-box;padding:{top}px 36px;display:flex;flex-direction:column">{row}<div style="flex:1;display:flex;align-items:center;gap:48px;padding-bottom:60px">'
                    f'<div style="flex:1;min-width:0">{words}</div><div style="flex:1;min-width:0">{tiles}</div></div></div>')
        else:
            body = f'<div style="padding:{top}px {self.side}px 0">{row}<div style="padding:24px 0 18px">{words}</div>{tiles}</div>'
        return self.frame(body, 0)

    def add_list(self):
        t = self.t
        under = self.first()
        for a, b in (('<h1 ', '<p '), ('</h1>', '</p>'), ('<a href=', '<span data-href='), ('</a>', '</span>'), ('<button type="button"', '<span'), ('</button>', '</span>'),
                     ('<nav aria-label="Main"', '<div'), ('</nav>', '</div>'), (' aria-pressed="true"', ''), (' aria-pressed="false"', ''), (' aria-label="Search"', ''), (' aria-label="Settings"', ''),
                     ('height:42px;padding:0 18px;', 'height:42px;padding:0 18px;display:flex;align-items:center;')):
            under = under.replace(a, b)

        def row(ic, name, sub):
            return (f'<button type="button" style="width:100%;min-height:56px;box-sizing:border-box;padding:6px 14px;display:flex;align-items:center;gap:14px;border-radius:20px;font-family:inherit;text-align:left;cursor:pointer;{t["tile"]}">'
                    f'{self.icon(ic, "#FFFFFF")}<span style="flex:1;min-width:0">{self.text(name, 15, 700)}{self.text(sub, 12, 500, t["muted"])}</span>{self.icon("chev", t["muted"], 20)}</button>')
        dialog = (f'<div role="dialog" aria-label="Add a source list" style="width:460px;box-sizing:border-box;padding:24px;border-radius:28px;background:{t["sheet"]};border:1px solid {t["line"]};display:flex;flex-direction:column;gap:8px">'
                  f'<div style="padding:0 4px 8px">{self.title("What is the list for?", 26)}</div>' + row('book', 'Novels', 'LNReader plugin lists') + row('pages', 'Manga', 'Mihon extension lists') + row('player', 'Anime', 'Aniyomi extension lists')
                  + self.text('Extensions run code on your device. Only add lists from people you trust.', 12, 500, t['muted'], 'padding:8px 4px 0;line-height:1.5;') + '</div>')
        return (f'<div style="position:relative;width:{self.w}px;height:{self.h}px;overflow:hidden;color:#FFFFFF;font-family:{t["body"]}"><div aria-hidden="true">{under}</div>'
                f'<div style="position:absolute;inset:0;background:rgba(0,0,0,.62);display:flex;align-items:center;justify-content:center">{dialog}</div></div>')


class Pill(Wide):
    rail = False


class Sideways(Pill):
    side, inset = 16, 16


def screens(size, names, opened=False):
    h = size[1]

    def settings(b):
        b.fold_open = 'yes' if opened else 'no'
        return b.settings()
    known = {
        'HomeOne': ('P2.7 Home with one book', lambda b: b.home(False), False), 'HomeFew': ('P2.7 Home with a few books', lambda b: b.home(True), False),
        'Main': ('P2.2 More', lambda b: b.more(), False), 'Settings': ('P2.1 Settings and Reader', settings, True),
        'FirstRun': ('P2.3 First run', lambda b: b.first(), False), 'AddList': ('P2.3 Which kind of list', lambda b: b.add_list(), False),
    }
    return [(n, known[n][0], h, known[n][1], known[n][2]) for n in names]


def layout(page, fmt, name, kind, size, names, opened=False):
    return dict(page=page, fmt=fmt, name=f'{name} {size[0]} × {size[1]}', kind=kind, size=size, screens=screens(size, names, opened))


ALL = ['HomeOne', 'HomeFew', 'Main', 'Settings', 'FirstRun', 'AddList']
PAGES = [dict(id='browse', name='Browse and sources'), dict(id='phone', name='Phone'), dict(id='tablet', name='Tablet'), dict(id='foldable', name='Foldable'), dict(id='sideways', name='Phone on its side')]
FORMATS = [
    layout('tablet', 'TabletUpright', 'Tablet upright', Wide, (753, 1205), ALL, True),
    layout('tablet', 'TabletSideways', 'Tablet on its side', Wide, (1205, 753), ALL),
    layout('foldable', 'FoldUpright', 'Foldable open, upright', Pill, (673, 841), ['HomeOne', 'HomeFew', 'Main', 'Settings', 'FirstRun']),
    layout('foldable', 'FoldSideways', 'Foldable open, on its side', Wide, (841, 673), ['HomeOne', 'HomeFew', 'Main', 'Settings', 'FirstRun']),
    layout('sideways', 'PhoneSideways', 'Phone on its side', Sideways, (780, 360), ['HomeOne', 'Main']),
]


def browse(fmt, name, kind, size, names):
    return dict(page='browse', fmt=fmt, name=f'{name} {size[0]} × {size[1]}', kind=kind, size=size, screens=[(n, t, size[1], d, False) for n, t, d in names])


BROWSE = [
    browse('', 'Browse and sources, phone', Board, (W, H), PHONE),
    browse('TabletUpright', 'Browse, tablet upright', Wide, (753, 1205), BOTH),
    browse('TabletSideways', 'Browse, tablet on its side', Wide, (1205, 753), BOTH),
    browse('FoldUpright', 'Browse, foldable open, upright', Pill, (673, 841), BOTH),
    browse('FoldSideways', 'Browse, foldable open, on its side', Wide, (841, 673), BOTH),
    browse('PhoneSideways', 'Browse, phone on its side', Sideways, (780, 360), BOTH),
]
