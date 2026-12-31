# The same action, in the same place

One table for novels, manga and anime (card P2.6, 2026-12-25). When you add an action to one kind, add it here and to
the others, or write down why not. No layout was changed for this card: only names, order, icons and what a tap does.

"Books" means novels and manga; they share their screens.

## Details

| Action | Books | Anime | Same? |
|---|---|---|---|
| Add to library | Heart tile | Heart tile | Yes |
| Remove | Heart tile asks first, then offers to delete downloads | The same | Fixed: anime removed at once and kept the downloads without a word |
| Change shelf | Long press on the heart, or ⋮ › Edit categories | The same | Fixed: no long press, and the menu said "Anime shelves" |
| Continue | Resume tile under the action row | Resume tile under the action row | Yes |
| Track | Tracking tile | Tracking tile | Yes |
| Save | Icon in the top bar | Tile in the action row | **Kept.** Each follows its approved board (`Details`, `AnimeDetails`). The name is now "Save" for both |
| Web page | WebView tile, long press copies the link | The same | Fixed: no long press, and a second entry in ⋮ |
| Filter | Icon, coloured while a filter is on | The same | Fixed: anime never coloured it |
| ⋮ order | Refresh, Edit categories, Migrate, Edit, Find duplicates, Share, (translate, search, EPUB, word count, notebook), Notes, (scroll) | Refresh, Edit categories, Migrate, Related shows, Edit, Share, Notes | Fixed: anime had its own order, names and no icons. Entries in brackets only make sense for text or pages |
| Download one | Button on the row: tap to download, long press for Start now, Cancel or Delete | The same button | Fixed (N31): anime had its own icons and could only start or retry |
| Filter sheet | One page: filters, sort, show as, mark up to here read, Done | The same page, with the subtitle groups | Fixed (N31): anime had tabs. The count above the list opens it for both |
| Select chapters or episodes | Long press, shared bottom bar | The same bar | Yes |

## Library

| Action | Books | Anime | Same? |
|---|---|---|---|
| Change category | Tap the title, or swipe sideways | The same | Fixed (2026-12-25): anime had no swipe, and its list was in ⋮ |
| Search | Enter shows the matches of every category on one page; "All" adds the anime. The open category is back afterwards | The same, while typing | Fixed (2026-12-31): only the open category was shown |
| Search options | Icon beside the search field, only while searching | The same, with the three options its search follows (other titles, URL, regular expressions) | Fixed (P2.5): they were in the filter sheet of books, which anime did not show |
| ⋮ | Update library, Update category, Reload library, Open random entry, mass import, Import EPUB, Find duplicates, saved filters | Update library, Update category, Open random entry | Fixed: books had no Update category, anime no icons. The rest is for files and books only |
| Pull down | Updates the open category | The same | Yes |
| Selection bar | Shelf, Mark read, Save, Remove, More | Shelf, Mark watched, Save, Remove, More | Yes |
| Remove | At once, with Undo (board `Q9Undo`: no question) | The same, also for books and anime together | Fixed: anime and mixed selections asked first. This replaces AP-PHONE-F1 (2026-11-24) |
| Delete downloads | More › Delete, with two choices | The same | Fixed: was "Delete downloaded" |
| More order | Mark until last read, Mark as unread, Migrate, Delete, Update selected, Copy links, (translate, EPUB) | Mark until last watched, Mark as unwatched, Migrate, Delete, Copy links | Fixed: order, plus the two missing entries. "Update selected" was called "Update library" |
| Books and anime selected together | – | No Shelf, Migrate or Mark until last | **Kept.** Shelves and sources are separate for each kind |

## Categories page

| Action | Books | Anime | Same? |
|---|---|---|---|
| Change the name | ⋮ › Edit category | ⋮ › Rename category | Different on purpose: a category of books also has a type |
| Change the type (manga, novels, both) | ⋮ › Edit category. Asks first when books would leave the category | – | Shelves have no type |

## Search in all sources

| Action | Books | Anime | Same? |
|---|---|---|---|
| Choose the kind | All, Novels, Manga, Anime | The same row | All is new (2026-12-31). The library's "All" opens it on All, Browse on the open kind |

## A source's catalogue

| Action | Books | Anime | Same? |
|---|---|---|---|
| Mark a filter preset as favourite | Heart in the presets list | The same list | Yes (P3.3) |
| Use a favourite preset | Chip beside Filter, shows the results at once | Chip on a line under Popular / Latest / Search, only there while a favourite exists | Yes (P3.3). Anime has no chip line to put it in |
| Pick a preset in the list | Opens it in the filters, to change before applying | The same | Fixed (P3.3): anime applied it at once |
| Keep the search text in a preset | Switch in "Save preset", when something is typed | The same switch | Yes |
| Search a long filter list | Field over a group with more than 15 filters; what is set stays in sight | The same field | Yes (P3.3) |

## Extensions

| Action | Books | Anime | Same? |
|---|---|---|---|
| Refresh | Pull down: only the open tab's type | In the top bar, under ⋮ on a phone: only anime | Yes (P3.3): one type at a time. Books have no button, anime no pull |
| Update all | Over the updates, only the open tab's type | The same | Yes |
| Number of updates | On the Extensions segment, all of that type, also while searching | The same | Fixed (P3.3): Manga counted novels too, anime had no number |

## Kept on purpose

- **Mark as unread** asks first for books and offers Undo for anime. Undo for books would lose the earlier page
  positions, so asking is safer.
- **Words:** chapters are read, episodes are watched.

## Known gaps

- Anime has no "Update selected": its update job can only take a whole shelf.
- "Similar Novels" in the book menu never shows. Its list is only loaded after a tap on that same entry.
- Most entries that only novels have (Search chapters, Word count, …) are translated only
  into Japanese. In German, Spanish, French, Korean, Portuguese and Chinese they show in English.

## Reader and player running by themselves

| Action | Novels | Manga | Anime |
|---|---|---|---|
| Auto scroll | In the reader's bar; speed in its settings | Row with slower, play and faster above the page slider, only when switched on in Settings › Reader › Manga | – |
| Stop it | The same button | Any touch or key; the touch does not turn a page | – |

## Downloads (N31, 2026-12-31)

One list for every tab (`presentation/tsuzuki/download/TsuzukiQueue.kt`).

| Action | Novels | Manga | Anime | Translations |
|---|---|---|---|---|
| Move | Drag handle, or tap the row; whole series in the series' ⋮ | The same | The same, for waiting episodes | Series to the top only: the service has no other order |
| Cancel one | ✕, or tap the row | The same | The same; a saved episode shows a bin and asks first | The same |
| Pause a series | ⋮ of the series | ⋮, pauses the whole source and says its name | Not there: the queue has one pause for all | Not there |
| Pause all | Round button | The same | The same | The same |
| Retry / clear failed | Pills above the list | The same | The same | The row shows the error |
| Wi-Fi only | Pill beside the count | The same | The same place, own setting | Setting of the books |
| Filter, cancel all | Top bar | The same | The same (no sorting: the queue has no dates) | Its own actions |
