# Tsuzuki handoff — shared by Claude and Codex

The **only** handoff file. Read order for any agent: `AGENTS.md` (rules, build, devices) → this file (state,
queue, log) → `docs/WORKPLAN.md` (the plan and how work is split) → `docs/ARCHITECTURE.md` (where code lives) →
design docs for UI work.

Old handoffs (`docs/CODEX_PROMPT.md`, `docs/CLAUDE_HANDOFF.md`, the AGENTS.md task queue) were folded in here on
2026-11-05. Their full text is in git: `git show 8f7f12e3b:docs/CODEX_PROMPT.md`,
`git show 8f7f12e3b:docs/CLAUDE_HANDOFF.md`, `git show 8f7f12e3b:AGENTS.md`.

## How to use this file

- **Owner → Codex app:** paste `Read AGENTS.md and docs/HANDOFF.md, then do the next task in the Codex queue.`
- **Codex:** take the first card with status `ready`. Set it to `codex-working` with your worktree path and the
  date. Work only in that worktree. When done, fill **Result** (files + one line each, decisions, left out and
  why, test counts, what Claude must check on a device), commit on your card branch
  `tsuzuki/<card>` (owner as author, no trailers; message `<card>: <what>`), put the hash in Result, set `review`,
  stop. Never commit to `main` or another card's branch; don't push or use adb.
  If blocked, set `blocked` and write the question.
- **Claude:** reviews `review` cards (checklist in WORKPLAN §0.5), tests on devices, merges into `main` as the owner, moves
  the card to the log, writes the next cards. Claude also owns upstream merges and everything on devices.
  **From 2026-11-08 (owner): the Codex review lane does this job** (Batch T): it reviews, uses the tablet and
  S22, and merges into `main` locally. Implementer threads still never touch `main` or adb.
  **From 2026-11-12 (owner): anime-lane implementers (Batch AY and the A6 cards) test their own cards with adb**
  on the tablet and the S22, one thread at a time ("Device lock" line below). App-lane implementers still
  don't use adb.
- Statuses: `ready` · `codex-working` · `claude-working` · `review` · `blocked` · `done`.
- **Several Codex threads at once (owner may open more than one):** give each thread a card explicitly, e.g.
  `Read AGENTS.md and docs/HANDOFF.md, then do card P0.4 only.` A thread must re-read this file and claim its card
  (status `codex-working` + worktree path) *before* any other work, and must skip any card already claimed.
  Only cards marked `parallel-ok` may run beside another card; never run two cards that list the same files.
  At most two threads build with Gradle at the same time.
- Log entries: newest first, one short paragraph, with commit hashes and evidence paths.

## Current state (2026-12-31, Claude)

- Latest release: **0.2.8** (versionCode 34, tag `v0.2.8` on `eed53d429`), published 2026-12-31 after the owner's yes. The next one
  needs versionCode 35 or higher; migrations 40 and 41 have shipped, never renumber them. The database did not change since 0.2.7.
  A release build was tried on the S22 as a fresh copy (tabs, extensions, search over all kinds, a chapter, settings): no crash.
  Updating over an installed 0.2.7 was not tried.
- `main` holds the whole-app check, the anime gaps, Phase 1, Phase 2 (without the withdrawn screens) and Phase 3 except
  P3.6b, P3.8 and Comick, and the night of 2026-12-31 (N31, below). It is pushed to GitHub. **No further release** until the owner asks.
- The plan is `docs/PLAN-NEXT.md`. Finished parts are in the sections below; open cards are in the next list.

**Device lock** (one thread on the devices at a time; edit this line before and after): `Devices: free`

## Open

| What | State |
|---|---|
| Chapter pictures (P3.6b) | waits for the owner: may the source interface get a `thumbnail` field? |
| Merging sources | waits for the owner's answers to `docs/PLAN-MERGE-SOURCES.md`; nothing is built |
| Comick tracking (rest of P3.1) | waits for the owner's own registered client |
| New extension format (P3.8) | waits for Keiyoushi |
| Signed-in tracker checks: offer to track, taking over watched episodes | needs a real account |
| Owner tests Shikimori and Bangumi sign-in with real accounts (P0.3) | waits for the owner |
| AllNovelFull, NovelFull, AllNovel (P1.4) | fixed in 0.2.7; the owner still has to update their phone and try the three sites |
| Checks on the tablet for everything since 2026-12-24 | the tablet was not connected |
| N31, not seen on a device | the tablet; holding a volume key; replace rule and snippet categories; app lock; CBZ and EPUB opening; tracker dates with an account |
| Mihon and Tsundoku commits still open | listed in `docs/UPSTREAM.md`, 2026-12-31; the largest are the paged library and EPUB narration |
| New Browse, Home and first run | withdrawn, kept on `tsuzuki/browse-b-parked` |

## Owner 2026-12-31, night: same cards for all types, a smooth switch, upstream fixes

The owner asked for this before going to sleep: things that are the same should look the same for novels, manga and anime (for
example the download card), a better change from manga to anime, and the features and fixes of Mihon, Tsundoku and Aniyomi.

**Answers of the owner:** pushing `main`, using the tablet and the S22, and using several agents are allowed. **Publishing a release
was not allowed that night; the owner said yes to 0.2.8 later on 2026-12-31.** Card design: Claude chooses, closest to the approved boards. Switch: smoother,
with the same simple fades. Upstream: also big features and database changes.

| Part | State | Result |
|---|---|---|
| N31-downloads | done | One download list for novels, manga, translations and anime (`presentation/tsuzuki/download/TsuzukiQueue.kt`): same header, rows, drag, menus, failed and paused texts. The player got subtitle speed and a delay for the second subtitle (from Aniyomi) |
| N31-cards | done | Updates, History, sources, extensions, repositories, covers, global search, shelves, filter sheet, resume tile and episode rows are the same parts for all three types. Still different: notes (books have a full page, anime a dialog), the totals line of the Save sheet |
| N31-switch | done | Books and anime change in one 150 ms fade with their content ready (`WarmFlows.kt`); no blank page, no title jump, scroll positions stay |
| N31-mihon-ui | done | Auto scroll in the manga reader, held volume keys, side insets, tracker dates and more: see `docs/UPSTREAM.md`, 2026-12-31 |
| N31-mihon-data | done | Downloads, restore, trackers, extension updates and migration made safer. No database migration (42 is still free) |
| N31-search | done | Owner, 2026-12-31 morning: "search doesn't work on all of the titles together". A library search shows the matches of all categories on one page; the source search has "All" for novels, manga and anime |
| N31-tsundoku | done | Search text in filter presets (also anime), type of a category, categories for replace rules and snippets, data kept by scripts (off by default), novel search from other apps |

## Owner 2026-12-25, night: finish the list while they sleep

The owner's answers, given in one go so that nothing waits overnight:

- **Allowed without asking again (this night):** push `main` to GitHub; delete the old untracked build logs and screenshots
  in the main folder after looking at them; remove merged worktrees without unsaved changes (branches stay).
- **Not allowed:** publishing a release (it was offered and not chosen). Nothing goes on the owner's own phone.
- **Bring up to date, test and merge:** `details-refresh-tracking`, `dict-hint-f`, `tts-polish`, `download-popup-fix`.
- **Three drawings approved:** `docs/design/boards/pictures-2026-12/` (failed picture box P1.5b, chapter pictures P3.6, seek
  preview P3.7).
- **Sites that fail (P1.4):** AllNovelFull, NovelFull and AllNovel, on the owner's own phone with the last release (0.2.6).
- **Merging sources:** write a plan and draw it. Build nothing yet.
- **Codex and several Claude agents may work at the same time** (owner, later the same night). Codex takes the cards in
  "Codex queue, night of 2026-12-25". Claude continues when its limit resets.

### Progress, night of 2026-12-25 (Claude)

- **Library top: done and checked on the S22** in Dot and Colour, Japanese and German, 1.5x text: title list, long names, choosing,
  swiping (books and anime), one category line after a search is sent, German delete dialog; no crashes. Self-reviewed. Tablet
  not connected. Left: full unit tests, spotless on the edited files, advisor, merge `tsuzuki/p2.5` into `main`, push.
- **Test data on the S22's debug app:** categories "Reading" and "Very long light novel shelf name"; theme left on Colour.
- **Agents, each in its own worktree and branch from `tsuzuki/p2.5`:** `n-sites` (three failing sites), `n-oldbranches` (four old
  branches), `n-seek` (seek preview P3.7), `n-mergeplan` (plan and drawings only). Review each before merging. Builds go
  through a two-slot script in Claude's scratchpad (`build.sh`).
- **Codex** was started at 01:04 on C5, C2, C6 (branches `tsuzuki/c5`, `tsuzuki/c2`, `tsuzuki/c6`).
- **Small flaws, causes found, not fixed yet:** (1) Library blank with a filter and no match: `displayedCategories` is empty, so
  the pager has no page; show `LibraryPagerEmptyScreen` from `LibraryContent` when there are no categories. (2) "Similar
  Novels" never shows: `ui/manga/MangaScreen.kt:210` waits for `similarNovels`, which only `showSimilarNovelsDialog` loads.
  (3) `tsz_rs_page_book` is 作品 in Japanese, should be 本. (4) Hardcoded English: "Select" in `BrowseSourceScreen.kt:407`,
  "Reloading library from database..." in `NovelsTab.kt:181`. (5) `i18n-novel` misses 945 of 971 texts in de, es, fr, ko,
  pt-rBR and zh-rCN; translate the menu entries first.
- **Then:** failed picture box (P1.5b), chapter pictures and hiding chapters without a group (P3.6), novel links (P3.5), reading
  aloud (P3.4), tracking (P3.1), updates (P3.2), Browse filters (P3.3), keyboard and mouse (P3.9), tap count and
  accessibility (P2.0, P2.8), C1; clean-up of old logs and merged worktrees; morning summary for the owner.

**01:20 update.** `tsuzuki/p2.5` is merged into local `main` (`cdde1ea6a`, 2,015 tests, 0 failures), not pushed. Failing sites:
0.2.6 cannot run plugin 2.4.0 (missing `@libs/pluginError` and parser `pause()`); already fixed by `549b4845d`. AllNovelFull and
AllNovel (same site and template as NovelFull) checked on the S22 from list to chapter text; the owner's phone needs a newer
app version. Small fixes (1)-(4) and five more fixed English texts are on `tsuzuki/n-flaws`; still to do there: see the build result, tests,
phone check (filter without a match, "Similar novels" with and without results, German). Then text (5) for the menus.

**02:30 update (Claude).** Everything tonight is collected on **`tsuzuki/night`** (worktree `.worktrees/night`), which goes to
`main` once its full tests pass. In it, reviewed:

- the four old branches (cover refresh, dictionary language, speech controls, download banner), the small flaws, the seek preview,
  the merge-sources plan (`docs/PLAN-MERGE-SOURCES.md`, plan and drawings only), Codex's C5, C2 and C6;
- novel texts (`i18n-novel`) in de, es, fr, ko, pt-rBR, zh-rCN; the 70 missing ones are used by no code;
- Browse (P3.3): favourite filter presets as chips, search in filter groups over 15 entries, extension tabs refresh and count only
  their own type, the three media pills fit, a missing source says so at once;
- accessibility (P2.8): the main screens, book page, chapter list, History and reader were scanned on the S22 for unnamed or small
  buttons. Fixed: covers in History and Updates, all round extended buttons (Material reads only their icon). Double-size text:
  bottom bar labels, action tiles and the "LN" badge no longer cut.
- Taps counted (P2.0): continue reading from Home 1; save 25 chapters from a book page 2.

**03:05 (Claude).** Novel reader pictures, seen on the S22 in Dot: the "Picture didn't load" box and **Try again** work; a picture stays
inside the text column, the paragraph after it is no longer centred, and line spacing no longer leaves a blank area as tall as the picture
above it. Tapping Browse again searches the kind that is open. The online build of `main` passed. Any script that taps on a phone must
first check that Tsuzuki is in front (one of mine ran on into other apps).

**02:50 (Claude).** All of the below is in `main` and pushed. Dot and Colour checked on the S22 (Home, Browse, book page, Chapters sheet).
The 13 merged copies of tonight are removed (`.worktrees/night` stays); branches stay. **Codex: take R1, R2, R3 and T1 below, from `main`.**

**02:45 update (Claude).** Also merged into `tsuzuki/night`, all reviewed: P1.5b failed picture line; P3.1 (offer tracking when added,
take over watched episodes); P3.2 (weekly and monthly release patterns for books and anime, largest sources first, an interval set by
hand stays); P3.6a (hide chapters without a group, migration **41**); P3.9 Ctrl and wheel zoom. 2,145 tests, 0 failures. Installed
over the old version on the S22: the database upgrade kept everything, no crash.

- **Next free migration: 42.** **Next release: versionCode 35 or higher.**
- **Not checked on a device:** failed picture line, offer to track (needs a signed-in account), taking over watched episodes, preset
  chips, search in filter lists, hiding chapters without a group, wheel zoom (needs a mouse), anything on the tablet, Dot for tonight's changes.
- **Left:** cards R1, R2, R3 and T1 below; C1 (split the player files).
- **For the owner:** chapter pictures (P3.6b): no extension can supply them until the app's `SChapter` gets a `thumbnail` field; may
  the source interface get it? Comick tracking needs the owner's own registered client. `docs/PLAN-MERGE-SOURCES.md` has questions.

**08:10 (Claude).** V1 and C1 (Codex) and R1, R2, R3, T1 (Claude's agents, self-reviewed) are done.

- **V1** found two bugs, fixed with tests: a store that failed to load lost its extensions and update marks, and chapter counts were
  wrong after a restore (`docs/REVIEW-2026-12-25.md`). **C1** only moved code.
- **Links (R1)**, S22: text view, web view and page mode. Chapter 1 to a paragraph of chapter 4, on to chapter 3, Back: the same
  pixels as before. Reading on for two screens makes the new chapter the current one. The database shows no progress and no history
  entry for a chapter that was only looked up, only its reading time (history date 0 = "not in history").
- **Read aloud (R2)**, S22, Kokoro: starts at the sentence on screen, skips a lost picture. **Play now starts at the text on
  screen**; it used to start at the top of the chapter.
- **Also fixed while testing:** a chosen step back (Top, slider) was never saved (`NovelJump.kt`; false 0 % reports are still
  refused), links in Android's blue in the text view, Back after a theme change, "Top" in page mode, a cut "Translate" label, the listen bar shows the
  paragraph number on phones, and the player's skip buttons make room for the seek preview.
- Dot and Colour checked for all of these. **Not checked:** the phone's own voices, opening a web link, rotating during a look-up (the reader stays upright on the S22),
  wheel zoom, hiding chapters without a group, dictionary in Japanese, Chinese and Korean, anything on the tablet.
- **Known:** the web view doesn't say "Picture".
- **C2, first part** (`tsuzuki/split-anime-details`, self-reviewed): the top bar and the small parts of the anime details moved to
  `AnimeDetailsTopBar.kt` and `AnimeDetailsParts.kt`; code moved only. Left: the sheets and the episode list, which share the screen's state
  and need a state holder first. (`TsuzukiHomeScreen.kt` was split earlier.)
- **Translate details dialog** (`tsuzuki/translation-failed-text`, self-reviewed): its errors, Save and Cancel are translated. The
  translation engines' own fallback text is still English (they have no access to the app's texts).
- **Page mode and the listening bar** (`tsuzuki/reader-small-texts`, self-reviewed): in the web view's page mode the last two or three lines
  of each page lay under the listening bar and could not be reached. Pages now end above it (`reader-chrome.js` reports the bar's height
  while the menu is hidden). Found on the way in `paged-reader.js`: with a top margin, any reflow jumped to page 1, and each reflow moved
  a little further back. S22: bar open, menu twice, bar closed gives the exact page again; two turns to landscape in mid-chapter too.
  Not checked: that a picture that loads late keeps the page (same code, not tried).
  Also: "Quote saved" and "No text selected" are translated.
- **Turning the phone in a novel** (`tsuzuki/keep-line-on-rotation`, self-reviewed): in the text view, turning the phone past the middle of a
  chapter saved 100 %, marked the chapter read and loaded the next one, because the old pixel position is the end of the shorter landscape
  text. `tsuzuki/reader/NovelScrollView.kt` now remembers the character at the top and puts it back within the same layout pass, without the
  scroll listener seeing it. The same view no longer jumps when a tap gives a paragraph the focus (821 px in one case). Changing the
  orientation in the reader no longer reloads the chapter. Also gone: the blank gap about every 6,000 characters (`joinChunks`).
  S22, text view: three round trips hold the passage (up to two lines earlier); web view: pixel-exact. Not checked: turning during a
  look-up in the web view, foldables, the tablet. Checked later: a look-up in the text view, while listening, opened in landscape, web view
  page mode, and pictures: they shrank a little with each turn (Android measures at widths in between) and now grow back.
- **Long words** (`tsuzuki/long-labels`, self-reviewed): checked de, fr, es and pt-BR on the S22 (five tabs, reader, Settings; book page in de
  and fr) in Dot, partly in Colour. Fixed cut-off words in the bottom bar (`tsz_nav_library`, `tsz_nav_updates`), screen titles, the Home
  date and tiles, the search hint, Settings rows and the reader's time left. `OneLineAutoSize` now checks its own answer. Not looked at in
  these languages: anime, dialogs, the tablet. A text key in both `app/src/main/res` and `i18n` silently shows the app's text; that hid the
  short name of the player settings. Fixed, and `DuplicateStringKeysTest` guards it. 2,334 tests, 0 failed.
- **C3** (`tsuzuki/one-case`, self-reviewed): Dot's capitals and the tile background come from `TsuzukiStyleHelpers.kt` everywhere in our
  own files. 2,333 tests, 0 failed; the five tabs on the S22 are pixel-identical before and after, Dot and Colour.
- **Small leftovers** (`tsuzuki/updates-names`, self-reviewed): Updates names a chapter without a name ("Chapter 12"; list view checked on
  the S22 in Colour; not in Dot or on the tablet). **C5 looked at:** most of our silent catches already show an error; the four that lost
  the reason now log it under `TsuzukiAnime` (addresses shortened; for trackers only the kind of error). 2,333 tests, 0 failed.

**Later that morning (Claude, `tsuzuki/ts-fixes`, self-reviewed).** P3.0 is decided: no full merge of Tsundoku (68 files conflict, one
a shipped migration). Its missing fixes were taken one by one: 13 commits, listed with what was left out in `docs/UPSTREAM.md`.
2,332 tests, 0 failed. S22 (Colour, text view), each with endless scrolling on and off: next chapter during a fling starts at the
top and the old chapter keeps its place; listening goes on into the next chapter. With it on: a saved place is restored. Also: deleting a single-file local novel leaves the others; a filter in the
duplicate finder starts no search. **Not checked on a device:** a fling when the next chapter fails to load, the own-source setup steps, a large LNReader backup, adding many
links, Dot for these screens. The debug app on the S22 keeps its files in `/sdcard/Test`, not in `/sdcard/Tsuzuki`.

**Old worktrees:** `sm3`, `ap5`, `str2`, `a4.3a`, `kokoro-release`, `ay9-fixture-qa`, `ap-16`, `ay9`, `trial-int2`, `trial-anime`, `rv-ap`
are merged but hold uncommitted changes, so they stay until the owner decides.

### Codex queue, night of 2026-12-25

Rules for all of them: own worktree and branch from `main`, one card at a time and in this order, **no behaviour change**, tests
first. No adb, no push, no merge into `main`, no deleting. At most one Gradle build at a time. Commit on the card branch
with the owner as the only author, write the result in the commit message body, then take the next card. Only
Tsuzuki's own files; do not touch files named under "Claude works on" below.

| Card | Status | What |
|---|---|---|
| **C5** (`tsuzuki/c5`) | `done, reviewed, merged` | Go through the places in `tsuzuki` packages that swallow an error silently (empty `catch`, `runCatching` without a use of the failure). Log the ones that matter with the existing loggers, always rethrow `CancellationException`, and list in the commit which ones stay silent and why. No new messages on screen |
| **C2** (`tsuzuki/c2`) | `done, reviewed, merged` | Split `TsuzukiHomeScreen.kt` into section files in the same package. The Home layout must stay exactly as it is |
| **C6** (`tsuzuki/c6`) | `done, reviewed, merged` | One shared, tested set of rules where books and anime do the same: shelf include/exclude, what may be deleted automatically, next unread or unwatched. First write tests for today's behaviour of both, then share only what is really the same |

**Claude works on** (Codex: keep out): the Library, chapter and episode lists, the novel reader and read-aloud, the anime player
and `AnimeDetailsScreen.kt`, Browse and its filters, trackers and update jobs, all `strings.xml`, `docs/`.

### Codex queue, afternoon of 2026-12-25 (take these, in this order)

Same rules and worktree as the noon queue below (`.worktrees/codex-noon`, a new branch from `main` per card, no adb, push, merge or
deleting, no edits in `docs/`, one Gradle build at a time, the full unit tests before each commit, the owner as the only author, the
result in the commit body). Fix only what a failing test or fixture shows; report the rest.

| Card | Status | What |
|---|---|---|
| **E1** (`tsuzuki/e1-reader-failures`, `3e600d0ba`) | `done, reviewed, merged` (Claude added: the progress slider counts as reading on after a link, in page mode) | **When things go wrong in the novel reader,** with tests or the Chromium fixtures: the next chapter fails to load during a fast scroll (place kept, nothing marked read, retry works); a picture that loads late or fails in page mode (same page kept); turning during a link look-up in the web view (Back returns to the link, no progress saved); the listening bar opening during any of these |
| **E2** (`tsuzuki/e2-large-imports`, `96f322d61`) | `done, reviewed, merged` (Claude added: the restore screen accepts a backup with a damaged entry and says how many it skips; the check of a newly made backup stays strict) | **Very large imports,** with generated data in tests (no real titles): an LNReader backup with 3,000 books and 300,000 chapters, 2,000 pasted links with doubles and broken ones, our own backup of that size. Look for work on the main thread, everything held in memory at once, one bad entry stopping the rest, wrong counts, and a cancelled import leaving half a book |
| **E3** (`tsuzuki/e3-wide-screens`, `e201447db`) | `done, reviewed, merged` (a tall picture in page mode now fits on its page; nothing else found broken. Not tried on a tablet or fold) | **Other screen sizes:** go through the Tsuzuki screens at 600, 753, 840 and 1280 dp wide, a phone lying down (about 830 x 380 dp) and a fold that changes size while open. Find content that is cut, controls that can't be reached, lists with one very wide column, state lost when the size changes. **Keep the present layouts** (the owner rejected a new Home and Browse): only fix what is broken, with the smallest change |
| **E4** (`tsuzuki/e4-small-texts`, `4c6621028`) | `done, reviewed, merged` (S22, web view: the picture is read as its own piece, the highlight stays right) | Three small things: (1) the web view reader says the word for a picture when listening, as the text view does (`tsuzuki/tts/SpokenPicture.kt`); (2) downloads with the Errors filter on and no errors say so instead of "No downloads", and Pause/Resume stays; (3) the translation engines' fallback "Translation failed" is replaced where the text is shown (`tsz_translation_failed` exists). New texts in all 8 languages |
| **F1** (`tsuzuki/f1-anime-errors`, `46cbfb713`) | `done, reviewed, merged` (S22: with the test server cut off, the details say the source could not be reached) | **Say what went wrong in the anime screens.** They show only "Unknown error" (`AnimeDetailsScreen.kt`, `AnimeCatalogueActivity.kt`, `AnimeCatalogueItems.kt`, `AnimeMigrationActivity.kt`, `AnimeNotes.kt`), while books use `tsuzuki/error/ErrorCopy.kt` (no connection, site down, blocked, source missing). Use the same words for anime wherever the cause is known, keep the present layout, log the real error. New texts, if any, in all 8 languages |
| **F2** (`tsuzuki/f2-keep-state`, `3cf9233ad`) | `done, reviewed, merged` (Claude added: the edit dialogs keep the chosen status too. S22, by changing the app language, which rebuilds the screen: options, filter, shelf picker, edit dialog and a finished translation stay) | **Nothing lost when the phone is turned.** The dialog that translates a book's details keeps its result in `remember`, so turning throws away a finished (perhaps paid) translation and the reader's choices (`TranslateMangaDetailsDialog.kt`). In the anime details the shelf picker, tracking sheet, filter sheet, episode options and the duplicate question close when turned. Keep them with `rememberSaveable` or the model, saving ids instead of objects. Look for the same flaw in other Tsuzuki dialogs with typed text or results. Never start a translation or a save twice |
| **F3** (`tsuzuki/f3-large-library`, `5fba0f7b1`) | `done, reviewed, merged` (numbers are from tests on the computer, not from a phone) | **Large libraries stay quick,** with generated data in tests: 5,000 books, 2,000 anime with 50,000 episodes, 20,000 updates and history entries. Look at `presentation/tsuzuki/library`, `anime/TsuzukiAnimeLibrary.kt`, `updates/`, `history/` and `novel/TsuzukiDuplicateFinder.kt`: sorting, filtering or grouping done in composition or on the main thread, the same list read again for every change, lists without keys, work that grows with the square of the number of books. Give numbers before and after |
| **V3** (`tsuzuki/v3-review`, `f2110c336`) | `done, reviewed, merged` (found: a file with only an unreadable anime was accepted as a backup) | **Review Claude's changes of this afternoon** (`git diff 0d60e04b7..main` without `docs/`): `countLookUpTurns` in `paged-reader.js`, `skipDamaged` in `BackupFileValidator.kt`, the restore screen, and how they go together with E1 to E3. Fix only bugs shown by a failing test; list the rest |
| **G1** (`tsuzuki/g1-drafts`) | `done, merged` (Claude, self-reviewed; 2,377 tests. S22, by changing the app language, which rebuilds the screen: EPUB titles, an import in progress, an own source and pasted links stay. Not tried: a real turn, the tracker dialogs, replace rules. The reader is not rebuilt by a turn, so its search bar was left alone. Found on the way and fixed: a 9,000-chapter EPUB without a cover took over 5 minutes to read because every chapter was opened to look for a picture, now seconds; a book with only a title lost it and got its folder name; a library search now opens the first category with a match) | **Typed text stays when the phone is turned, everywhere else.** After F2 these still use plain `remember`: pasted links (`MassImportDialog.kt`, `SettingsAdvancedScreen.kt`), EPUB import and export names, new category and group names, saved filter names (`FilterPresetsDialog.kt`, `SourceFilterDialog.kt`), added repositories and plugins, own sources (`CustomSourcesScreen.kt`, `CreateCustomSourceScreen.kt`), replace rules, find in chapter, the stock `EditMangaDialog.kt`, the search and date fields of `AnimeTrackingSheet.kt`. The dialog itself has to stay open too, or keeping its text is useless. **Never save passwords, tokens or logins this way** (`SettingsTrackingScreen.kt` stays as it is). A very long pasted list must not go into the saved state (it has a size limit and would crash the app): keep it in the model. Small upstream diffs |
| **G2** (`tsuzuki/g2-same-words`) | `done, merged` (Claude, self-reviewed) | **No two choices with the same word, no text that is always English.** `SameWordForTwoChoicesTest` reads all 8 languages and every enum, list, map and `when` that names choices. Fixed: 10 pairs (German and French reader settings had two sections with the same title, Japanese "Paused" and "Pause", "Installing" and "Install", Korean and Chinese manga and novel settings with one text for both, and others). No translation had wrong placeholders. About 75 texts that were always English are now translated: going to a page, adding repositories, the NovelUpdates sign-in and list mapping, the buttons of the listening notification, exports, link imports, EPUB import errors, spoken names. Left in English: the texts of card G5, and `DuplicateDetectionDialog.kt`, which nothing opens |
| **G3** (`tsuzuki/g3-restore-whole`) | `done, merged` (Claude, self-reviewed) | **A whole restore, not only its parts.** Tests with a real database: `WholeRestoreTest` (60 books and 5 shows with one damaged of each, the same file twice, stopped halfway and started again, two entries of one name in an LNReader zip), `RestoreOverOwnDataTest`, `PreferenceRestorerTest`. Each fault below was shown by a failing test first. Restoring an **older** backup over a book put back its old notes, title and view settings and could lower the page reached; a **newer** one did not bring its notes and settings. After any restore a book stayed marked as "syncing", so later reading did not count as newer (`finishRestore`). An unreadable LNReader book also dropped a good one with the same file name. Category settings went to the wrong category when books and manga have one of the same name, and the built-in category was dropped. Books are now restored before shows: with one connection in the test the two mixed up each other's transactions; **not seen on a phone**, where the driver is another one. A book that a restore adds to the library gets its date back. On the S22 the debug app's own backup of that morning was restored twice over newer data (library only, no settings): nothing lost or lowered, the second time only timestamps changed. Open: books restored with an earlier version keep the "syncing" mark until they are restored again (`resetIsSyncing` exists but nothing calls it) |
| **G5** (`tsuzuki/g5-source-setup-texts`) | `done, merged` (Claude, self-reviewed; 2,398 tests; `node scripts/test-source-picker.cjs`: 8 kinds of page) | **The setup of own sources and the error lists, translated and repaired.** The setup, its test results, the summary, the error lists after a restore and the errors of a translation are in 8 languages (`OwnSourceTexts.kt`, `TranslationErrorText.kt`). Walking through the whole setup on the S22 (German, Dot) showed faults, all fixed: Auto detect saved the whole page as chapter list; the switch for the order said the opposite of what it does, now the setup sees the order from the chapter numbers and the switch only overrules it; a source that starts at a page of the site (`/novels`) got 404 for its chapters (`addressBase`); the Back circle vanished (`fadedWhile`); a hint covered the title; the summary marked optional parts red; chapters without a number read "Chapter -1"; the strip for prepared audio showed in every book. Left in English: `MassImport.kt` (reasons for a link that cannot be used), errors thrown inside `CustomNovelSource.kt`. Not looked at: the setup in other languages than German, sites with real scripts or a login, the web address of a chapter in the browser |
| **V4** (`tsuzuki/v4-review`) | `done, merged` (Claude, self-reviewed; 2,404 tests) | **Review of F1 to G5 together.** One real fault, shown on the S22 before and after: when Android closed the app while a dialog was open, the next item opened in the same place got the text of the one before (replace rule two showed rule one, and Save would have overwritten it). The same in: CSS and JS snippets, renaming a category, a source's pin groups, naming a saved filter, copying an own source, the file name of an EPUB export, a tracker's episodes, score and dates, the shelf pickers. Now `rememberSavedFor(item)` or `key(item)`; `RememberSavedForTest` also shows that `rememberSaveable(input)` does not help. Only the replace rules were tried on a phone. Also: "Add to library" was cut off on the book and anime page in German, French and Spanish and is one short word there. Read and found in order: `FindDuplicateNovels.kt` (same pairs in the same order as before), the count of LNReader entries, restore, the translation of details (runs once), saves of anime details. Not changed: a draft in "Edit info" that Android's closing interrupted comes back when the same book is edited again |
| **G6** (`tsuzuki/g6-german-fit`) | `done, merged` (Claude, self-reviewed) | **Do the main screens fit in German?** Looked at on the S22 in Dot: Home, Library and its sheet, Updates and its filter, Browse for novels and anime, More, Settings, Categories, Statistics, Data and storage. Fixed: in the Updates filter the switch for hidden groups lay on its text and ran off the screen; the title of Categories was cut off (now "Categories", as in More). Not looked at: French, Spanish, the anime page's sheets, the settings pages inside |
| **G7** (`tsuzuki/g7-french-fit`) | `done, merged` (Claude, self-reviewed) | **Settings and the anime page in French.** Looked at on the S22 in Dot, before and after: the first screenful of nine settings pages, the anime library with its sheet, the anime page with its filter, menu, tracking and download sheets. Fixed: titles of settings were cut after two lines (now up to four); titles of sliders had a gap between their lines; the name of a tracker, the text on a theme card and the hint of the folded options were cut off. **Every Save button in French said "Télécharger la page"** (an old translation of `action_save`), now "Enregistrer". Other short labels were compared in all 8 languages by length; no other wrong one was found. Not looked at: Data and storage, Security, Advanced, further down the pages, the player |
| **H1** (`tsuzuki/h1-texts-romance`) | `done, merged` (agent, reviewed by Claude) | **Wrong texts in French, Spanish and Portuguese:** every key compared with English, 112 corrected (wrong meaning, stale, typos). Left alone: bookmarks and shelves go by several names in French and Portuguese; about 105 keys have no translation and show in English |
| **H2** (`tsuzuki/h2-texts-de-cjk`, `h2-merge`) | `done, merged` (agent, reviewed by Claude) | **Wrong texts in German, Japanese, Korean and Chinese:** 152 corrected. The button on the Categories screen said "New shelf"; categories of books are now called categories in all 8 languages, shelves are only the anime ones. Left alone: two words for the same thing in places (ja 章/チャプター, ko 서재/라이브러리, zh 图源/来源) |
| **H3** (`tsuzuki/h3-cut-texts`) | `done, merged` (agent, reviewed by Claude) | **About 30 labels that were cut off** in German, French or Spanish, found by measuring in the code: the player (its row shows icons for the least needed labels when it is too narrow), tracking, the selection bar (long labels wrap), updates, novel reader settings, duplicates, source priority, About. Not read: onboarding, `TsuzukiErrorState.kt`, `TsuzukiExportEpubDialog.kt`, `TsuzukiHistoryStats.kt`, `ReadingModePage.kt`, `GeneralSettingsPage.kt` |
| **H4** (`tsuzuki/h4-anime-bugs`) | `done, merged` (agent, reviewed by Claude) | **Eight anime bugs:** an empty answer from a source deleted unwatched episodes; restoring lost the episode display of a show that was only opened here; the position from another video app was lost when Android closed Tsuzuki; Simkl got at most 500 episodes; a download stopped while loading subtitles was saved without them; long audio tracks were cut off after 2 minutes; a stream that broke off could count as watched; moving a show to another source dropped bookmarks and notes. Each has a unit test; none tried on a phone. **Open:** saving an episode again while it is being removed does nothing; a full storage while the queue is written can leave entries waiting until a restart; autoplay still goes on after a broken stream |
| **H6** (`tsuzuki/h6-tile-corners`) | `done, merged` (Claude, self-reviewed) | The red "In der Bibliothek" tile lost the corners of its first and last letter: the button behind the tile clipped to a pill |
| **J1** (`tsuzuki/j1-book-downloads`) | `done, merged` (agent, reviewed by Claude) | **22 bugs in downloads, updates, moving books and EPUB files.** Most important: queued chapters lost at start; downloads marked as errors after the network was gone (they now go on by themselves); a chapter counted as saved although its files were not in place; read marks lost when a site changed its addresses; a local manga lost its progress while its storage was missing; moving books that was stopped halfway or failed could lose downloads. Not tried on a phone: losing the network, two EPUB exports in a row, stopped migrations. **Open:** with only paused novels left the notification stays; an incomplete (not empty) chapter list still deletes the missing chapters |
| **J2** (`tsuzuki/j2-readers`) | `done, merged` (agent, reviewed by Claude) | **18 bugs in the readers and listening.** Stop, Pause and the sleep timer at a chapter change; progress while listening; translated chapters read twice; reading time counted for the wrong chapter; Play on a chapter that failed to load. Seen on the S22 (text viewer, Kokoro): play, pause, resume, stop and the change from one chapter to the next. **Not tried:** the web view, the phone voice, the notification's buttons. **Open:** a damaged quotes file loads as empty and is then overwritten |
| **J3** (`tsuzuki/j3-library-tracking`) | `done, merged` (agent, reviewed by Claude) | **15 bugs in tracking, History, Home, Updates, Library and mass import.** Progress on a tracker never goes down; a chapter waiting for a connection is no longer dropped; removing from History works when you leave the screen; "Today" is the same number everywhere and changes at midnight; filters no longer show an empty list. "Select non-pinned" in the duplicate finder could select every copy: solved in L1 |
| **K1** (`tsuzuki/k1-backup-extensions`) | `done, merged` (agent, reviewed by Claude) | **20 bugs in mass import, backups, EPUB files, extensions, JS plugins, translation and book trackers.** Most important: an import that Android starts again found no sources and ended as finished; a stopped manual backup deleted its file; refreshing plugins offline emptied the list; each chapter sent to NovelUpdates could cut the person's notes; adding a novel to NovelList set its chapters to 0. **Not tried with real accounts** (NovelUpdates, NovelList, RanobeDB, Hikka, Suwayomi). **For the owner:** a settings-only backup still holds read books that aren't in the library; RanobeDB counts a series' books as its chapters |
| **K3** (`tsuzuki/k3-quotes`) | `done, merged` (Claude, self-reviewed) | A damaged quotes file is put aside (`….json.damaged-<time>`), and one that can't be read now is not overwritten. The downloader rests when only paused books are left; Resume wakes them. The queue counts what is left. Seen on the S22: about 100 chapters saved from Royal Road and AllNovel, pause and resume of one book, the big Resume button, no notification while paused. **Correction to J1:** downloading had not been tried on the phone when J1 was reported; it has now |
| **K2** (`tsuzuki/k2-webview-pages`) | `done, merged` (agent, reviewed by Claude) | **15 bugs in the manga reader, archives and the web view reader.** Most important: a picture that can't be decoded, a split page of a reloaded chapter, or leaving a chapter while its archive is read could end the app; a reused webtoon page could show the previous picture; "Hide chapter title" removed story text. All 2,547 tests pass. The manga fixes were tried on the S22 with L1. Listening in the web view was tried (play, pause, resume). Open: text in "Find in chapter" is lost when Android closes the app. **For the owner:** with "Hide chapter title" the web view hides the first heading of every level, so a "Scene 2" heading can vanish |
| **L1** (`tsuzuki/l1-keep-one-copy`) | `done, merged` (Claude, self-reviewed; 2,555 tests) | **The duplicate finder always keeps one copy of each book** (owner 2026-12-25). "Select non-pinned" leaves the best copy where no source is pinned: most chapters read, then most chapters. Selecting everything is still possible, for moving to a category, but removing from the library then leaves the best copy of each book untouched; the dialog says so and the message counts what was really removed. A selected book in no known group (after a failed scan) stays too. The plain list ("List all") has no duplicates, so nothing is held back there. Rule in `tsuzuki/library/KeepOneCopy.kt`. Also: a damaged picture says "The image couldn't be loaded", not that a request failed; the page number follows when going back to the second half of a split page; Cancel in the category window stays on one line in Japanese. S22, Japanese, Colour: both quick selections and the removal; manga reader with a broken picture, wide pages with and without splitting, and the long strip with side padding and cropping. **Not checked:** Dot, double pages, the zoom-out setting of the long strip |
| **M1** (`tsuzuki/m1-nothing-lost`) | `done, merged` (Claude, self-reviewed; 2,561 tests) | **Nothing lost when writing stops halfway.** Updating or repairing a JS plugin deleted the old file before the new one was written; now the new one is written first, the old one is moved aside until it is in place, and an interrupted swap is put right at the next start (`tsuzuki/storage/SafeReplace.kt`). The translation queue is swapped in as a whole. A link import that meets an unexpected error is paused and can be resumed, instead of being shown as finished with links left out. EPUB preview: closes the book and deletes its copy also when reading fails, names the file that failed in the app's language, and clears old cover copies. S22: a plugin left aside came back, a cut-off one was repaired, a real update left nothing behind. **Not tried on a phone:** a damaged EPUB, a failing import |
| Q2 | done | Queues and listening. (1) A chapter queued just as the translation run ended stayed waiting: the run now looks once more under the lock of `start()`; the new test lost chapter 542 of 3,000 before the fix. (2) An anime episode asked for again while its files are deleted is saved afterwards (`saveAgain`, `AnimeDownloadQueue.removed`). (3) Shizuku: no helper means an error instead of waiting forever, and the extension being installed is told when the service stops. (4) `novel-speech.js` read quotes and lists twice and skipped text outside paragraphs; checked in `scripts/test-paged-recap.cjs` and on the S22 (web view, listening). Loose text is read but not marked. Unit tests 2,598, 0 failed. Not tried on a phone: 1, 2 and 3. Self-reviewed by Claude. |
| Q1 | done | Upgrade test from 0.2.7 (frozen `database/0.2.7.sql`); both readers' settings reopen on the last tab while the app runs (idea from Tsundoku `4e03de2c4`). 2,596 tests, 0 failed; S22 in Colour: manga sheet, quick novel sheet and "All reader settings". Dot not looked at. Self-reviewed by Claude. Left out: `dbf958e56` (hide the chapter line), too much risk for saved progress. |
| **P1-folders** (`tsuzuki/p1-leftover-folders`) | `done, merged` (Claude, self-reviewed) | **Canceled downloads left their pages behind.** A chapter is saved in a `_tmp` folder until it is complete, and canceling never deleted it. `tsuzuki/download/UnfinishedDownloads.kt` now does, after the stopped job wrote its last page and only if the chapter wasn't queued again. Pausing, errors, renaming or moving the book keep the pages. The reader takes the chapter you open out of the queue and puts it back when you close it: its pages stay until then, and go when you read it to the end or move to another chapter. Folders left by earlier versions, or when Android closes the app right after a cancel, are not cleaned. S22, a manga with about 35 pages a chapter: before, 15 pages stayed after "Cancel all"; after, nothing stays when canceling one chapter or all, and pausing kept its 11 pages. In the reader: a chapter opened at 12 pages went on from them after closing, and one with 23 pages lost them only when moving to the next chapter. Deleting a waiting chapter from the book page: not checked on the phone. 2,594 tests. |
| **O7** (`tsuzuki/o7-github`) | `done, merged` (Claude, self-reviewed) | **What GitHub showed as wrong.** The outdated `upload-artifact` action is replaced (Node 20 warning on every build). The issue "Upstream changes to review" listed changes we already took by hand: `docs/upstream-settled.txt` names the settled ones and `scripts/upstream-report.sh` leaves them out (Tsundoku 68 to 20, Mihon 457 to 234). Add to that file whenever a commit is settled; postponed ones stay out of it. A failed test now prints its whole cause in the online log. `TsuzukiHomeViewModelTest` had the weakness described in O6 and ends its view models too |
| **O6** (`tsuzuki/o6-test-leftovers`) | `done, merged` (Claude, self-reviewed; tests only) | The online build of O4 failed in `ArchivePageLoaderTest` with `UncaughtExceptionsBeforeTest`, which reports what an earlier test left running. The cause was `HistoryViewModelTest`: it took the main thread away while a list was still finishing. Shown by slowing that list down: the old test then gives the same error, the new one passes. **A test that uses `setMain` with a view model must cancel and join its scope before `resetMain`** |
| **O5** (`tsuzuki/o5-list-title`) | `done, merged` (Claude, self-reviewed; 2,590 tests) | **Seeing a book in a source list no longer changes its title once it has chapters here** (`insertNetworkManga` in `mangas.sq`). Lists often show a shortened title, and saved chapters are stored under the title, so those of a book outside the library could look lost. Opening the book still takes the site's title, and moves the files. Seen on the S22 with a renamed book: the list kept its title, opening it brought the site's title back and all saved chapters stayed. For a book outside the library an own title therefore only lasts until it is loaded again |
| **O4** (`tsuzuki/o4-move-queue`) | `done, merged` (Claude, self-reviewed; 2,589 tests) | **A quick move to another source keeps the chapters waiting to be downloaded**: they wait again under the new source once the book is there, or under the old one when its files could not be moved or the job was stopped (`WaitingDownloads` in `tsuzuki/migration/QuickMigration.kt`). Only by tests: a phone check needs one site installed as two sources. Books skipped because the target already has them still lose their queue, as they leave the library. The normal move was not affected |
| **O3** (`tsuzuki/o3-rename-book`) | `done, merged` (Claude, self-reviewed; 2,587 tests) | **Changing a book's title in "Edit info" made its saved chapters, quotes and translations look lost**: they are stored under the title and stayed under the old one. A rename by the site moved only the chapters. All three ways to rename a book now use `tsuzuki/library/RenameBook.kt`, which moves everything and finishes even when the page is closed. Seen on the S22: the fault before the fix; after it, a book renamed while 25 chapters were downloading kept its earlier chapter and got all 25. Quotes and translations only by tests. Files lost by a rename in an older version are found again when the old title is typed back. |
| **O2** (`tsuzuki/o2-open-book`) | `done, merged` (Claude, self-reviewed; 2,583 tests) | **A book page reads its chapters from the database once, not twice**, and no change is missed while it opens. **Chapters waiting to be downloaded stay in the queue when their book gets another title** (from the site, or main and alternative title swapped); they go to the end. Seen on the S22: a book new to the app loaded 2,490 chapters, marking as read and saving a chapter showed at once. The queue after a rename was seen with O3; the speed was not measured again. |
| **O1** (`tsuzuki/o1-speed`) | `done, merged` (Claude, self-reviewed; 2,582 tests) | **Flame graphs and three cuts in background work** (owner asked): the check for saved chapters (26 → 2 % of processor time when a long book opens), anime extensions loaded again on each visit to Browse (gone), one decode per row icon. No change in dropped frames was measured. Saved chapters seen on the S22 with the filter. Not tried: installing an anime extension outside the app while Browse is open. Numbers in `docs/PERFORMANCE.md` |
| **N1** (`tsuzuki/n1-plugin-host`) | `done, merged` (Claude, self-reviewed; 2,578 tests) | **Novel plugin host.** Whether a plugin wants a slash before a path is asked once; when that call was stopped the wrong answer stayed until a restart. A page of a chapter list without chapters is an error (its chapters would be removed). A JavaScript `null` no longer shows as the text "null". Dates: more forms, "12/25/2025" is no longer in 2027, `dayjs` knows "days". `fetchText` uses the encoding the plugin names. Filters can be set back from a plugin's own default. An empty list says "No results found", not `NoResultsException`. Also: the Kokoro client lets go of a dead connection, a failed chapter download asks for new picture addresses, autoplay stops when a stream broke off. Seen on the S22 over Wi-Fi: AllNovelFull from list to reader, AllNovel and Royal Road list and book page. Those three later fixes were only tested by building and the test suite. Owner's screenshot of 2026-12-25 (AllNovelFull, `NoResultsException`): 0.2.6 can't run plugin 2.4.0, needs a release |
| **M2** (`tsuzuki/m2-translation`) | `done, merged` (Claude, self-reviewed; 2,572 tests) | **Translation engines.** Free Google returned the original text when a request failed, and it was saved as a finished translation; now it is an error. It also loaded Google's page again for every text. "Request timeout" applies to all online engines with a key (it was 30 s for the AI ones). AI answers that were cut off are an error that names the setting to change. Gemini: all parts of an answer. Google Cloud: plain text, so line breaks and apostrophes survive. DeepL: valid language names. Ollama: shows its own error. Own service with `{text}`: one request per text, so tags and titles are no longer all the same. Stopping ends the request at once. **Not tried on a phone or with real keys.** Open: the address of "HuggingFace (Free)" no longer answered on 2026-12-25; the engine should be removed or moved to their new service, which needs a key (owner) |
| **H5** (`tsuzuki/h5-size-units`) | `done, merged` (Claude, self-reviewed) | Sizes on Data and storage use the units of the language ("18 Mo"), as everywhere else. On a phone on its side the tiles of More take two lines (board `PhoneSidewaysMain`) instead of being cut off. S22, French, Dot |

Claude reviews, tests on the S22 and merges.

### Codex queue, noon of 2026-12-25 (owner: "Make codex do the work"; take these, in this order)

Worktree `.worktrees/codex-noon`, a new branch from `main` for each card. No adb, no push, no merge into `main`, no deleting, no
downloads, one Gradle build at a time, JDK 21 (see AGENTS.md). Commit on the card branch with the owner as the only author (no
`Co-Authored-By`), the result in the commit message body: what changed, which tests ran with their numbers, what is not checked. Do not
edit `docs/`. If a card can't be finished, commit nothing half-done to it: write why in the final message and take the next card.

| Card | Status | What |
|---|---|---|
| **V2** (`tsuzuki/v2-review`, `a466828d9`) | `done, reviewed, merged` (S22: at 98 %, turned both ways and left the app twice: stays 98 %) | **Review this morning's work for real bugs:** `git log --oneline d79ab00e5..main`, `git diff d79ab00e5..main` without `docs/` and texts. Look hardest at: the place kept when the phone is turned (`NovelScrollView.kt`, `NovelTextPlaces.kt`, `NovelViewer.kt`), progress saved at the wrong moment, page mode (`paged-reader.js`, `reader-chrome.js`: `pageAnchor`, `reflowSize`, the listening bar), pictures that shrink and grow (`NovelIllustrations.kt`), and whether the moved anime code (`AnimeDetailsTopBar.kt`, `AnimeDetailsParts.kt`) does exactly what it did. Fix only bugs you can show with a failing test or a precise sequence of steps; list the rest in the commit body |
| **C2b** (`tsuzuki/c2b-anime-details`, `57141a8f7`) | `done, reviewed, merged` (S22: menu, options, selection, marking, filter, edit; turning not tried) | **Split the rest of `AnimeDetailsScreen.kt`** (803 lines): a small state holder for what the sheets and the episode list share, then the sheets and dialogs, the bottom selection bar and the list each in their own file of the same package. Moving code only: same texts, order, sizes, keys and saved state (`rememberSaveable` must survive a turn as before) |
| **C4** (`tsuzuki/c4-screen-tests`, `7b2b51339`) | `done, reviewed, merged`. Found, not changed: with the Errors filter on and no errors, the list says "No downloads" while Pause/Resume stays | **Tests for Home, More and the downloads screens,** which have none: what each shows for an empty library, one book, many books, anime on and off, and a running, paused, failed and empty queue. Test the state and rules behind the screens with the test tools the project already has; add no dependency. Report bugs you find, don't change behaviour |

Claude reviews and merges. **Claude keeps out of** the files named above until then.

### Codex queue, morning of 2026-12-25 (take these; the "second part" below is taken by Claude's agents)

Own worktree and branch from **`main`**. No adb, no push, no merge, no deleting, one Gradle build at a time (Claude's agents build
too). Commit on the card branch, the owner as the only author. Do them in this order.

| Card | Status | What |
|---|---|---|
| **V1** (`tsuzuki/v1-review`) | `done, reviewed, merged` | **Review tonight's work for real bugs:** `git diff 7381d9400..main` without `docs/` and texts. Look hardest at: data loss (backup fields, `41.sqm`, `excluded_scanlators` with an empty name, update times), crashes, wrong threads, work repeated in composition, the reader's picture code (`FailedPicture.kt`, `NovelIllustrations.kt`, `failed-pictures.js`), `ChapterGroups.kt`, `ReleaseSchedule.kt`, `ExtensionTypeRefresh.kt`, `FilterPreset` favourites. Write a failing test first where that is possible, then the smallest fix, one commit each. List what you checked and found clean in `docs/REVIEW-2026-12-25.md`. No style changes |
| **C1** (`tsuzuki/c1-player`) | `done, reviewed, merged` | **Split `AnimePlayerModel.kt` (1,501 lines) and `AnimePlayerContent.kt` (1,097)** into files by task in the same package, moving code only. No behaviour change, no changed names that settings or backups store, the same tests pass before and after. The player's screen must stay exactly as it is |

**Claude works on** (Codex: keep out): links and reading aloud, volume keys, all `strings.xml`, `docs/HANDOFF.md`, devices.

### Codex queue, second part (Claude is out of usage until 06:40 on 2026-12-25)

Same rules as above, with these changes: branch from **`main`** as it is now (it holds tonight's work), new behaviour is allowed
where a card describes it, and the files a card needs are free to edit. New texts go in all 8 languages. No database change.
Write tests for the logic, run `:app:compileDebugKotlin` and the card's tests, and commit on the card branch. Claude reviews,
tests on the S22 and merges.

| Card | Status | What |
|---|---|---|
| **R1** (`tsuzuki/r1-links`), P3.5 | `done, self-reviewed, merged` | **Links between novel chapters.** Take the idea of Tsundoku `3d4ad134b` (`NovelChapterLinks`): a link in a chapter whose address is another chapter of the same book opens it in the reader; in an EPUB match the file name inside the same `.epub#`, then the place in it. Load through `loadAdjacent(chapter, enteredViaPrevious = true)` so chapters in between are not marked read. **Back** returns to the place the first link was followed from: a small tested class keeps it, progress is not saved while only looking something up, and the place is dropped after two screens of reading on or on moving to another chapter. Register Back in `ReaderActivity.onCreate` before the Compose content, so open panels still close first; the toolbar arrow skips it. Text view: links do nothing today while text can be selected (the default); follow them in `onSingleTapConfirmed`. Links to other sites keep today's behaviour. **Names:** a chapter without a title shows its number (`26b6ca2e2`, text `display_mode_chapter`), for display only, never for download paths; leave out the part that changes a database view |
| **R2** (`tsuzuki/r2-speech`), P3.4 | `done, self-reviewed, merged` | **Reading aloud and pictures.** Keep the picture character U+FFFC in the text and the chunks; swap in a spoken notice ("Picture") only in the string given to the voice, English for Kokoro and otherwise the voice's language. Use the same function in `KokoroPrepareJob`, and stop `ChapterSpeechText` from turning that character into a space, or saved audio no longer matches. A picture that did not load is never read out. "Read from here" starts at the sentence that was chosen: Kokoro at the whole sentence that holds the line, a phone voice also inside a chunk |
| **R3** (`tsuzuki/r3-keys`), P3.9 | `done, self-reviewed, merged` | **Volume keys scroll distance** in the novel reader: one row in the existing reader settings; 0 is "Default" and keeps today's distance in each view, other values are a share of the screen; paged mode still turns one page. Reference: Tsundoku `39ca6ff5b` |
| **T1** (`tsuzuki/t1-texts`) | `done, self-reviewed, merged` | **Missing texts in `i18n/`.** About 190 texts that code uses are missing in each of de, es, fr, ko, pt-rBR and zh-rCN (duplicate finder, translation settings, EPUB compression, database tools, source page loading). Translate them, add them at the end of each file, keep every placeholder and escape, valid XML, LF. Korean: chapter 챕터, extension 확장 앱. Chinese: extension 插件. Portuguese: "novel/novels" (12 old texts still say "romance(s)"). Skip texts that no code uses |

**Not for Codex:** merging, pushing, devices.

## Owner 2026-12-25: Library categories live in the title

The owner found that the category pills took too much of the screen and chose "In the title" from the options shown. Rules:

- **No category bar.** The title names the open category with its count; tapping it lists all categories with counts;
  swiping sideways still changes category (now also for anime). With only the default category the title is "Library"
  (or "Novels" / "Manga" when the libraries are separate) and has no arrow.
- While searching, the search field covers the title, so the categories show as **one** line that slides sideways.
- The media bar is 44 dp instead of 56, and the line with the novel and manga totals is gone.
- "Show category tabs" and "Show number of items" are gone from the display options, because they no longer do anything.
  The stored settings stay for backups and the stock style.

## Owner 2026-12-24 (later): old Browse and Home stay

This overrides the approval below for Home, Browse, the source page, Manage sources and first run. **Do not rebuild those
boards.** Settings, More and Source health stay as built. The withdrawn screens are saved on the branch
`tsuzuki/browse-b-parked` (Codex's version is in the history of `tsuzuki/p2.1`). Checked on the S22 in Dot and Colour, in
Japanese, English and German; 1,998 unit tests passed. The tablet was not connected.
**Owner 2026-12-24, after seeing it: the top is small enough ("Yes").** Leave the Browse and Home layouts alone from here.

## Owner decisions in force

- 2026-12-25: the **duplicate finder always keeps one copy** of each book (card L1).
- 2026-11-13: board 5 `Voices` (`docs/design/boards/fixes-2026-11b/`) is approved as drawn.
- 2026-11-12: the offline natural voice (neural TTS) ships **in 0.1.1** if NT2 passes (lexicon licence, speed, the owner's listening test); otherwise 0.1.1 ships without it.
- 2026-11-12: next release is 0.1.1 without anime; the anime lane is paused until its tag; Codex does the reviews; boards 2026-11b (`docs/design/boards/fixes-2026-11b/`) are approved as drawn; anime-lane implementers may use adb when the lane resumes.

- 2026-11-08: **v0.1 freeze lifted** after the v0.1.0 release. Codex: two lanes (anime, app), cards in Batch S.

- 2026-11-08: **Novel infinite scroll is on by default** (`ReaderPreferences.novelInfiniteScroll`; a saved
  choice is kept). Smoother chapter-end Next chapter → V7.7 in 0.1.1.
- 2026-11-08: **Dot is the default app theme** for new installs, so onboarding starts in Dot (`UiPreferences`
  default; a stored Colour choice and legacy themes → Colour are unchanged).

- 2026-11-07: run Batch R as **two Codex threads in parallel** (lane 1 anime, lane 2 app); tablet novel text
  **capped at ~600 dp, centred** (R17); **no cloud sync** for now (local backups only, R15); dictionary =
  **offline downloadable packs** (WordNet EN, JMdict JA; R13), not bundled in the APK.

- Nav (2026-11-06): HOME · LIBRARY · UPDATES · BROWSE · MORE with plain-word labels; History moves into More and
  Home's recent row (card Q5). Only Colour and Dot themes ship (card Q12). Reader settings follow the batch Q boards.

- Priority: usable, stable, smooth, fast first; then design completion; then Mihon features; then new features;
  anime last (but plan it now). (2026-11-04)
- No full novel/manga split; separate only Tsuzuki-owned code and hooks (2026-11-05, see WORKPLAN Phase 0).
- Owner runs Codex in the Codex app; Claude writes cards here and reviews (2026-11-05).
- Commits authored by the owner only, no co-author or "Generated with" trailers. Commit after review; **no push**
  unless asked.
- Both devices may be used for reversible testing; preview build is the daily/test app; owner's `.dev` data stays
  untouched. Temporary EPUB / Royal Road imports allowed with cleanup.
- Pushed screens follow the Settings boards, not the book palette. Dot "Colour covers" switch defaults on (owner reaffirmed 2026-11-15); grayscale remains selectable.
- Anime native builds via GitHub Actions only; must stay non-GPL (LGPL dynamic libs OK with licences).
- Owner 2026-11-05 (before leaving): push `main` after review — allowed; build the media-types onboarding step
  (novels + manga now); commit the anime spike WIP on its branch; Codex is out of usage, Claude continues alone.
- AppLock PIN, Support us: parked. Release/signing/telemetry: owner-gated (WORKPLAN Phase 7).

## Open questions for the owner


- Anime schema (docs/ANIME_SCHEMA.md Q1–Q8): share `categories` with content_type 3? Aniyomi-compatible backups (proto 500/501)? season columns? watch time in the reading streak? table naming; discard the spike's 36.sqm.
- Still parked: release v0.1 / signing / making the repo public; Firebase telemetry removal before release;
  Support us screen; in-app PIN lock; Import EPUB "off" switch.
- Upcoming (B6) now lists only the selected day's books (board behaviour) instead of every date with "Today /
  Tomorrow" headings; duplicate dialog (B2) taps select and Migrate is a separate button (board behaviour). Say
  if you prefer the stock behaviour.

## Codex queue: Phase 2, easier screens (2026-12-24)

The owner approved the boards ("Yes, with Browse B") and on 2026-12-24 asked that Codex carries on with the building.
Work **only** in the worktree `.worktrees/p2` on the branch `tsuzuki/p2.1`, one card after the other, one commit per
card on that same branch (owner as author, no trailers). Do not touch `main`, do not push, do not use adb: Claude checks
each card on the S22, reviews it and merges it.

Boards: `docs/design/boards/easier-2026-12/README.md` (rules, exact sizes, what each button does) and `png/`. Read the
README and look at the PNGs of a card before writing its code. Dot first, then Colour. The PNGs show made-up books and
numbers: ship real data only. Large libraries, long names, 1.5x text, tablets and foldables must work. No big empty areas.
Transitions stay simple fades (150 ms screens, 100 ms tabs).

| Card | State | What |
|---|---|---|
| P2.2 More | `done` | `b07292271`. Claude self-review (Codex was finished), S22 in Dot and Colour, Japanese |
| P2.1 Settings, Reader, Downloads | `done` | `be5e68556`. Claude self-review. S22: main list in both themes, Reader (Novels, Manga) and Downloads in Dot. Not looked at: slider, page colour and reset dialogs, a search result opening its tab, tablet panes |
| P2.1a Shorter anime download names | `done` | `555ead360`, reviewed by Claude |
| P2.3 First run | `withdrawn` | Goes with the new Home and Browse. Kept on `tsuzuki/browse-b-parked` |
| P2.7 Home | `replaced` | **Owner 2026-12-24: old Home back, only its top made smaller.** The switch, the date and search now share one row on phones. Watch also opened scrolled past its resume card; fixed |
| P2.4 Browse | `replaced` | **Owner 2026-12-24: "I hate the new browse can you revert it back to the old layout and make minimum changes to make it take less space through the top lists."** Old Browse and source page are back. Novels / Manga / Anime sit in the title bar where "Browse" stood; on phones the buttons that no longer fit are in its menu |
| P2.4b Source health | `done` | Reviewed by Claude, S22 in both themes. Opened from the menu of Browse › Sources (novels, manga, anime); a mark beside each used source. A missing page (404/410) or "too many requests" (429) no longer counts against a source, except a missing list page. "Try again" pressed on a site that stayed down; not yet seen on one that recovers |

For every card: write tests for the logic, run `:app:compileDebugKotlin`, the tests of the packages you touched and
`spotlessApply` (keep only its changes in files you edited), add new upstream files to the list in `AGENTS.md`, put new
strings in all 8 locales, then fill in **Result** below and set the card to `review`. Go on with the next card without
waiting. If something is unclear, set `blocked` and write the question here.

**Results**

- **P2.1a.** Shortened five Anime Downloads labels in eight locales using the existing preference widgets. The Wi-Fi row and bookmark deletion still change the same setting, and search uses the shorter titles. Scoped Spotless and 27 settings tests passed, including a switch binding and search regression. S22 and wider layout checks are for review.

- **P2.3.** Home and Browse guide users from adding a list to choosing sources. The picker shows live installable sources and language counts using the existing store and installer flows. Anime keeps the existing trust flow, and Home links to backup restore and EPUB import. Added 21 resource keys in all eight locales. Scoped Spotless, Kotlin compilation and 48 Browse/Home tests passed. Device checks cover each add-list route and the layout in both themes.

- **P2.7.** Split the Home layouts and tiles and verified the split with 13 existing Home tests before changing the screen. The same commit adds the small-library layout, single-cover detail opening, Resume beside the cover, positive-only stats, and real upcoming chapters sized to the available space. The shelf opens at the full-row threshold and portrait Home has bottom padding. Scoped Spotless, Kotlin compilation and 16 Home tests passed. The All chapters action is localized in all eight locales. Device layout review is pending.

- **P2.4.** BrowseB opens the last selected source with a capped source strip, a cached catalogue and a Downloaded only request guard. All sources has a fast-scrolling directory and a sideways preview pane. SourcePage uses search and an overflow above Popular, Latest and Filters. Manage sources links to installs, lists, updates, migration, and available source settings. Source health follows in P2.4b. Added 14 strings across all eight locales. Scoped Spotless, Kotlin compilation and 48 Browse, search, extension and anime catalogue tests passed. Device and live-source review is pending.

- **P2.4b.** Restored the recording changes from `89e1ac9ac` and the decode warning from `9cfc67ed7`. Browse and Manage sources show passive health, with seven-day history, status filters and recovery actions. A source goes down after two consecutive online failures within 24 hours and recovers on success. Book and anime measurements use separate keys in one shared map. Migration 40 adds the saved history. Added 11 localized resource entries in all eight locales. Scoped Spotless, Kotlin compilation and 488 regression tests passed, including the frozen 0.2.6 upgrade, mixed-media attribution and offline failure handling. Live-source and device review are pending.

## Next plan, Phase 1 (Claude, 2026-12-24)

The plan is `docs/PLAN-NEXT.md`, approved by the owner on 2026-12-24 ("Yes, that order"). Claude does the cards itself
("you can take over the codex branches too"), so **every review below is a self-review by Claude**.

| Card | State | Commit |
|---|---|---|
| P1.1 Shikimori sign-in, P1.2 upgrade test | `done` | `815b10e60` |
| P1.6 Trackers, search, no app to open a link | `done` | `f1c10d047` |
| P1.4 Browser details | `done` | `8bc5df4ab` |
| P1.3 Online manga pages | `done` | `d0b1d9322` and the three P1.3 commits after it |
| P1.5 Novel reader | `done` | `969034154` to `0707ec7cd` (8 commits) |
| P1.5b Failed image box | `needs drawing` | Tsundoku `556e7e938`, see below |
| P1.7 Translation | `done` | `4ffa697f8`, `5a03aabb7`, `41b2491e9`, `c7e4abf2c` |
| P1.8 Speed check, C3, C4, C7 | `done` | `a411f9148` |

**Results**
- **P1.8.** Table in `docs/PERFORMANCE.md`. On the S22 only Back from a book missed its limit (about 44 ms, limit 33). Now
  about 33.5 (27–40), still borderline, and `release-gate.sh` was not run. The fix: one shared tracker sign-in flow
  instead of one per page, and `OneLineAutoSize` instead of five layouts per label. Start 299 ms, a book opens in 17 ms,
  long lists are smooth. Novels download at the pace we set (1.1 s a chapter); manga at about 2 pages a second, cause not
  determined, it looks like a rate limit.
  `scripts/perf/journeys.sh` repeats the whole measurement in about 2 minutes.
  **C3:** `case()`, `tileFill()` and `bodyStyle()` live once in `TsuzukiStyleHelpers.kt`; 9 files use them. **C4:** 6 tests for
  Home's data, 2 for the shared flow (Home layout, More and the download queue already had logic tests).
  **C7:** this file went from 932 KB to about 27 KB; everything older is in `docs/archive/HANDOFF-2026-12-24.md`.
  2,006 unit tests pass. Seen on the S22: Library, Browse, About, Settings in Dot (Japanese); Home,
  Browse, More in Dot (German); Home, Library, Browse, More, Settings, About in Colour (German). Not opened: the other
  screens that use the shared helpers (book notes, library queries, what's new, duplicates, source priority, language).
  Seen in German, not caused here: About breaks "Open-Source-Lizenzen" inside the word, and in Colour the Anime pill in
  Browse is cut at the right (the row scrolls).
- **P1.1/P1.2.** Shikimori's answer without `created_at` is accepted and the time is filled in. The upgrade test opens a
  filled 0.2.6 database (`app/src/test/resources/database/0.2.6.sql`). It starts to matter with the first migration
  numbered 40 or higher. Our migrations 36–39 have shipped and differ from Tsundoku's: never renumber or replace them.
- **P1.6.** Trackers keep the status they set while syncing, Kavita signs in again for each server, a MangaUpdates wish
  list entry counts as unread, two sources with the same name and language both show in global search, Up works in a
  reader opened from a notification. `tsuzuki/StartOrToast.kt` says so when no app can open something. `e373188ca`: only
  the tracker search list could repeat a key; the other hash keys can't.
- **P1.4.** The app's browser now sends the same details as Chrome of that version, and uses the source's own user
  agent. `e79a47ef5` (third-party cookies everywhere) was **left out on purpose**: they stay on for tracker sign-in only.
- **P1.3.** Mihon's four commits need its newer loader, so the ideas were fitted to ours in `HttpPageLoader.kt`: the page
  being read loads at once, loads far from it are dropped and wait at the back, a dropped picture stops within
  milliseconds instead of at the 10 second timeout. Novels load as before. Tests: `HttpPageLoaderTest`,
  `GetImageCancelTest`.
- **Phone check:** S22, Dot, no crashes. Release build: an online comic on a limited connection (about 100 KB/s) jumped from page 1 to
  page 28, and the picture was there within 3.5 seconds. Debug build: an online novel opened and went to its next
  chapter; its site opened in the app's browser. No screen changed its look, so Colour was not repeated.
  Evidence: `app/build/review-evidence/p1/`.
- **Not checked:** real Shikimori and Bangumi accounts (owner, P0.3); two sites that fail today (owner names them);
  the tablet.

- **P1.5.** Lazy pictures appear, a failed chapter can be retried or edited, paged mode no longer cuts lines or shows
  the next column, saved pictures are written whole, footnote links jump inside the chapter and web links open in the
  browser, chapter pictures load through the app's own connection and are kept. Tsundoku's cleaner
  (`HtmlUtils.sanitizeForRender`) replaced our `NovelActiveContent.kt`; its tests now cover the new one.
  Two faults of our own, found on the S22 and fixed: Retry was hidden behind the listening bar, and a lost connection
  was described as a changed site layout.
- **P1.7.** A translation that stops carries on where it left off, local novels can be translated at once, translating
  every downloaded chapter asks first and says how many, and the app says when translation is off. OpenAI and DeepSeek
  now get the model name they need; models can be picked from the server's list. A failed list shows our own message,
  because the server's reply can repeat part of the key.
- **Engine id 5** was shared by HuggingFace and SYSTRAN, and the app always ran HuggingFace. SYSTRAN keeps 5,
  HuggingFace is 12. `HuggingFaceEngineIdMigration` (version 33) moves a reader who has no SYSTRAN key. **The next
  release must be versionCode 33 or higher, or it won't run.** Restoring an older backup with id 5 selects SYSTRAN.
- **Tests after P1.5 and P1.7:** app 1,801, domain 106, core/common 30, 0 failures.
- **Phone check, P1.5:** S22, debug build, Dot, no crashes: Retry in both readers, pictures from two other hosts, an
  in-page link, a web link and Back. Evidence: `app/build/review-evidence/p1.5/`.
- **Phone check on a release build (S22, `claudeqa`, no crashes):** a stand-in translation server on the PC answered as
  Ollama and as an OpenAI-style service. The model list, the picker, the failure message and the engine test work, and
  the chosen model name arrives. The settings were seen in Dot and Colour. A novel opened; with the connection cut, the
  next chapter showed Retry after 30 seconds, and Retry loaded it once the connection was back. It said
  "taking too long" there, because the app was waiting on a connection it already had. Started offline, it says within
  2 seconds that the source can't be reached.
- **Phone check, translating chapters (S22, debug build, Dot):** the app asked before queueing 10 chapters. The server
  was made to fail after the first 50 paragraphs of chapter 1 and the app was closed; after reopening it went on from
  paragraph 51 and saved all 176 in order. Paragraphs 101 and 151 lacked the test tag only because the stand-in put it
  on the prompt's label line. A local novel translated straight away and offers no "delete download".
  Evidence for both: `app/build/review-evidence/p1.7/`.
- **Seen on the way, not changed:** opening a chapter whose source isn't installed waits 5 seconds, then closes the
  reader with a short message. With a filter on and no books, the Library is empty without saying why (Phase 2).
- **Not checked, P1.5/P1.7:** a real translation service (needs a key), paged mode, editing after a failure and a book
  with real footnotes on a device, the tablet.

**P1.5b, failed image box.** `556e7e938` shows a message in place of a picture that failed. It changes 32 files, has 11
conflicts and adds something new to look at, so it needs a drawing in Dot and Colour and the owner's approval first.
Later Tsundoku reader commits not taken yet: `17e4bd6a1`, `50956d8ed`, `7416ecf85`, `3d4ad134b` (links to the novel's
own chapters open in the reader), `4312d1317`.

## Phase 2 drawings (Claude, 2026-12-24) — approved by the owner 2026-12-24, with Browse B

`docs/design/boards/easier-2026-12/README.md`: Settings, More, first run and Home (P2.1, P2.2, P2.3, P2.7) in Dot and
Colour, for phones, an open foldable, tablets and a phone on its side ("Consider other tablet and phone formats too").
**Owner 2026-12-24: "Yes, with Browse B"** (Settings, More, first run, Home, Browse and Source health). `BrowseB` is the landing
page; `BrowseAMany` is only the page behind "All". Claude builds them. Found while drawing:
`TabletPortraitHome` gets no bottom padding for the pill, so its last row can sit under the pill on an upright foldable
or a sideways phone; it goes with P2.7.

Owner on the first drawings: "I dont like the browse and source page" and "Also source health feature is not built yet".
Browse, the source page, Manage sources and Source health are redrawn (P2.4) with two versions of Browse to choose from.
Then, on the second set: "Did you think about scalability while maming this and also all of these take to much of unwanted
screen space". All boards were redrawn smaller and Browse, Manage sources, Add sources and Source health with 48 to 214
sources. The rules are at the top of `docs/design/boards/easier-2026-12/README.md`; approved with the screens.
Last: "Considee the style too". The compact screens had become plain rows, so the look of the first boards is back (tiles, large Doto and
serif titles, dot strips, dark red problem tile, one filled tile); see "Style" in that README.

## Batch T — Codex reviews Codex (owner 2026-11-08; Claude is out of usage) — read this first

Owner decisions (2026-11-08): **a Codex review thread does Claude's review job**: it may merge passed cards into
`main` locally (owner as sole author, no trailers, **no push**) and may use adb on the tablet `R52Y90HA77L` and
the S22 `RZCWA139X1X` (**never** the owner's phone `R5GL23ZYE1V`). The implementer lanes (Batch S lane 1 and 2)
are unchanged: they still commit only on `tsuzuki/<card>` and never touch `main` or adb.

**Review lane prompt:** `Read AGENTS.md and docs/HANDOFF.md. You are the review lane: do the first RV card that is
ready, then the next.` A reviewer never reviews a card it implemented in the same thread.

**How a review card runs (every RV card):**
1. Claim it (`codex-working`, worktree `.worktrees/<rv>`, date). Worktree from current `main` on branch
   `review/<rv>`; copy `local.properties`.
2. For each card in the RV card's list, in order: `git merge --no-ff tsuzuki/<card>`. Conflicts in
   `docs/HANDOFF.md`: keep `main`'s text and copy in only that card's status line + Result. Conflicts in string
   files: union (keep both keys; duplicates → keep one). Any other conflict you can't resolve in a few lines →
   `git merge --abort`, the card fails review ("needs a rebase on main"), go on.
3. Checklist per card (WORKPLAN §0.5 items 1–7): `git diff --stat main...tsuzuki/<card>` stays inside the card's
   files; upstream files have only a small hook (no re-indent, no stray Spotless; restore with
   `git show main:<file> > <file>`), and each new upstream file is added to the AGENTS.md "already touched" list;
   tokens + `MaterialTheme.typography` only; Dot uppercase + red only; real data only; no blocking on main,
   `CancellationException` rethrown, no swallowed errors without a log; strings in all 8 locales with the same
   placeholders. Read the whole diff, not only the Result.
4. Build the merged branch once: `:app:assembleDebug :app:assemblePreview :app:testDebugUnitTest`. Gradle limit:
   at most two builds at once across all threads; on a daemon OOM, wait and rerun.
5. Devices (AGENTS.md "Test on devices"): install the **preview** APK on the tablet and the S22; Dot first, then
   Colour; follow each card's "Claude device check" list; save screenshots to
   `app/build/review-evidence/<rv>/<card>-<device>-<what>.png` and look at them; `logcat -d -b crash` must be
   empty. Before a card that changes data (backup, migrations, library classification), export an in-app backup
   first and restore it after. Anime is hidden in preview: check anime with the **debug** APK on the S22 only, after
   an in-app backup of the `.dev` app (restore if anything changed). If the screen isn't what you expect (owner
   using the device, system picker, permission dialog), don't tap through it: skip that check and write it down.
   Leave the tablet on Dot Home; `svc power stayon usb` on both.
6. Verdict per card, written in that card's section as `Review (Codex RV, date):` with pass/fail, findings as
   `file:line — what`, test counts and evidence paths.
   - **Pass:** small fixes (stray formatting, a missing locale string, a missing AGENTS.md line, an upstream
     re-indent) go in a separate commit on the review branch, `review: <card> <fix>`. Card → `done`.
   - **Fail:** `git revert -m 1` that merge on the review branch (or never merge it); card → `blocked` with the
     findings; add a fix card `<card>-F` (`ready`, same lane, T2/T3) right under it, listing exactly what to change.
7. When every card in the list has a verdict: `git merge --ff-only review/<rv>` from the main worktree (if `main`
   moved, merge `main` into the review branch, rebuild, then fast-forward). Add one log entry (newest first:
   cards merged, cards failed, test counts, evidence folder), set the RV card `done`, update the status table in
   `docs/design/README.md`. No push. Delete the review worktree, keep the branches.

## Device and data notes (things that bit us)

- Preview app id `io.github.manojx2005.tsuzuki.debug`, not debuggable → no `run-as`; back up with the in-app
  backup export. Debug app `…tsuzuki.dev` is debuggable (binary restore: `adb push` to staging + `run-as cp`,
  verify SHA-256; never pipe binaries through stdin).
- Git Bash mangles `/data/local/tmp` → use `MSYS_NO_PATHCONV=1` or call adb from Python.
- Long strip: the transition card only appears with "Always show chapter transition" on (it is on in the preview
  copy) or while the neighbour chapter loads; reading to a chapter end marks it read.
- Update check logs HTTP 404 while the repo is private (expected).
- `spotlessApply` per file only (`-PspotlessIdeHook=<absolute path>`), twice.
- Long Windows paths: use `git -c core.longpaths=true` for worktrees.

## Archive

Everything written here before 2026-12-24 is in `docs/archive/HANDOFF-2026-12-24.md`, word for word, with the headings
it had. Search there for a card id, for example `git grep -n "AP5" docs/archive`. The parts other files refer to:

| Heading in the archive | What it holds |
|---|---|
| Codex queue | every card up to 0.2.2 with its result; Batch S, Batch Q, Batch R, Batch AY, the anime lane |
| Batch SM — smoothness | motion and smoothness decisions (the boards are in `docs/design/boards/motion-2026-11/`) |
| Batch AP — anime parity for 0.2.2 | anime parity cards and reviews |
| Whole-app check; Codex: finish the anime gaps | results from 2026-12-24 before Phase 1 |
| Current state …, Previous … | one checkpoint per release or work day |
| Log | entries up to 2026-11-22 |

When a phase below is finished and merged, move it to a new file in `docs/archive/` as well, so this file stays short.
