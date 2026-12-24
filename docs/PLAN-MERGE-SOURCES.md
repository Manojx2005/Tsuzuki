# Merge sources: one title, several sites

Plan written 2026-12-25. **Nothing here is built or approved.** Pictures:
[docs/design/boards/merge-sources-2026-12/](design/boards/merge-sources-2026-12/README.md) (drawn, not approved).

## 1. The short answer

**Don't build the full merge now. Build one small part first: when a chapter fails, offer to read it from another site.**

- A site that dies is already handled: Source health tells you, and Migrate moves the title.
- Merging only adds something in two cases: **a few chapters are missing** on your site, or **one chapter is broken** there.
- We don't know how often that happens in your library. Counting it first costs little and decides the rest.

| Choice | Dead site | One broken chapter | Missing chapters | Size and risk |
|---|---|---|---|---|
| A. Leave it: Migrate and Source health | Yes | No | No | None |
| **B. "Read from another site" (recommended first)** | Yes | Yes | Yes, by hand | Small, no database change |
| C. Linked sites, filled in for you | Yes | Yes | Yes | Large, changes the database |
| D. Bring back the earlier version (R14) | Yes | Partly | Separate list only | Medium, never tested on a device |

B is useful alone, so you can stop there. C is worth building only if the count in step 0 shows real gaps.

**One thing to correct.** The old handoff says merge sources (card R14) is "done, fully in main". It isn't in the app. It
was built on 2026-11-09, then taken out again (commit `451168815`) because there was no second real site to test it with.

## 2. What you would see

**B, the small version**
1. A chapter doesn't load. The error tile gets one more button, "Read from another site" (`chapter-failed.png`).
2. It opens the search that Migrate uses, with the title filled in. You choose the book and the chapter opens there.
3. In the chapter list, the row "Missing 2 chapters" gets a "Find" button that does the same (`book-chapters.png`).
4. The app doesn't remember the second site. What you read there counts for that site's copy, not for your title.

**C, linked sites**
1. On a title, choose **Merge sources**, then "Add another source", and pick the same book on another site.
2. The app compares both chapter lists and shows what the second site fills (`merge-sources.png`).
3. Missing chapters appear in your normal list, in the right place, with the other site's name below them.
4. A failed chapter offers "Read from (site)" straight away, with no search.
5. The Library still shows **one** title, with one cover and one set of trackers.

Browse, Home and the Library keep their layout.

## 3. How the app knows two chapters are the same (C)

**First it checks that the book is the same.** It compares the chapters both sites have. If the numbers match but the names
don't, or one site is always one number ahead, it says so and fills nothing until you decide.

| Case | What happens |
|---|---|
| Same whole number on both sites | Same chapter |
| Number missing on the main site, found once on the second | Filled in |
| Extra or half chapter (12.5, side story) | Not filled. Listed under "to check" |
| Split chapter (12 on one site, 12.1 and 12.2 on the other) | To check |
| No number (Afterword, Notice) | To check |
| Numbers restart in each volume | Filled only if both sites name the volume. Otherwise to check |
| Same number twice, from different translator groups | The group you read most in this title, otherwise to check |
| A group you have hidden | Stays hidden |
| Locked or paid chapter on the main site | Not a gap, so not filled |

**When unsure, the app never guesses.** The chapter waits under "to check" (`check-chapters.png`), nothing is marked as read,
and your choice is remembered. A wrong chapter in the right place is worse than a gap.

## 4. Which site comes first (C)

- Number 1 is the **main site**. It gives the cover, the description and every chapter it has.
- Number 2 and lower only fill what is missing. If two sites have a missing chapter, the higher one is used.
- Drag to change the order. Dragging a site to number 1 asks first, because this is the same as Migrate. The old main site
  then stays as number 2.

## 5. What happens to everything else (C)

| | What you get |
|---|---|
| **Read marks** | A filled chapter counts for your title. If the same chapter is on both sites, finishing it on one marks it as read on both. Position inside a chapter is not copied, because pages and text differ |
| **Next and Previous** | First version: you stay on the second site until you go back to the title. A later step makes Next return to the main site |
| **Unread number** | The title's page counts filled chapters. The number in the Library, and the Updates tab, show only the main site until step 6 |
| **History and Resume** | One entry, under your title. Resume opens the next unread chapter from any of its sites |
| **Trackers** | One record, on your title. Filled chapters move it forward too |
| **Downloads** | Files stay in each site's own folder. In the first version, "Save all", EPUB, translation and search inside chapters use only the main site |
| **Updates** | The main site is checked as today. The second site is checked only if there is a gap or the main site failed, at most once a day per title |
| **Notifications** | One per title. A chapter that was filled earlier and later appears on the main site is not "new" again |
| **Main site gets the chapter later** | The main site's chapter is shown and keeps the read mark |

**If a site dies**
- Second site: its chapters stay in the list. Unsaved ones show the normal error. Source health already warns you.
- Main site: your list stays, failed chapters offer the second site, and you can make the second site number 1.

**If you remove a second site**, its filled chapters leave the list. Your read marks and saved files are kept, and come back
if you link it again. A short message offers Undo.

**If you remove an extension**, the link stays and its chapters say the source is not installed.

## 6. Books first, anime not now

Novels first, then manga with the same rules. **Anime: no.** Its data is separate, one site often already has several
servers for an episode, and versions differ in length, so your position and the skip times would be wrong. Sub and dub would
also mix. Look at it again only if books work well.

## 7. Steps

You can stop after any step and keep what you have.

| Step | What | Stop or go on |
|---|---|---|
| **0** | Count gaps in your library from a copy of a backup, on the computer. Nothing leaves it. The count is an upper limit (some gaps are only odd numbering, or missing everywhere) and can't show broken chapters | Few gaps: stop after 2 |
| **1** | Migrate also keeps your reading history. Today it stays behind with the old copy. Useful whatever you decide | |
| **2** | **B**: "Read from another site" and "Find" | Good place to stop |
| **3** | The matching rules, as tested code with no screen | |
| **4** | The database table, backup, and the Merge sources screen | Test build only |
| **5** | Filled chapters in the list, read marks, history, trackers, updates | First real version |
| **6** | Next and Previous across sites; saving filled chapters; unread number in the Library; Updates tab; manga | Only if you miss it |

Steps 4 and 5 go into a release together. Before that they need **a title you really read on two real sites**. Missing that
is what stopped the first version.

## 8. Questions for you

1. **How far?**
   a) Count first, then build steps 1 and 2, then decide (recommended). b) Go on to linked sites whatever the count says.
   c) Don't build any of it.
2. **If linked sites are built: may the second site also give newer chapters?**
   a) Only gaps (recommended: fewer requests and no duplicate news). b) Also newer chapters.
3. **Which title do you read that exists on two of your sites?** Needed for testing before step 5. If there is none, stop at
   step 2.
4. **Are the four pictures right?** a) Yes. b) Change something: say which picture.

---

## Technical part

### T1. Database design

Each site's book keeps its **own** `mangas` row and its own `chapters`. The second copy has `favorite = 0`, so Library,
statistics, the aggregate triggers and `LibraryUpdateJob` already skip it. One new table links them:

```sql
CREATE TABLE merged_sources(              -- the name used in PLAN.md
    manga_id INTEGER NOT NULL,            -- the title in the library
    source INTEGER NOT NULL, url TEXT NOT NULL,   -- the second site's book
    title TEXT NOT NULL, position INTEGER NOT NULL, number_shift REAL NOT NULL DEFAULT 0,
    PRIMARY KEY(manga_id, source, url),
    FOREIGN KEY(manga_id) REFERENCES mangas(_id) ON DELETE CASCADE);
CREATE TABLE merged_chapter_choices(      -- answers from "to check"
    manga_id INTEGER NOT NULL, source INTEGER NOT NULL, book_url TEXT NOT NULL,
    chapter_url TEXT NOT NULL, accepted INTEGER NOT NULL,
    PRIMARY KEY(manga_id, source, book_url, chapter_url),
    FOREIGN KEY(manga_id, source, book_url) REFERENCES merged_sources(manga_id, source, url) ON DELETE CASCADE);
```

- Migration: **the next free number, 41 today**. No branch has a 41 yet, but P3.2 also needs one. It only adds tables;
  36 to 40 stay untouched. Extend `ReleasedDatabaseUpgradeTest`.
- The link uses source and address, not a row id, so it survives a restore. If the second copy's row is missing, it is
  fetched again. `deleteNonLibraryManga` (Clear database) gets one extra condition that keeps linked copies.

**Rejected: putting filled chapters into the main book's own rows.** `SyncChaptersWithSource` deletes rows the main site
doesn't list, and their history goes with them. Reader, downloader, recap, read-aloud, translation, EPUB and search all assume
one source per book. An older app would restore those rows under the wrong site, then delete them.
**Rejected: two library entries (R14).** Double notifications and trackers, and many upstream library queries to change.

### T2. Backup

- `BackupManga` gets one optional list: source, address, title, order, shift and choices. Field number **8100**; 8000 and 8001
  belong to Tsundoku. A linked copy's own chapters, read marks and history go inside it, because backups otherwise include
  non-library books only with "read entries" on, and never unread ones.
- **Old backup, new app:** no links, every title on one site, as before.
- **New backup, old app:** the title and its main-site data restore normally. The links and marks on filled chapters are
  skipped. The app relies on unknown fields being skipped already: `Backup.kt` declares none of the anime fields. Add a test
  that reads a new backup with the old model before release.

### T3. Where the code touches

New code goes in `tsuzuki/merge/` and `presentation/tsuzuki/merge/`. Upstream files get one-line hooks:

| Place | Hook |
|---|---|
| Book page list | Filled chapters are their own list item at the "Missing" position, not a normal row, so select, save and delete can't act on the wrong book |
| `SetReadStatus`, reader progress | Copy "read" to the same chapter on the other copy; never from an unsure match |
| `TrackChapter` | Use the main title's id; it looks up trackers by book id and finds none on the second copy |
| History query, `GetNextChapters` | Show and resume under the main title; both follow the book id of the last chapter read |
| `LibraryUpdateJob` | After the main update: check the second site if there is a gap or a failure, at most once a day per title, with the usual rate limits |
| `SyncChaptersWithSource` | When the main site adds a chapter that was already filled: copy its read mark and leave it out of the "new" list, so there is no notification or automatic download |
| `MigrateMangaUseCase` | Move the links to the new main title; keep history (step 1) |
| `TsuzukiErrorState` caller in the reader | One extra button |

Opening a filled chapter opens the reader on the second copy, so `ChapterLoader`, headers, images and downloads work
unchanged. That is why Next stays on that site until step 6, the only step that changes `ChapterLoader`.

**Matching.** `ChapterRecognition` drops the volume and turns extras into .97 to .99, so "Vol. 2 Ch. 4" looks like
"Vol. 1 Ch. 4". Read the volume separately. Round numbers before comparing, because site numbers pass through `Float`: 12.1
is not always equal to 12.1. Fill only whole numbers.

**R14.** Useful: the matching idea, the coverage bar, the screen and its texts. Not usable as it is: links in a preference that
backups skip, both copies as favourites, novels only. Merging `tsuzuki/r14` again does nothing, because git counts it as merged.
Undoing the revert conflicts only in `docs/design/README.md` and eight text files, but that was not compiled or tested.

### T4. Tests and risks

| Risk | Test or guard |
|---|---|
| Wrong chapter in the right place | Table tests for section 3, with real lists saved from two sites; unsure is never filled |
| Read marks spread wrongly | Copy only for a sure match; test read, unread and undo in both directions |
| Lost history or progress | Database tests for removing, relinking, migrating and Clear database |
| Upgrade or restore fails | Upgrade test from the last release; backup tests in both directions |
| Too many requests | Test that a title without a gap never contacts the second site |
| Double notification | Test a chapter filled first and published by the main site later |
| Tsundoku updates get harder | Hooks of a few lines, logic in Tsuzuki packages, each file listed in AGENTS.md |

On devices, before release: fill, read, resume, mark unread, a failed main site, and backup then restore on the S22 and tablet.
When it is built, add the new actions to `docs/design/ACTIONS.md`.
