# Easier screens (Phase 2, December 2026)

**Status: Settings, More and Source health are built. Home, Browse, the source page, Manage sources and first run were
withdrawn by the owner on 2026-12-24 after trying them: the older layouts stay. Don't build those boards.**
The owner didn't like the first Browse and source pages ("I dont like the browse and source page") and noted that "source
health feature is not built yet". Of the second set they said: "Did you think about scalability while maming this and also all of
these take to much of unwanted screen space". This third set answers both; `png/BeforeAfter.png` shows the change.

**Approved by the owner 2026-12-24 with Browse B.** `BrowseB` is the landing page; `BrowseAMany` is the page behind "All".
Where these boards overlap older ones, these win.

## Space and long lists

Rules for every screen here:

- One control row of 48 dp at the top, 6 dp to what follows. Sub-page titles share that row, as large as it allows (up to 36 dp).
- List rows are 48 dp (52 with a second line), the smallest comfortable tap size. No line that repeats what the name says.
- A state shows only when something is wrong. Problems are counted once: in the dot strip on Browse A, on the Manage sources button on B.
- Space that is won shows more of the list. "Up next" on Home has as many chapters as fit above the navigation, in two columns from
  600 dp and three on a sideways tablet. Finite lists (More, four sources) simply end.
- Rare actions go behind one More button. Lists have the app's fast scroller.

| Screen (360 × 780) | Height used before | Now |
|---|---|---|
| Browse A, 4 sources | 616 dp | 330 dp |
| More | 586 dp | 456 dp |
| Settings, all 14 entries | 1,230 dp | 795 dp |
| Home, one book | 3 next chapters | 7 next chapters |
| First run | 630 dp | 548 dp |
| Manage sources | 3 whole rows | 10 whole rows |

Drawn with 48 installed sources and 214 in a list. For building:

- Use lazy lists with stable keys; sort and filter off the main thread. A source's state comes from one map in memory, never a query per row.
- Browse search matches your source names first, then offers "pinned" or "all" for asking the sites. Pinned is the default, so
  48 sites aren't asked by accident.
- Order: Pinned, On this device, Others A to Z. Language headings appear only when more than one language is on.
- Add sources starts on the device language; the language chips show how many there are.
- Source health opens on what is down. "Working" is a tab, so 40 working sources take one dot each, not a row.

## Style

Taken from the approved boards in `docs/design/boards/png/` (owner, 2026-12-24: "Considee the style too"). Small must not mean plain:

- **Doto and Instrument Serif carry the page.** Titles take the width their row has; headlines on empty screens are 44 to 46 dp; every
  count is a Doto / Manrope 800 number of 26 to 32 dp.
- **Tiles, not only rows.** More has its icon and number above the name (68 dp instead of 100). Pinned sources are tiles of 56 dp,
  two side by side on a phone and four from 600 dp. Radius 22, 6 dp between tiles.
- **One filled tile per screen at most:** Update all, Add sources, Resume, Add a source list. A chosen filter or source chip is filled too.
- **Dots mean something.** The strip on Browse A (the "Sources" tile of the first Home board) shows every source; with more sources than fit,
  a dot stands for several and shows the worst. Source health has one dot per source. Shape and colour both change: full, half, cross.
- **What is wrong has the dark red tile** of the first Source health board (Colour: plum).
- **Colour is not Dot in blue:** each source keeps its own letter colour there, working is green and slow is gold.
  Dot stays black and white with red only.
- Covers here are drawn stand-ins in the style of the first boards. The app shows the real ones.

Settings, More, first run and Home for cards P2.1, P2.2, P2.3 and P2.7 of `docs/PLAN-NEXT.md`, in Dot and Colour.
Live canvas (private to the owner): https://claude.ai/artifact/WMPkHhhFNeEVNPEfAgSyvz

`make_boards.py` draws the phone screens and `wide.py` the other formats, both from one template per screen:
`python make_boards.py <canvas folder> <static folder>`. Pictures are in `png/`; Colour versions start with `Colour`
(the Colour version of `Main` is `ColourMore`). The colours illustrate the tokens: build with `TsuzukiTheme.tokens` and
`MaterialTheme.typography`.

## Screens

| Board | Card | What it settles |
|---|---|---|
| `Main`, `Main-ja` | P2.2 | Settings directly under the two switches; everything fits on an S22 without scrolling, also in Japanese; icon and number above the name; only the download queue shows a number, and only when it isn't zero |
| `MoreAnimeOff`, `MoreAnimeOff-ja` | P2.2 | While anime is off, today's Anime tile stays as one low row at the end; it still fits. Other formats get the same full-width row |
| `Settings` | P2.1 | 14 entries in three groups instead of 16 in one list; one Reader, one Downloads; search is a button. The theme choice moves into Appearance, whose row shows both themes as small pictures with the current one outlined |
| `SettingsReader`, `SettingsReaderOpen` | P2.1 | Novels / Manga at the top, common options first, the rest under "Advanced options" on the same page. Closed at first; a search result inside it opens it |
| `SettingsDownloads` | P2.1 | Novels / Manga / Anime. Novels and manga share four options, so those have their own heading; anime keeps its own Wi-Fi switch |
| `FirstRun`, `AddList`, `FirstRunListAdded` | P2.3 | One main button to add a source list, then which kind, then "choose sources". No list is suggested or named |
| `BrowseEmpty`, `BrowsePick` | P2.3 | Browse without a list has one main button; once a list is added, its sources are right there to install |
| `HomeOne`, `HomeFew` | P2.7 | Nothing that says zero; the space shows the next unread chapters. Tapping a single cover opens the book |

Rules for Home that the drawings don't show:

- The Today tile isn't removed: it appears whenever its minutes are above zero, like New chapters.
- The date line is gone on phones; the Resume button sits beside the cover.
- With a larger library Home keeps today's layout. The shelf shows once the other books fill one row: 3 on a phone, 4 on
  an upright tablet or foldable, 5 or 6 on a sideways tablet (today's column counts).
- On a sideways tablet Home is one full-width column until the shelf shows; then today's layout with the book details pane returns.

## Browse and sources (P2.4)

What was wrong, seen on the S22: title, media, tabs and search came before the first source; global search was there twice;
one source was listed twice; every row had a Latest button and a pin; Migrate took a third of the tabs; a source's own page
cut its name off and had three rows of controls.

| Board | What it settles |
|---|---|
| `BrowseA`, `BrowseAMany` | **Your sources.** Pinned ones and this device as tiles, one strip for the state of all of them (opens Source health), then one row each. Two columns from 600 dp; on a sideways tablet the chosen source opens beside the list |
| `BrowseB` | **Books of one source.** Opens on the source used last; a strip of chips switches source (pinned, then last used, 10 at most) and "All 48" opens `BrowseAMany`. Asks only that one site; keep its last answer, and don't ask on "Downloaded only". If the source is down, the `SourceDown` card takes the place of the books. Popular, Latest and filters are behind the filter button; tapping the chosen chip again opens `SourcePage`, which has select, translate, website and settings |
| `BrowseSearch` | Source names first, then "pinned" or "all" |
| `SourcePage`, `SourceMenu` | The name with search and More, then Popular, Latest and filters. Titles are on the covers (today's compact grid) |
| `SourceDown` | Says why and what to do: open the website for a person check, otherwise "Try again" comes first |
| `ManageSources`, `ManageMenu`, `AddSources` | One page instead of the Extensions and Migrate tabs: health and Update all as two tiles, then every installed source. Lists, languages, moving books and custom sources are in More. Below 340 dp "Add sources" is in More too |
| `SourceHealth` | Three count tiles that filter: down, slow, working. One dot per source, then the list with its last 7 days |

Where every action of today goes:

- **Browse:** search stays. Latest is inside the source. Hold a source for pin, pin groups and turn off; a saved filter opens
  from the source's filters. The language filter, custom sources and the update count move to Manage sources.
- **Extensions:** search, languages and install are in Add sources; source lists and updates in Manage sources; settings,
  website, trust and uninstall in a source's details (tap it under Installed; that page doesn't change).
- **Migrate:** "Move books" opens today's list with its sorting.
- **Source page, More:** select, view, translate, website, settings, help; for local books also open folder, refresh covers and delete.

Source health, for building:

- The recording was written and tested in November (R12, R12-F) but taken out of `main` by `89e1ac9ac`, because its last live
  check needed the owner's approval. Merging `tsuzuki/r12-warn` does **not** bring it back (git counts it as merged): on a new
  branch revert `89e1ac9ac`, then cherry-pick `9cfc67ed7`, then replace its screen with these boards.
- Change before release: one failed request marks a source as down. Require repeated failures and ignore them while the
  device is offline, or Browse will tell people to move books for nothing.
- Anime sources are not recorded yet (`AnimeHttpSource` has its own requests).
- "The nightly check" of the old board doesn't exist and is left out. Nothing is measured unless the app is used.

## Formats

The app picks the navigation from the device's smallest width (`DisplayExtensions.kt`: rail from 700 dp upright and
600 dp sideways, otherwise the bottom pill) and Home's layout from the width of the content.

| Prefix | Size (dp) | Navigation | What differs |
|---|---|---|---|
| none | 360 × 780 | pill | the base |
| `PhoneSizes.png` | 320 × 640, 360 × 640, 412 × 915 | pill | fit check: small phones scroll a little; below 340 dp the cover, title and tile labels are smaller |
| `PhoneSideways` | 780 × 360 | pill | Home in two columns, More in four with the icon beside the label |
| `FoldUpright` | 673 × 841 | pill | Home as on a tablet but above the pill; Settings in one column, 600 dp at most |
| `FoldSideways` | 841 × 673 | rail | Settings in two panes |
| `TabletUpright` | 753 × 1205 | rail | "Up next" in two columns, Settings in two panes, sheets as a centred 460 dp dialog |
| `TabletSideways` | 1205 × 753 | rail | "Up next" in three columns, More in four columns, first run in two |

`BrowseA` (with 48 sources) and `BrowseB` are drawn in all these formats; the other source pages on phones only (elsewhere one column, 600 dp at most).

With the rail, Search and Settings are already in it, so Home has no search button there.
On a sideways tablet or foldable the Settings list scrolls. The theme choice is under Appearance there, as today.

## Notes for building

- `TabletPortraitHome` gets no bottom padding for the pill, so on an upright foldable or a sideways phone today its last
  row can end up under the pill. Fix it with P2.7.
- `docs/PLAN.md` says rail from 600 dp; the app uses the pill below 700 dp when upright. The boards follow the app.
- The main book, its chapters and its site are real (read from the S22 test app); covers are drawn stand-ins. The other
  books on the Browse boards are made up, and so are the source states and the names in the long lists. The numbers 12 (new chapters), 3 (books, queue) and the option
  values only show where a number goes; the app shows its own.
- Some sources put the number in the chapter name ("3. The Bitter Truth"). Show it once, as drawn, not twice.
- Only More was drawn in Japanese. Check the other screens in Japanese while building.
- Text at 150 % and above keeps today's rules (one column in More, wrapping pills). Not drawn.
