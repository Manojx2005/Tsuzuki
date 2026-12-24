"""Browse, the page inside a source, Manage sources and Source health (owner, 2026-12-24).

Two versions of Browse to choose from: A lists your sources, B shows the books of one source at a time.
Sizes: one 48 dp control row, 48 dp list rows, a state only when something is wrong. Every list is drawn long as well.
Books other than Mother of Learning are made up, and so are the sources in the long lists, the states and the numbers.
"""
import html

BOOKS = [('Mother of Learning', 0, '#3A4F86', '#E9B44C'), ('Paper Lanterns', 4, '#6B4E3A', '#F0C9A0'), ('The Quiet Gate', 2, '#2F5A5A', '#A9D6C8'),
         ('Salt Road', 1, '#5A3A56', '#E3B7D6'), ('Winter Archive', 3, '#2B4A3A', '#BFE0B0'), ('Nine Bells', 5, '#7A4430', '#F3D2A8'),
         ('Harbour Lights', 0, '#4A4A6B', '#D5D2F2'), ('Clay Kingdom', 6, '#4F5A2E', '#E0E3A6'), ('Low Tide', 2, '#36506B', '#BBD9F0'),
         ('Ember Post', 4, '#6B2F2F', '#F2B9A5'), ('Moss Letters', 3, '#3B5340', '#CFE3B4'), ('Glass Orchard', 1, '#59466B', '#E4CDF2')]
FEW = [('Royal Road', 'ok'), ('Scribble Hub', 'slow'), ('AllNovelFull', 'down')]
ODD = {'Blue Lantern': 'down', 'Fern Hollow': 'down', 'Cinder Tales': 'slow'}
LONG = [(n, ODD.get(n, 'ok')) for n in (
    'Amber Shelf, Ashen Pages, Blue Lantern, Briar Novels, Cedar Reads, Cinder Tales, Copper Quill, Dawn Library, Drift Stories, '
    'Dusk Pages, Elm and Ink, Ever Tales, Fern Hollow, Frost Novels, Garnet Moon, Gilded Page, Harvest Ink, Hazel Script, '
    'Iron Lark, Ivory Gate, Jade River, Juniper Row, Kestrel Books, Lamplight, Lotus Shelf, Maple Verse, Mistral Reads, '
    'Night Ferry, Northwind, Oak and Star, Opal Stories, Pine Archive, Quiet Harbor, Raven Script, River Tales, Sage Library, '
    'Silver Fern, Stone Bridge, Tidal Reads, Umber Hall, Velvet Ink, Westward, Willow Lane, Yarrow Tales, Zephyr Novels'
).split(', ')]
NEW = ['Acorn Press', 'Alder Pages', 'Birch Reads', 'Bright Harbor', 'Canyon Tales', 'Cobalt Shelf', 'Daybreak Books', 'Ember Library', 'Foxglove', 'Glass Tower', 'Heron Stories', 'Indigo Page', 'Jasper Lane', 'Kite and Key', 'Linden Books', 'Moonlit Shelf']
STATE = {'ok': 'Working', 'slow': 'Slow', 'down': 'Not answering', 'none': 'Not used yet', 'local': 'EPUB and folders'}


def bad(b):
    return '#FF2D2D' if b.name == 'Dot' else '#FF9C8F'


def tint(b):
    return 'background:#1C0907;border:1px solid #5A1F1A' if b.name == 'Dot' else 'background:#46344A;border:1px solid #7A5160'


def dot(b, state, size=10):
    """A status mark that also differs in shape, so it never depends on colour alone."""
    ok, slow = ('#FFFFFF', '#B0B0B0') if b.name == 'Dot' else ('#8EDFB5', '#E9B44C')
    c = {'ok': ok, 'slow': slow, 'down': bad(b), 'none': b.t['muted']}[state]
    body = {'ok': f'<circle cx="6" cy="6" r="5.5" fill="{c}"/>',
            'slow': f'<circle cx="6" cy="6" r="4.6" fill="none" stroke="{c}" stroke-width="1.8"/><path d="M6 1.4a4.6 4.6 0 0 0 0 9.2z" fill="{c}"/>',
            'down': f'<path d="M2 2l8 8M10 2l-8 8" stroke="{c}" stroke-width="2.6" stroke-linecap="round"/>',
            'none': f'<path d="M3 6h6" stroke="{c}" stroke-width="2" stroke-linecap="round"/>'}[state]
    return f'<svg width="{size}" height="{size}" viewBox="0 0 12 12" aria-hidden="true" style="flex:none">{body}</svg>'


def status(b, state, more='', size=12):
    color = bad(b) if state == 'down' else b.t['muted']
    mark = dot(b, state) if state != 'local' else ''
    return (f'<span style="display:flex;align-items:center;gap:7px;min-width:0">{mark}'
            f'{b.text(STATE[state] + more, size, 700 if state == "down" else 500, color)}</span>')


def mark(b, letter, size=28, name=''):
    """Outlined in Dot; in Colour each source keeps its own colour."""
    inner = b.icon('folder', '#FFFFFF', round(size * .56)) if letter == '/' else html.escape(letter)
    own = ['#8A4433', '#35579A', '#3F7049', '#6A467F', '#555B69', '#86343B', '#2F6B78', '#7D5F2B'][sum(map(ord, name or letter)) % 8]
    look = 'background:#000000;border:1px solid #333333' if b.name == 'Dot' else f'background:{"#46536D" if letter == "/" else own}'
    return (f'<span aria-hidden="true" style="flex:none;width:{size}px;height:{size}px;border-radius:{round(size * .3)}px;box-sizing:border-box;{look};'
            f'display:flex;align-items:center;justify-content:center;font-size:{round(size * .46)}px;font-weight:700;color:#FFFFFF">{inner}</span>')


def round_button(b, icon, label, target='', size=48, svg=None):
    return (f'<a href="{b.href(target)}" aria-label="{label}" style="flex:none;width:{size}px;height:{size}px;border-radius:{size // 2}px;box-sizing:border-box;display:flex;align-items:center;'
            f'justify-content:center;{b.t["circle"]}">{svg or b.icon(icon, "#FFFFFF", 20)}</a>')


SLIDERS = ('<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#FFFFFF" stroke-width="1.9" stroke-linecap="round" aria-hidden="true">'
           '<path d="M4 7h9M19 7h1M4 17h1M11 17h9"/><circle cx="16" cy="7" r="2.6"/><circle cx="8" cy="17" r="2.6"/></svg>')
DOTS = '<svg width="20" height="20" viewBox="0 0 24 24" fill="#FFFFFF" aria-hidden="true"><circle cx="12" cy="5" r="1.9"/><circle cx="12" cy="12" r="1.9"/><circle cx="12" cy="19" r="1.9"/></svg>'


def pills(b, names, on=0, grow=False):
    out = ''
    for i, n in enumerate(names):
        look = f'background:#FFFFFF;color:{b.t["selink"]}' if i == on else f'color:{b.t["muted"]}'
        out += (f'<button type="button" aria-pressed="{str(i == on).lower()}" style="{"flex:1;min-width:0;" if grow else ""}height:42px;padding:0 {2 if grow else 16}px;border:0;border-radius:21px;background:transparent;font-family:inherit;'
                f'font-size:12px;font-weight:700;cursor:pointer;{b.t["up"]}{look}">{n}</button>')
    return f'<div style="{"flex:1;min-width:0;" if grow else "flex:none;"}height:48px;display:flex;padding:3px;border-radius:24px;box-sizing:border-box;{b.t["nav"]}">{out}</div>'


def field(b, hint):
    return (f'<button type="button" style="width:100%;height:48px;box-sizing:border-box;padding:0 16px;border-radius:24px;display:flex;align-items:center;gap:10px;font-family:inherit;text-align:left;cursor:pointer;{b.t["tile"]}">'
            f'{b.icon("search", b.t["muted"], 20)}{b.text(hint, 13, 500, b.t["muted"], "white-space:nowrap;overflow:hidden;text-overflow:ellipsis;")}</button>')


def rail(b):
    return getattr(b, 'rail', False)


def short(b):
    return b.h < 480


def side(b):
    return getattr(b, 'side', 12)


def top_row(b, down=0):
    """The only fixed row, like Home's: what you browse, search, and one button for everything about managing sources."""
    sources = round_button(b, '', f'Manage sources, {down} not answering' if down else 'Manage sources', 'ManageSources', 48, SLIDERS)
    if down:  # only where the strip with all sources isn't on the page
        sources = (f'<span style="position:relative;flex:none">{sources}<span aria-hidden="true" style="position:absolute;right:-2px;top:-3px;min-width:18px;height:18px;border-radius:9px;background:{b.t["accent"]};color:{b.t["onacc"]};'
                   f'font-size:11px;font-weight:700;line-height:18px;text-align:center;pointer-events:none">{down}</span></span>')
    name = '<h1 style="position:absolute;width:1px;height:1px;overflow:hidden">Browse</h1>'
    media = ['Novels', 'Manga', 'Anime']
    if b.w < 480 or getattr(b, 'narrow', False):
        return f'{name}<div style="display:flex;gap:6px;align-items:center">{pills(b, media, grow=True)}{round_button(b, "search", "Search", "BrowseSearch", 48)}{sources}</div>'
    return f'{name}<div style="display:flex;gap:10px;align-items:center">{pills(b, media)}<div style="flex:1;min-width:0">{field(b, "Search titles or sources")}</div>{sources}</div>'


def strip(b, total, down, states):
    """One tile for the state of every source (the first Home board's "Sources" strip). Never more dots than fit: with many
    sources a dot stands for several and shows the worst of them."""
    dots = ''.join(dot(b, x, 9) for x in states)
    spread = 'justify-content:space-between' if len(states) > 8 else 'gap:9px'
    return (f'<a href="{b.href("SourceHealth")}" aria-label="{total} sources, {down} not answering" style="min-height:48px;box-sizing:border-box;padding:0 14px;border-radius:22px;display:flex;align-items:center;gap:14px;text-decoration:none;{b.t["tile"]}">'
            f'{b.text(f"{total} sources", 11, 700, b.t["muted"], b.t["label"] + "flex:none;")}<span aria-hidden="true" style="flex:1;min-width:0;display:flex;align-items:center;{spread}">{dots}</span>'
            f'{b.text(f"{down} down", 12, 700, bad(b), "flex:none;")}</a>')


def spread(n):
    out = ['ok'] * n
    for at, st in ((.12, 'down'), (.3, 'slow'), (.46, 'down'), (.62, 'slow'), (.84, 'down')):
        out[int(at * n)] = st
    return out


def source_tile(b, name, state, target='', selected=False, tight=False):
    """A pinned source: 56 dp, two or four beside each other."""
    note = status(b, state, size=10).replace('gap:7px', 'gap:5px').replace('Not answering', 'Down') if state in ('slow', 'down') else ''
    ring = f'border:1.5px solid {b.t["accent"]}' if selected else ''
    return (f'<a href="{b.href(target)}" style="min-width:0;min-height:56px;box-sizing:border-box;padding:4px 10px;border-radius:22px;display:flex;align-items:center;gap:{8 if tight else 10}px;text-decoration:none;{b.t["tile"]};{ring}">'
            f'{mark(b, "/" if state == "local" else name[0], 28 if tight else 34, name)}<span style="flex:1;min-width:0">{b.text(name, 12 if b.w < 340 else 13, 700, extra="line-height:1.2;" + ("white-space:nowrap;overflow:hidden;text-overflow:ellipsis;" if note else "display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;"))}{note}</span></a>')


def source_row(b, name, state='ok', target='', selected=False, end=None, sub=''):
    """48 dp. The state shows only when the source is slow or down."""
    ring = f'border:1.5px solid {b.t["accent"]};border-radius:18px;' if selected else 'border:1.5px solid transparent;'
    note = status(b, state, size=11).replace('gap:7px;min-width:0', 'gap:6px;flex:none') if state in ('slow', 'down') and end is None else end or ''
    label = b.text(name, 14, 700, extra='white-space:nowrap;overflow:hidden;text-overflow:ellipsis;')
    return (f'<a href="{b.href(target)}" style="min-width:0;min-height:48px;box-sizing:border-box;padding:2px 12px;display:flex;align-items:center;gap:12px;text-decoration:none;{ring}">'
            f'{mark(b, "/" if state == "local" else name[0], 28, name)}<span style="flex:1;min-width:0">{label}{b.text(sub, 11, 500, b.t["muted"]) if sub else ""}</span>{note}</a>')


def columns(b, rows, n):
    inner = ''.join(rows)
    if n > 1:
        inner = f'<div style="display:grid;grid-template-columns:repeat({n},minmax(0,1fr));column-gap:12px">{inner}</div>'
    return f'<div style="border-radius:22px;padding:2px 0;{b.t["tile"]}">{inner}</div>'


def group(b, rows, extra=''):
    return f'<div style="border-radius:22px;padding:2px 0;{b.t["tile"]};{extra}">{rows}</div>'


def label(b, s, end=''):
    return f'<div style="display:flex;justify-content:space-between;align-items:center;padding:8px 8px 6px">{b.text(s, 11, 700, b.t["muted"], b.t["label"])}{end}</div>'


def thumb(b, top=150):
    """The list's fast scroller."""
    return f'<span aria-hidden="true" style="position:absolute;right:3px;top:{top}px;width:5px;height:56px;border-radius:3px;background:{b.t["muted"]}"></span>'


def book(b, i, w, badge=False):
    """The title is on the cover (today's compact grid), so no line is spent under it."""
    title, art, c1, c2 = BOOKS[i % len(BOOKS)]
    pic = b.cover(title, w, round(w * 1.45), art, size=max(13, round(w / 7)), colours=(c1, c2))
    tag = (f'<span role="img" aria-label="In library" style="position:absolute;left:8px;top:6px;width:20px;height:20px;border-radius:10px;background:{b.t["accent"]};display:flex;align-items:center;justify-content:center">'
           f'{b.icon("check", b.t["onacc"], 14)}</span>') if badge else ''
    return f'<a href="#" style="position:relative;flex:none;width:{w}px;text-decoration:none">{pic}{tag}</a>'


def books(b, width, cols):
    w = (width - (cols - 1) * 8) // cols
    count = cols * (int(b.h / (w * 1.45)) + 1)
    return f'<div style="display:flex;flex-wrap:wrap;gap:8px">{"".join(book(b, i, w, i == 0) for i in range(count))}</div>'


def page(b, inner, gap=8):
    top = 10 if short(b) else 24 if rail(b) else 36
    body = f'<div style="padding:{top}px {side(b)}px 0;display:flex;flex-direction:column;gap:{gap}px">{inner}</div>'
    return b.frame(body, 3) if hasattr(b, 'frame') else b.phone(body, nav=3)


def pane_page(b, left):
    """Tablet on its side: the list on the left, the chosen source on the right (as today, from 900 dp)."""
    look = 'background:#070707;border-left:1px solid #262626' if b.name == 'Dot' else 'background:#17233C'
    wide = b.inner - 360
    body = (f'<div style="display:flex;height:{b.h}px"><div style="position:relative;flex:none;width:360px;box-sizing:border-box;padding:24px 14px 0;overflow:hidden">{left}{thumb(b, 330)}</div>'
            f'<div style="flex:1;min-width:0;box-sizing:border-box;overflow:hidden;padding:24px 20px 0;{look}">{source_body(b, wide - 41, 6, back=False)}</div></div>')
    return b.frame(body, 3)


def tiles(b, cols, selected=''):
    pinned = ''.join(source_tile(b, name, st, 'SourceDown' if st == 'down' else 'SourcePage', name == selected, cols == 4 or b.w < 340) for name, st in FEW + [('On this device', 'local')])
    return f'<div style="display:grid;grid-template-columns:repeat({cols},minmax(0,1fr));gap:6px">{pinned}</div>'


def many_list(b, n=1, selected=''):
    rest = [source_row(b, name, st) for name, st in LONG]
    fits = 40 if n > 1 else 16 if b.w >= 340 else 10
    return tiles(b, 4 if n > 1 else 2, selected) + strip(b, 48, 3, spread(fits)) + columns(b, rest, n)


def browse_a(b):
    if hasattr(b, 'inner'):
        return browse_many(b)
    more = (f'<a href="{b.href("AddSources")}" style="min-height:56px;box-sizing:border-box;padding:4px 10px;border-radius:22px;display:flex;align-items:center;gap:12px;text-decoration:none;{b.t["hero"]}">'
            f'<span style="flex:none;width:38px;height:38px;border-radius:19px;background:{b.t["disc"]};display:flex;align-items:center;justify-content:center">{b.icon("plus", b.t["discink"], 20)}</span>{b.text("Add sources", 14, 700, b.t["heroink"])}</a>')
    return page(b, top_row(b) + tiles(b, 2) + strip(b, 3, 1, ['ok', 'slow', 'down']) + more)


def browse_many(b):
    if rail(b) and b.inner >= 1000:
        b.narrow = True
        return pane_page(b, f'<div style="display:flex;flex-direction:column;gap:8px">{top_row(b)}{many_list(b, 1, "Royal Road")}</div>')
    return page(b, f'{top_row(b)}{many_list(b, 2 if b.w >= 600 else 1)}{thumb(b, 330 if b.w < 600 else 260)}')


def chip(b, inner, on=False, target='', text=''):
    look = f'background:{b.t["accent"]};color:{b.t["onacc"]};border:1px solid {b.t["accent"]}' if on else f'color:#FFFFFF;{b.t["tile"]}'
    return (f'<a href="{b.href(target)}"{f" aria-label={chr(34)}{text}{chr(34)}" if text else ""} style="flex:none;height:44px;box-sizing:border-box;padding:0 14px;border-radius:22px;display:flex;align-items:center;gap:8px;'
            f'font-size:12px;font-weight:700;text-decoration:none;white-space:nowrap;{b.t["up"]}{look}">{inner}</a>')


def browse_b(b):
    names = FEW + LONG[:2 if b.w < 480 else 7 if b.w < 1000 else 9]
    strip = ''.join(chip(b, (dot(b, st) if st != 'ok' else '') + name, i == 0, 'SourceDown' if st == 'down' else 'SourcePage' if i == 0 else '') for i, (name, st) in enumerate(names))
    row = (f'<div style="display:flex;gap:6px;align-items:center">{chip(b, "All 48", False, "BrowseAMany", "All 48 sources")}<div style="flex:1;min-width:0;display:flex;gap:6px;overflow:hidden">{strip}</div>'
           f'{round_button(b, "", "Popular, latest and filters", "", 44, FILTER)}</div>')
    width = (b.inner if hasattr(b, 'inner') else b.w) - 2 * side(b)
    return page(b, top_row(b, 3) + row + books(b, width, width // 96 if short(b) else 3 if width < 480 else max(5, width // 128)))


def search(b):
    """Typing finds your sources by name first; one tap asks the sites."""
    box = (f'<div style="display:flex;gap:6px;align-items:center">{round_button(b, "back", "Back", "BrowseA", 48)}<div role="search" style="flex:1;min-width:0;height:48px;box-sizing:border-box;padding:0 16px;border-radius:24px;display:flex;align-items:center;{b.t["tile"]};border-color:{b.t["accent"]}">'
           f'{b.text("lantern", 15, 500, upper=False)}<span aria-hidden="true" style="width:2px;height:20px;margin-left:2px;background:{b.t["accent"]}"></span></div></div>')
    ask = ''.join(f'<a href="#" style="min-height:48px;box-sizing:border-box;padding:4px 14px;display:flex;align-items:center;gap:14px;text-decoration:none">{b.icon("search", b.t["accent"], 20)}{b.text(t, 14, 700)}</a>'
                  for t in ('Search 3 pinned sources', 'Search all 48 sources'))
    return plain(b, box + '<div style="height:8px"></div>' + group(b, ask) + label(b, 'Your sources') + group(b, source_row(b, 'Blue Lantern', 'down')))


FILTER = ('<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#FFFFFF" stroke-width="1.9" stroke-linecap="round" aria-hidden="true"><path d="M4 7h16M7 12h10M10 17h4"/></svg>')


def source_head(b, name, state, back=True):
    lead = round_button(b, 'back', 'Back', 'BrowseA', 48) if back else ''
    note = status(b, state, size=11) if state in ('slow', 'down') else ''
    wide = (b.inner - 440) if hasattr(b, 'inner') else b.w - 24
    size = b.fit_title(name, wide - 72 - 54 * (2 if state != 'down' else 1), 40 if wide > 400 else 32)
    return (f'<div style="display:flex;align-items:center;gap:6px">{lead}<div style="flex:1;min-width:0;padding:0 6px">{b.title(name, size)}{note}</div>'
            f'{round_button(b, "search", "Search " + name, "", 48) if state != "down" else ""}{round_button(b, "", "More", "SourceMenu", 48, DOTS)}</div>')


def source_body(b, width, cols, back=True):
    return (source_head(b, 'Royal Road', 'ok', back)
            + f'<div style="display:flex;gap:6px;align-items:center;padding:6px 0 8px">{pills(b, ["Popular", "Latest"], grow=True)}{round_button(b, "", "Filters", "", 48, FILTER)}</div>'
            + books(b, width, cols))


def plain(b, inner):
    return b.phone(f'<div style="padding:36px {side(b)}px 0">{inner}</div>')


def source_page(b):
    return plain(b, source_body(b, b.w - 2 * side(b), 3))


def source_menu(b):
    under = source_page(b)
    under = under[under.index('>') + 1:under.rindex('</div>')]
    for a, z in (('<h1 ', '<p '), ('</h1>', '</p>'), ('<a href=', '<span data-href='), ('</a>', '</span>'), ('<button type="button"', '<span'), ('</button>', '</span>'), ('aria-label=', 'data-label='),
                 ('height:42px;padding:0 2px;', 'height:42px;padding:0 2px;box-sizing:border-box;display:flex;align-items:center;justify-content:center;')):
        under = under.replace(a, z)
    rows = ''.join(f'<button type="button" style="width:100%;min-height:48px;padding:0 16px;display:flex;align-items:center;gap:16px;background:transparent;border:0;font-family:inherit;text-align:left;cursor:pointer">'
                   f'{b.icon(i, "#FFFFFF")}<span style="flex:1">{b.text(n, 14, 700)}</span>{b.text(v, 13, 700, b.t["accent"]) if v else ""}</button>'
                   for i, n, v in (('check', 'Select books', ''), ('stats', 'View', 'Grid'), ('lang', 'Translate titles', ''), ('compass', 'Open website', ''), ('gear', 'Source settings', ''), ('help', 'Help', '')))
    return b.phone(f'<div aria-hidden="true" style="position:absolute;inset:0">{under}</div><div style="position:absolute;inset:0;background:rgba(0,0,0,.62)"></div>'
                   f'<div role="dialog" aria-label="Royal Road" style="position:absolute;left:0;right:0;bottom:0;box-sizing:border-box;padding:12px 12px 32px;border-radius:28px 28px 0 0;background:{b.t["sheet"]};border-top:1px solid {b.t["line"]}">'
                   f'<span aria-hidden="true" style="display:block;margin:0 auto;width:36px;height:4px;border-radius:2px;background:{b.t["off"]}"></span><div style="padding:12px 8px 8px">{b.title("Royal Road", 22)}</div>{group(b, rows)}</div>')


def week(b, days):
    return f'<span role="img" aria-label="Last 7 days" style="flex:none;display:flex;gap:4px">{"".join(dot(b, {"o": "ok", "s": "slow", "x": "down", "-": "none"}[d], 10) for d in days)}</span>'


def button(b, name, main=False, target='', grow=True):
    look = f'background:{b.t["accent"]};color:{b.t["onacc"]};border:1.5px solid {b.t["accent"]}' if main else f'color:#FFFFFF;border:1.5px solid {b.t["line"]}'
    return (f'<a href="{b.href(target)}" style="{"flex:1;" if grow else ""}min-height:48px;box-sizing:border-box;padding:0 10px;border-radius:24px;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:700;text-align:center;text-decoration:none;{b.t["up"]}{look}">{name}</a>')


def line(b, icon, name, value='', target='', alert=False, days=''):
    v = week(b, days) if days else b.text(value, 12, 700, bad(b) if alert else b.t['muted'], 'flex:none;') if value else ''
    return (f'<a href="{b.href(target)}" style="min-height:48px;box-sizing:border-box;padding:4px 14px;display:flex;align-items:center;gap:14px;text-decoration:none">{b.icon(icon, "#FFFFFF", 20)}'
            f'<span style="flex:1;min-width:0">{b.text(name, 14, 700)}</span>{v}{b.icon("chev", b.t["muted"], 18)}</a>')


def source_down(b):
    card = (f'<div style="margin:8px 0;padding:14px;border-radius:22px;display:flex;flex-direction:column;gap:12px;{tint(b)}"><div>{b.text("The site wants to check that you’re a person", 14, 700, tag="h2")}'
            f'{b.text("Finish the check on the website, then come back. Last worked yesterday at 21:14.", 13, 500, b.t["muted"], "line-height:1.45;padding-top:4px;", upper=False)}</div>'
            f'<div style="display:flex;gap:8px">{button(b, "Open website", True)}{button(b, "Try again")}</div></div>')
    return plain(b, source_head(b, 'AllNovelFull', 'down') + card + group(b, line(b, 'book', 'Move 1 book') + line(b, 'stats', 'Last 7 days', target='SourceHealth', days='oo-ooxx')))


def back_head(b, name, target='BrowseA', tools=''):
    return f'<div style="display:flex;align-items:center;gap:6px;padding-bottom:6px">{round_button(b, "back", "Back", target, 48)}<div style="flex:1;min-width:0;padding:0 6px">{b.title(name, b.fit_title(name, b.w - 96 - 54 * tools.count("aria-label="), 36))}</div>{tools}</div>'


def small(b, name, main=False):
    look = f'background:{b.t["accent"]};color:{b.t["onacc"]};border:1.5px solid {b.t["accent"]}' if main else f'background:transparent;color:#FFFFFF;border:1.5px solid {b.t["line"]}'
    return f'<span style="flex:none;min-height:36px;padding:0 12px;border-radius:18px;box-sizing:border-box;display:flex;align-items:center;font-size:11px;font-weight:700;{b.t["up"]}{look}">{name}</span>'


def manage(b):
    tools = round_button(b, 'search', 'Search your sources', '', 48) + (round_button(b, 'plus', 'Add sources', 'AddSources', 48) if b.w >= 340 else '') + round_button(b, '', 'More', 'ManageMenu', 48, DOTS)
    look = 'flex:1;min-width:0;min-height:76px;box-sizing:border-box;padding:10px 14px;border-radius:22px;display:flex;flex-direction:column;justify-content:space-between;text-decoration:none'
    big = f'{b.t["num"]};font-size:32px;line-height:1'
    state = (f'<a href="{b.href("SourceHealth")}" style="{look};{b.t["tile"]}">{b.text("Source health", 11, 700, b.t["muted"], b.t["label"])}<span style="display:flex;align-items:baseline;gap:8px"><span style="{big};color:{bad(b)}">3</span>{b.text("down", 12, 700, bad(b))}</span></a>')
    ink = b.t['onacc']
    update = (f'<a href="#" style="{look};background:{b.t["accent"]}">{b.text("Update all", 11, 700, ink, b.t["label"])}<span style="display:flex;align-items:baseline;gap:8px"><span style="{big};color:{ink}">4</span>{b.text("updates", 12, 700, ink)}</span></a>')
    mine = ''.join(source_row(b, name, st) for name, st in sorted(FEW + LONG))
    return plain(b, back_head(b, 'Sources', tools=tools) + f'<div style="display:flex;padding-bottom:8px">{pills(b, ["Novels", "Manga", "Anime"], grow=True)}</div>'
                 + f'<div style="display:flex;gap:6px">{state}{update}</div>' + label(b, 'Installed · 48') + group(b, mine) + thumb(b, 250))


def manage_menu(b):
    under = manage(b)
    under = under[under.index('>') + 1:under.rindex('</div>')]
    for a, z in (('<h1 ', '<p '), ('</h1>', '</p>'), ('<a href=', '<span data-href='), ('</a>', '</span>'), ('<button type="button" aria-pressed', '<span data-pressed'), ('aria-label=', 'data-label='),
                 ('height:42px;padding:0 2px;', 'height:42px;padding:0 2px;box-sizing:border-box;display:flex;align-items:center;justify-content:center;'), ('<button type="button"', '<span'), ('</button>', '</span>')):
        under = under.replace(a, z)
    rows = ''.join(f'<a role="menuitem" href="#" style="min-height:48px;padding:0 16px;display:flex;align-items:center;gap:14px;text-decoration:none">{b.icon(i, "#FFFFFF", 20)}<span style="flex:1">{b.text(n, 14, 700)}</span>{b.text(v, 12, 700, b.t["accent"])}</a>'
                   for i, n, v in (('store', 'Source lists', '1'), ('lang', 'Languages', '1'), ('book', 'Move books', ''), ('code', 'Custom sources', '')))
    return b.phone(f'<div aria-hidden="true" style="position:absolute;inset:0">{under}</div><div style="position:absolute;inset:0;background:rgba(0,0,0,.45)"></div>'
                   f'<div role="menu" aria-label="More" style="position:absolute;right:12px;top:88px;width:236px;padding:4px 0;border-radius:20px;background:{b.t["sheet"]};border:1px solid {b.t["line"]}">{rows}</div>')


def available(b, names):
    get = f'<span role="img" aria-label="Install" style="flex:none;width:40px;height:40px;margin-right:-8px;display:flex;align-items:center;justify-content:center">{b.icon("down", b.t["accent"], 20)}</span>'
    langs = ''.join(chip(b, n, i == 0) for i, n in enumerate(['English 96', '日本語 12', 'Español 31', 'All 214']))
    return (f'<div style="display:flex;gap:6px;overflow:hidden;padding-bottom:8px;margin-right:-{side(b)}px">{langs}</div>'
            + group(b, ''.join(source_row(b, name, 'ok', end=get) for name in names)) + thumb(b, 160))


def add_sources(b):
    return plain(b, back_head(b, 'Add sources', 'ManageSources', round_button(b, 'search', 'Search this list', '', 48)) + available(b, NEW))


def empty(b):
    text = b.text('Add a source list you trust. Its sources then appear right here.', 13, 500, b.t['muted'], 'line-height:1.5;', upper=False)
    big = (f'<a href="{b.href("AddList")}" style="min-height:64px;box-sizing:border-box;padding:8px 14px;border-radius:20px;display:flex;align-items:center;gap:14px;text-decoration:none;{b.t["hero"]}">'
           f'<span style="flex:none;width:44px;height:44px;border-radius:22px;background:{b.t["disc"]};display:flex;align-items:center;justify-content:center">{b.icon("plus", b.t["discink"], 22)}</span>'
           f'<span>{b.text("Add a source list", 15, 700, b.t["heroink"])}{b.text("Paste its web address", 12, 700, b.t["herosub"])}</span></a>')
    return page(b, top_row(b) + f'<div style="padding:10px 6px 4px;display:flex;flex-direction:column;gap:6px">{b.title("Find something to read.", 38 if b.w < 340 else 44)}{text}</div>{big}'
                + group(b, source_row(b, 'On this device', 'local')))


def pick(b):
    return page(b, f'<div>{top_row(b)}<div style="padding:10px 6px 8px">{b.title("Pick your sources", b.fit_title("Pick your sources", b.w - 40, 34))}</div>{available(b, sorted([n for n, _ in FEW] + NEW))}</div>')


def health(b):
    def stat(n, name, state, on=False):
        c = bad(b) if state == 'down' else '#FFFFFF'
        edge = f'border:1.5px solid {"#FFFFFF" if b.name == "Dot" else b.t["accent"]}' if on else ''
        return (f'<button type="button" aria-pressed="{str(on).lower()}" style="flex:1;min-width:0;min-height:68px;box-sizing:border-box;padding:9px 12px;border-radius:22px;display:flex;flex-direction:column;justify-content:space-between;font-family:inherit;text-align:left;cursor:pointer;{b.t["tile"]};{edge}">'
                f'<span style="display:flex;align-items:center;gap:6px">{dot(b, state)}{b.text(name, 11, 700, b.t["muted"])}</span><span style="{b.t["num"]};font-size:32px;line-height:1;color:{c}">{n}</span></button>')

    def row(name, why, days):
        return (f'<a href="{b.href("SourceDown")}" style="min-height:52px;box-sizing:border-box;padding:4px 14px;display:flex;align-items:center;gap:10px;text-decoration:none"><span style="flex:1;min-width:0">'
                f'{b.text(name, 14, 700)}{b.text(why, 11, 500, b.t["muted"], "white-space:nowrap;overflow:hidden;text-overflow:ellipsis;")}</span>{week(b, days)}{b.icon("chev", b.t["muted"], 18)}</a>')
    tabs = f'<div style="display:flex;gap:6px">{stat(3, "Down", "down", True)}{stat(2, "Slow", "slow")}{stat(43, "Working", "ok")}</div>'
    field = f'<div role="img" aria-label="48 sources: 3 down, 2 slow, 43 working" style="margin:6px 0;padding:14px 16px;border-radius:22px;display:grid;grid-template-columns:repeat(16,1fr);gap:9px 0;justify-items:center;{b.t["tile"]}">{"".join(dot(b, x, 11) for x in spread(48))}</div>'
    rows = row('AllNovelFull', 'Person check · 1 book', 'oo-ooxx') + row('Blue Lantern', 'Page not found', 'ooooxxx') + row('Fern Hollow', 'No answer · 4 books', 'o-ooo-x')
    return plain(b, back_head(b, 'Source health', 'ManageSources') + tabs + field + f'<div style="border-radius:22px;padding:2px 0;{tint(b)}">{rows}</div>'
                 + b.text('One dot per source. The rows show the last 7 days, measured while you read, search and update.', 11, 500, b.t['muted'], 'padding:8px 8px 0;line-height:1.5;', upper=False))


PHONE = [
    ('BrowseA', 'P2.4 Browse A: your sources', browse_a), ('BrowseAMany', 'P2.4 Browse A with 48 sources', browse_many), ('BrowseB', 'P2.4 Browse B: books of one source', browse_b),
    ('BrowseSearch', 'P2.4 Search in Browse', search), ('SourcePage', 'P2.4 Inside a source', source_page), ('SourceMenu', 'P2.4 Inside a source: More', source_menu),
    ('SourceDown', 'P2.4 A source that isn’t answering', source_down), ('ManageSources', 'P2.4 Manage 48 sources', manage), ('ManageMenu', 'P2.4 Manage sources: More', manage_menu),
    ('AddSources', 'P2.4 Add sources, 214 in the list', add_sources), ('SourceHealth', 'Source health with 48 sources', health),
    ('BrowseEmpty', 'P2.3 Browse without a source list', empty), ('BrowsePick', 'P2.3 Browse: list added', pick),
]
BOTH = [PHONE[0], PHONE[2]]
