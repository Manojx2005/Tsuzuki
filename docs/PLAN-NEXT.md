# Next plan: easier to use, more complete, easier to maintain

**Approved by the owner on 2026-12-24, in this order** ("Yes, that order"): fixes, then ease of use, then new features.
Cards are copied into `HANDOFF.md` when they start, and only that copy counts. Drawings for changed screens still need
the owner's approval first.

Owner's request: "make a plan to make the overall app better and more easier to use while implementing the new features
from mihon and aniyomi to make the app perfect and make the codebase better".

## In short

1. **Finish the anime work first** (AG1–AG4), then review, check on the phone and merge it.
2. **Fix what is broken today.** The clearest one: Shikimori sign-in probably fails right now.
3. **Make the app easier to use.** Fewer places to look for a setting, Settings reachable without scrolling, a clear
   first step for new users, simpler Browse and Library filter screens.
4. **Add the missing features**, in small groups, only ones checked to be really missing.
5. **Clean up the code** a little in every phase, so new features get cheaper instead of riskier.

Order follows the owner's standing priority: stable and fast, then design, then Mihon features, then new features.
Each phase ends in something that can be released on its own.

| Phase | What you get | Suggested release |
|---|---|---|
| 0 | Anime features finished | 0.3.0 |
| 1 | Broken things fixed, safe updates | 0.3.1 |
| 2 | Easier to use | 0.4.0 |
| 3 | New features from Mihon, Tsundoku and Aniyomi | 0.5.0 |
| 4 | Bigger Tsuzuki-only features | later, chosen by the owner |
| C | Code clean-up | alongside 1–3 |

## What was checked

- **Code:** Tsuzuki on `tsuzuki/anime-gaps`; Mihon `f0c8ccac1` (2026-12-23); Tsundoku `3e68a1bd3` (2026-12-23); Aniyomi
  `9741444` (2026-09-14, still its newest).
- **A commit missing from our history is not a missing feature:** many were copied by hand. Every item in Phase 3 was
  searched for in our code and in `UPSTREAM.md`. The implementer confirms once more before starting.
- **Screens:** only More and Browse were seen in the newest build (S22, Dot, Japanese). Items marked *confirm* come from
  code or older screenshots.
- **Already in the app, so not in this plan:** the Mihon download speed-ups and Cloudflare fixes, time format setting,
  auto scroll, content warnings, skip an app version, dictionary, find in chapter, widgets, reading streak,
  reading time estimates.

---

## Phase 0 — finish the anime work

| Card | What | Who |
|---|---|---|
| P0.1 | AG1–AG4 as written in `HANDOFF.md` | Codex |
| P0.2 | Review the branch, check on the S22 (Dot, then Colour) and the tablet, merge into `main` locally | Claude |
| P0.3 | Real sign-in test of Shikimori and Bangumi | Owner, after P1.1 |

Nothing else starts in the main folder before P0.2, because the branch holds work that exists nowhere else.

## Phase 1 — fix what is broken, make updates safe

**All cards built, 2026-12-24 and 2026-12-25.** Open: signing in to Shikimori and Bangumi, which needs the owner.

**State 2026-12-24:** P1.1 to P1.8 are done by Claude (results in `HANDOFF.md`). From P1.5, the message for a failed
image is now its own card, P1.5b, and needs a drawing first. C3, C4 and C7 went with P1.8.

| Card | What you will notice | How | Risk | Who | Done when |
|---|---|---|---|---|---|
| **P1.1** Shikimori sign-in | Signing in works again, for books and anime | Mihon `f7f294511`: Shikimori stopped sending `created_at`, which our `SMOAuth.kt` still requires. Keep `@EncodeDefault`, otherwise the saved time is lost and the login never seems to expire | Low | Codex | Test with an answer that has no `created_at`; owner signs in |
| **P1.2** Upgrade test | Nothing; it protects your library | A test that opens a filled 0.2.6 database and upgrades it. Needed before any card that changes the database | Low | Codex | Books, anime, shelves, history and tracking all survive |
| **P1.3** Online manga pages | The page you open loads first; jumping around no longer leaves pages stuck | Mihon `876d56740`, `a7674290f`, `d967fe5dc`, `e1f0f8f10`, as one group | Medium | Codex | Fixture server test for order and cancel; S22 with a slow connection |
| **P1.4** Sites that block the app | Fewer endless checks and failed logins in WebView | Mihon `da5817e23`, `f61a205ed`, `32c9e5bd5`, `f6e731777`, `e79a47ef5` together. We already send some browser details; third-party cookies are only on for tracker login | Medium | Codex | Header tests; owner names two sites that fail today and we compare |
| **P1.5** Novel reader fixes | Lazy images appear, a failed chapter can be retried, a failed image shows a message | Tsundoku `1db4804fa`, `98af045a4`, `556e7e938`, `48d33de17`, `c0668e425`. Compare with our `NovelActiveContent.kt` first | Medium | Codex | Fixture chapters in both readers, scrolling and paged |
| **P1.6** Small crash and tracker fixes | Fewer crashes when no app can open a link; trackers show the right state | Mihon `ad4e9ed01`, `e373188ca`, `77bc46ca2`, `5d37d5bea`, `09a68402a`, `26358d517`, `2d8f0075d`, `42edc14e3` | Low | Codex | One test per fix where possible |
| **P1.7** Translation fixes | Bulk and repeated translation finish properly | Tsundoku `dcf726f29`, `df4c5bf57`, `0a1ba2e2f` | Low | Codex | Existing translation tests plus one per fix |
| **P1.8** Speed check | Numbers, so we know where to work | Measure start, tab changes, book page, long lists and downloads on a release build. The last start-up change (2026-11-21) reached a 433 ms median but failed its gate because results varied too much, so its main part was not merged | Low | Claude | Table in `PERFORMANCE.md`; a new card only for a real miss |

## Phase 2 — easier to use

**Start with P2.0.** The rest is a list of likely problems, ordered by how sure I am.

| Card | Problem seen | Proposal | Board |
|---|---|---|---|
| **P2.0** Walk through five jobs | We guess where people get lost | On the S22, count taps and scrolling for: first setup, find and add a title, continue reading or watching, change a reader setting, save chapters. Same five again after Phase 2 | – |
| **P2.1** Settings in fewer places | 16 entries with anime on. Reader and Downloads are each split in two, and five screens hold roughly 44 to 48 rows | One **Reader** entry (Novels / Manga inside) and one **Downloads** entry (Novels / Manga / Anime inside), as the approved board already shows. Common options first, the rest under "Advanced options" on the same page. Search still finds everything | Settings, SettingsReader: matches. The "Advanced" fold needs a drawing |
| **P2.2** Settings without scrolling | In More, Settings is cut off below a full-width History tile and tall, mostly empty tiles | Move Settings up and make tiles shorter; show a useful number on a tile only when we have a real one | More: the board also puts Settings low, so this needs a new drawing |
| **P2.3** Clear first step (**withdrawn 2026-12-24 with the new Home and Browse**) | A new install has no source lists. The empty Home talks about "300+ sources" but doesn't say one must be added first (*confirm*) | Empty Home and Browse explain it in one sentence, with one button to add a source list and one to restore a backup or open a file. The app still ships without any list and suggests none | LibraryEmpty: needs new text and a small drawing |
| **P2.4** Calmer Browse (**withdrawn 2026-12-24: old layout stays, only a smaller top**) | Two rows of selectors plus three icons sit above the search box, and with few sources the same one appears twice | Hide "recently used" when the list is short; put rare actions behind one menu button **Redrawn 2026-12-24 with the source page, Manage sources and Source health; approved 2026-12-24 with Browse B: `docs/design/boards/easier-2026-12/`** | Browse, BrowseManga: compare first |
| **P2.5** Simpler Library filter | Search options such as "search by URL" and "regular expressions" sit under the everyday filters | Keep everyday filters; move search options to the search bar | LibraryDisplay, LibrarySearch: compare first. **Done 2026-12-25**, with the categories moved into the title (owner) |
| **P2.6** Same action, same place | Books and anime grew separately, so menus and names can differ (*confirm*) | One table of actions for novel, manga and anime (add, continue, save, mark, track, share, filter, select). Fix every difference without a reason | Existing boards. **Done 2026-12-25**, table in `design/ACTIONS.md` |
| **P2.7** Useful Home for small libraries (**withdrawn 2026-12-24: old layout stays, only a smaller top**) | With one book, Home shows "0 new", "0 minutes" and "shelf 0" (*confirm*) | Hide tiles that would only say zero; use the space for the next thing to read or watch | Main: needs a drawing |
| **P2.8** Accessibility | The earlier check was done from code only | TalkBack, largest text, and one-handed reach on the S22 and tablet, both themes | – |

**P2.1, P2.2, P2.3, P2.4 and P2.7 change approved designs or add to them.** I draw them first in Dot and Colour, you approve,
then they are built. Animations stay as simple as they are now.

## Phase 3 — features really missing

**P3.0 decides how we take Tsundoku's work.** A trial merge that changed no files gave:

| | Changes | Files in conflict |
|---|---|---|
| Everything in Tsundoku today | 72 | 209 |
| Only up to just before it took in Mihon 0.21.3 (`080ad34e2^`) | 64 | 50 |

**Decided 2026-12-25: no full merge.** Tried again on the night's `main`, 68 files conflict, one of them a database migration we
already shipped (`36.sqm`). The groups below and the single fixes in `docs/UPSTREAM.md` are taken one by one instead. Two of
Tsundoku's reworks are left out on purpose for now; they are listed there with the reason.

| Card | Feature | From | State today |
|---|---|---|---|
| **P3.1** Tracking | Comick tracker; pull watched progress into the library; offer tracking when adding a show | Mihon `039138ce9`; Aniyomi | Built 2026-12-25, except Comick: it needs the owner's own registered client. The offer and the pull are not tested with a real account |
| **P3.2** Smarter updates | Better guess of the next chapter date (weekly and monthly patterns); sources with most entries first | Mihon `292381662`, `ba4481525`, `b8070cdc9` | Built 2026-12-25, without a database change |
| **P3.3** Find things in Browse | Favourite filter presets as chips; search inside long filter lists; update only the open tab's type | Tsundoku `0631e73ae`, `b05f4a72c`, `866c9e968` | Built 2026-12-25; presets and filter search checked on the S22 |
| **P3.4** Reading aloud | Start from the line you touch or the first line you see; say when there is a picture | Tsundoku `792e701f4`, `50956d8ed` | Built 2026-12-25 and checked on the S22 with the Kokoro voice; Play also starts at the text on screen. The web view skips pictures without a word. Not checked: the phone's own voices |
| **P3.5** Novel links and names | Links to other chapters open in the reader; links inside a chapter scroll; "Chapter 12" for chapters without a name | Tsundoku `3d4ad134b`, `de1b6cbbf`, `26b6ca2e2` | Built 2026-12-25 and checked on the S22 in all three reading modes. Updates still shows a chapter without a name as blank |
| **P3.6** Chapter lists | Hide chapters without a translator group; small picture beside a chapter | Mihon `e973d060d`, `2cf5477dd` | Hiding is built. Picture: drawn, not built; needs one addition to the source interface, not P3.8 (`UPSTREAM.md`, 2026-12-25) |
| **P3.7** Preview while seeking | A small picture above the seek bar, when the source offers it | Aniyomi #2343 | Built 2026-12-25; checked on the S22 in landscape only |
| **P3.8** New extension format 1.7 | New manga extensions keep working | Mihon `f8d0357e2`, 103 files | **Wait.** Keiyoushi still says 1.6 and uses 1.7 members one by one where the app has them, so check its `AppSupport.kt` monthly, not only the version |
| **P3.9** Keyboard and mouse | Ctrl + wheel zoom; choose how far volume keys scroll in novels | Mihon `9668cbaf6`; Tsundoku `39ca6ff5b` | Both built 2026-12-25. Volume keys checked on the S22; the zoom needs a mouse to check |

## Phase 4 — bigger ideas, only if you want them

These are on approved boards but not built. Each needs its own small plan.

| Idea | Why it would help | Size |
|---|---|---|
| **Source health** | Shows when a site is down and offers to move the affected titles. I would do this first, since you reported sources failing | Medium |
| **Merge sources** | One title, several sites; gaps filled from another site. Plan and drawings of 2026-12-25: `PLAN-MERGE-SOURCES.md`; waits for the owner | Large, changes the database |
| **Sync between devices** | Phone and tablet stay together. You decided against it for now on 2026-11-07 | Large |

## Phase C — better code

Rules: one file per card, no behaviour change, tests first, never mixed with a feature. **Only Tsuzuki's own files.** The
large files from Mihon and Tsundoku stay as they are, because splitting them makes every future update harder.

| Card | What | Why |
|---|---|---|
| **C1** | Split `AnimePlayerModel.kt` (about 1,450 lines) and `AnimePlayerContent.kt` (about 1,070) by job: playback, tracks, gestures, sleep timer | Most new anime work lands here. **Done 2026-12-25** (Codex) |
| **C2** | Split `AnimeDetailsScreen.kt` (about 930) and `TsuzukiHomeScreen.kt` (about 1,170) into sections | Needed before P2.7 |
| **C3** | One shared copy of small style helpers. `case()` alone is written again in 8 files | Theme changes in one place. **Done 2026-12-25** (`case()` and `tileFill()`; five tabs pixel-identical before and after in both themes) |
| **C4** | Tests for Home, More and downloads screens, which have none | Phase 2 changes exactly these |
| **C5** | Look at the 22 places in our code that ignore an error silently; log or show the ones that matter | Problems become visible. **Done 2026-12-25** |
| **C6** | One shared list of rules where books and anime do the same thing (shelf include/exclude, what may be deleted, next unread) | Stops the two from drifting apart again |
| **C7** | Shorten `HANDOFF.md` (about 920 KB): keep current state, decisions and open cards; move the rest to `docs/archive/` | Every session starts faster. **Done 2026-12-24** |
| **C8** | List old logs and screenshots in the main folder (about 320 untracked items), 64 worktree folders and about 330 branches, then delete only what the owner approves | Clearer folder, more disk space |
| **C9** | Weekly: run `upstream-report.sh`, pick a few safe fixes, note them in `UPSTREAM.md` | Never fall 200 conflicts behind again |

C3, C4 and C7 go well with Phase 1; C1, C2 and C6 before the Phase 2 and 3 cards that touch the same files.

---

## Safety rules for every card

1. **Database.** Our upgrades 36 to 39 are already on people's phones and are *different* from Tsundoku's 36 to 39. Never
   renumber or replace them. Anything taken from upstream becomes a new file from 40 on, written for our tables, and ships
   with the code that needs it. Example: Tsundoku's 37 doubles tracker scores, so running it twice or without its code
   corrupts them.
2. **Owner decisions stay:** simple transitions and no custom Back animation; two themes; no source lists in released
   builds; no torrents, casting or Lua buttons; no push or release unless asked.
3. **Design:** Dot first, then Colour. No board means a drawing and approval first.
4. **Text:** in all 8 languages. Real data only.
5. **Testing:** all unit tests, then a release build on the S22, plus the tablet when connected. Smoothness is judged on
   release builds only. The owner's phone is never used without asking.
6. **One thread per set of files.** Claude reviews, Codex builds, as in `WORKPLAN.md`.

## Not now

- **Mihon's new foundations** (Metro, Navigation 3, the reader rewritten in Compose, the high-quality renderer). They
  replace parts Tsuzuki is built on and would cost more than everything above together. Look again when Tsundoku has
  taken them in.
- **Predictive Back animations**: against the simple-transitions decision.
- **Jellyfin for anime**: needs a server to test with.

## Owner decisions

1. Is the order right: fixes, then ease of use, then new features?
2. May I draw the four changed screens (Settings, More, first run, Home) for approval?
3. Should Source health be the first bigger feature?
4. After I list them, may old logs, worktrees and branches be cleaned up?
