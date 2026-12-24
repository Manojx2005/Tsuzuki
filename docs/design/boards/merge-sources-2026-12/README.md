# Merge sources (2026-12)

**Drawn, not approved.** These belong to [docs/PLAN-MERGE-SOURCES.md](../../../PLAN-MERGE-SOURCES.md). Nothing here is built.
The title, chapters, sites and numbers are invented. Each picture shows Dot on the left and Colour on the right, at the
S22's width.

| Picture | What is new in it | What already exists |
|---|---|---|
| `png/chapter-failed.png` | The button "Read from another site" (step 2 of the plan). Once a second site is linked, it names that site instead | The reader's error tile and its Retry button |
| `png/book-chapters.png` | "Find" on the missing row; chapters from the second site, with that site's name below them. They open with a tap. They have no save button in the first version | The chapter list, its count and the "Missing" row |
| `png/merge-sources.png` | The row "3 chapters to check"; the word "Main" on site 1 | The board approved earlier, `../png/05-novel/MergeSources.png`: same order and parts, with less empty space |
| `png/check-chapters.png` | The whole sheet. "Added" is the state after a tap; a second tap undoes it | The app's usual bottom sheet |

- "Add another source" and "Find" open the search that Migrate already uses, so that screen is not drawn.
- Bars: white (Dot) or gold (Colour) is the main site, red or light blue is the second site, dark is missing.
- In Dot the second site is red, as on the approved board. The light blue in Colour also comes from that board and has no
  theme token yet.

To draw them again, run this from the repository root, then take a picture of each page with headless Chrome at scale 2:

    python docs/design/boards/merge-sources-2026-12/make_boards.py <output folder>
