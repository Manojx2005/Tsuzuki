# Changelog

All notable changes to Tsuzuki are documented in this file. Tsuzuki is a fork of
[Tsundoku](https://github.com/tsundoku-otaku/tsundoku), which is based on [Mihon](https://github.com/mihonapp/mihon);
the history inherited from Tsundoku is in [`docs/CHANGELOG-tsundoku.md`](docs/CHANGELOG-tsundoku.md).

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.2.8] - 2026-12-31

### Added
- Searching the library shows the matches of all categories together, for novels, manga and anime. Before, only the
  open category was shown
- "All" in the search of all sources looks for novels, manga and anime at once
- The search of all sources no longer opens as an empty page when no source is pinned: it then searches all of them.
  "All" starts on every source, also when some are pinned
- Manga reader: buttons that scroll a long strip or turn the pages by themselves (Settings › Reader › Manga, off by
  default). A touch stops it. Holding a volume key keeps a long strip scrolling
- A saved filter can keep the search text, for books and anime
- The type of a category (manga, novels, both) can be changed later. It asks before books leave the category
- Replace rules and snippets of the novel reader can be sorted into categories, with a switch per list
- Sizes and margins of the novel reader can be set with buttons or typed in
- Other apps can start a novel search in Tsuzuki
- Anime player: subtitle speed, and a delay for the second subtitle

### Changed
- Novels, manga and anime look the same where they do the same: downloads, Updates, History, sources, extensions,
  covers, search results, the filter sheet, the resume tile and the rows of chapters and episodes
- Changing between Read and Watch, or manga and anime, is one short fade. No blank page, and each list keeps its place
- The reader settings open on the tab you used last
- AniList asks you to sign in again when your sign-in is older than a year

### Fixed
- Finished downloads are not fetched again after the app was closed
- Restoring a backup keeps tracker entries, history and the order of categories
- An extension is only updated from the store it came from
- Trackers get the day a chapter was read, and today can be picked as a date in every time zone
- Changing the clock of the phone no longer opens the app lock
- Long names of extensions are readable in every language
- A chapter added just as the last translation finished no longer waits until the next one is added
- Downloading an anime episode again while its old files are still being deleted works
- Listening in the web view no longer reads quotes and lists twice, and no longer skips text a site left outside its paragraphs
- Extensions no longer stay on "Installing" when Shizuku stops halfway

## [0.2.7] - 2026-12-26

### Added
- Anime: Download new anime episodes (Settings › Downloads, off by default) saves episodes as soon as a library
  update or opening the anime finds them. Episodes you have watched and hidden release groups are left out.
- Anime player: adjust audio delay, volume boost, picture settings and gestures. Add audio or subtitle files, use
  a second subtitle, jump between chapters, set a sleep timer, or use the current frame as the show's cover. Reset in
  the cover viewer brings the source's cover back.
- Anime details: see missing episodes, choose a server and quality, save a batch of episodes, and set your default
  episode filters and sort order. Browse can save anime filter presets. Upcoming includes anime and episode reminders.
- Anime library: continue watching from each display mode, choose shelves for updates and downloads, and back up
  those shelf rules. Tracking adds Shikimori and Bangumi.
- Network: optional HTTP ping, off by default, for connections that drop when idle.
- Translation: choose the model for OpenAI, DeepSeek, Gemini, NVIDIA NIM and Ollama from the list the server offers,
  and set how much the model thinks. Local novels can be translated straight away.
- Browse: mark a filter preset as a favourite and it becomes a button on the source's page. Long filter lists have a
  search field.
- Tracking: adding a book or show offers to track it (Settings › Tracking, on by default). Episodes your tracker
  already has as watched are marked watched in the app.
- Anime player: a small picture shows above the seek bar while you drag, when the source offers one.
- Book page: chapters without a translator group can be hidden, like any other group.
- Manga reader: Ctrl and the mouse wheel zoom the page.
- Novel reader: a link to another chapter opens it in the reader, at the right paragraph. Back returns to exactly where
  you were, and a chapter you only looked up keeps its own progress.
- Read aloud: "Read from here" starts at the sentence you chose, also in Japanese and Chinese. A picture in the
  chapter is announced.
- Novel reader: choose how far the volume keys scroll.

### Changed
- Screens and tabs now change with one short fade. The sliding, scaling and flying-cover animations are gone.
- Anime downloads: streams are fetched four pieces at a time, and are no longer held to the pacing meant for novel
  sites. Pictures in novel chapters download four at a time.
- Home and book pages: a long title shrinks instead of breaking in the middle of a word.
- Library: badges, cover corners and anime progress dots now match across books and anime.
- Read aloud: the bar uses more of a phone's width, so the chapter name fits.
- Browse and Home: the top takes less space. The Library's categories are now in its title instead of a bar.
- Library updates guess the next chapter from weekly and monthly patterns.
- Read aloud: Play starts at the text on screen instead of the start of the chapter, and on phones the bar shows which
  paragraph is being read.
- Chapters without a name show their number.
- Extensions: refreshing updates only the list you are looking at.
- Many texts that were always English are now translated, and more buttons are named for screen readers.

### Fixed
- Manga reader: broken pictures, split pages and leaving a chapter while it loads no longer close the app.
- Webtoons: a page no longer shows the picture of the one before it, and side padding and cropping change everywhere at once.
- Double pages keep their partner while earlier pages load.
- Novels: "Hide chapter title" no longer removes the first paragraph of the story.
- Quotes: a damaged file no longer costs you the quotes saved in it.
- Downloads: canceling a chapter that was only partly saved deletes its pages, so they no longer take up space.
- Download queue: no notification stays while everything is paused, Resume wakes paused books, and the number shows what is left.
- Mass import goes on after Android stopped the app, and pausing and resuming quickly no longer loses links.
- A manual backup that Android interrupts is finished later.
- EPUB: covers, pictures and chapters with spaces, plus signs or Japanese letters in their file names are found.
- Novel plugins stay in the list when you refresh without a connection, and new repositories show up at once.
- Extensions: the first private installation works, and a failed update check no longer blocks the next one for a day.
- NovelUpdates and Hikka keep your notes, NovelList keeps your chapters, and chapters that couldn't be sent are sent later.
- Downloads go on by themselves when the network is back, and queued chapters are no longer lost when the app starts.
- Read marks and bookmarks are kept when a site changes the addresses of its chapters and saving fails halfway.
- Local manga keep their progress when their storage is missing for a while.
- Moving books to another source: when it fails or is stopped, downloads are kept and the rest is done later.
- EPUB export: books with the same name no longer replace each other, and a second export waits for the first.
- Listening: Stop, Pause and the sleep timer also work while the next chapter loads, and your place is always saved.
- Reading time is counted for the right chapter.
- Trackers: progress never goes down, and chapters read offline are always sent later.
- History: removing entries works when you leave the screen, and the Manga and Novels filters find older entries.
- "Today" shows the same minutes on Home, in History and in the statistics.
- The first and last letter of long words in the tiles of a book or anime are no longer cut off.
- Anime: when a source answers with an empty list, your unwatched episodes are no longer deleted.
- Anime: saved episodes keep their subtitles and long audio tracks when the download was interrupted.
- Anime: the position from another video app is kept even if Android closed Tsuzuki meanwhile.
- Anime: a video that breaks off is saved where it stopped instead of as watched.
- Anime: Simkl gets every watched episode of very long shows.
- Anime: moving a show to another source takes its bookmarks and notes along.
- Labels that were cut off in German, French and Spanish, among them "Next episode" in the player.
- About 260 wrong or outdated texts in the seven translations.
- The button on the Categories screen says "New category" instead of "New shelf".
- Sizes under Data and storage use the units of your language.
- French: the Save buttons said "Download the page".
- Long titles in Settings are shown in full instead of being cut after two lines.
- Updates filter: the switch for hidden translator groups no longer covers its text when the text is long.
- When Android closed the app while you were editing, the next replace rule, category, snippet or source you opened could
  show the text of the one before.
- The button that adds a book or show to the library is no longer cut off in German, French and Spanish.
- Own sources: finding the chapters automatically finds all of them, and the setup sees by itself whether the oldest or
  the newest comes first. The switch for the order said the opposite of what it does. A source that starts at a page
  such as `/novels` no longer fails to open its chapters.
- Own sources: the setup, its test results and the summary are translated, and the summary marks only what is needed. The
  hint no longer covers the title of a book. Pasting an address no longer gives "https://https://".
- Errors after restoring a backup or translating are translated.
- A chapter without a number shows its name instead of "Chapter -1".
- Read aloud: the bar shows the audio being prepared only in the book it belongs to.
- Novels, page mode: the listening bar no longer covers the last lines of a page, and tall pictures fit on their page.
- Novels, web view: a next chapter that fails to load no longer lowers your progress.
- Turning the phone keeps open anime sheets, unsaved edits and a finished translation of a book's details. It also keeps
  what you typed in other dialogs: pasted links, own sources, filter names, repositories, categories, replace rules.
- EPUB import: turning the phone no longer stops an import or forgets the files and titles. Long books without a cover
  are read in seconds instead of minutes, and a book without an author or description keeps the title you gave it.
- Texts that were always in English are now translated: going to a page, adding repositories, signing in to NovelUpdates,
  the buttons of the listening notification, exports, link imports and EPUB import errors. Choices that had the same
  word in German, French, Japanese, Korean, Chinese or Spanish now differ.
- Restoring a backup over books you already have: an older backup no longer brings back old notes, titles and view
  settings or lowers the page you reached, and a newer one now brings its notes and settings. Category settings go to
  the right category when books and manga have one with the same name.
- LNReader import: a damaged book no longer hides a good one with the same file name.
- Library: a search opens the first category with a match when the open one has none.
- Finding duplicate books and the random order of a large anime library are quicker.
- Anime: errors say what went wrong (no connection, blocked, server error) instead of "Unknown error".
- Restore: one damaged book no longer stops a whole backup or LNReader import. The rest is restored, and the app says
  how many it skips.
- Novels: turning the phone keeps your place. Past the middle of a chapter it used to mark the chapter as read.
- Novels: a tap no longer moves the page, and the blank gaps in long chapters are gone.
- Long words in German, French, Spanish and Portuguese are no longer cut off in the bottom bar, titles, Home and Settings.
- Updates shows "Chapter 12" for a chapter whose site gives it no name, instead of an empty line.
- Back: a second Back during a screen change is no longer lost, and a crash from going back while a screen was
  closing is fixed.
- Novel sources: a chapter list that failed part way is no longer saved as complete; one slow request no longer
  blocks the whole source; lists stop at the real last page; opening a source's settings no longer freezes the app.
- Anime downloads longer than two minutes were cut off.
- Anime keeps bookmarked downloads after watching unless you allow their deletion. Adding a show goes straight
  to the default shelf when there are no custom shelves.
- Shikimori: signing in works again.
- Novel reader: a chapter that failed to load can be tried again or edited, and a lost connection is named as the
  cause. Pictures that load late now appear, and pictures from other sites load more often.
- Novel reader: a picture that can't be loaded shows a line with Try again instead of an empty gap. Pictures stay inside
  the text, and the paragraph after one is no longer centred.
- Novel reader: paged mode no longer cuts lines or shows part of the next page. Footnote links jump inside the
  chapter, and web links open in the browser.
- Translation: OpenAI and DeepSeek now get the model name they need. A translation that stops carries on where it left
  off, and translating all downloaded chapters asks first. SYSTRAN can now be used; choosing it used to run
  HuggingFace.
- Manga reader: the page you open loads first. Jumping around a chapter no longer waits for the pages you left.
- Novel reader: going back with Top or the slider is now remembered; the book used to reopen at the old place. Links have
  the text colour instead of Android's blue. Top works when turning pages, and a label in the bottom bar no longer loses its last letter.
- Back works again right after changing the app theme.
- Novel reader: a chapter whose loading was interrupted no longer stays on "Loading". A fling, or a finger still on the screen,
  no longer moves the next chapter. The clock follows the phone's 12 or 24-hour setting.
- Read aloud: Play no longer starts the finished chapter again while the next one is loading.
- Local novels: deleting works for single files too, and only ever deletes the entry you see.
- Novel plugins: an update that is interrupted, or fails for lack of space, no longer loses the plugin.
- Adding many links at once: when something unexpected stops it, it is paused and can be resumed, not shown as finished.
- EPUB import: the message names the file that could not be read.
- Translation: when free Google Translate fails, the original text is no longer saved as the translation, and it needs half as many requests.
- Translation: slow AI models get the time chosen under "Request timeout", and an answer that was cut off is reported.
- Translation: Google Cloud keeps line breaks and apostrophes; tags and titles are right with your own service.
- Saved chapters of a book outside the library no longer look lost after it was seen in a source's list.
- Quick move to another source keeps the chapters waiting to be downloaded.
- Changing the title of a book keeps its saved chapters, quotes and translations, and the chapters waiting to be
  downloaded.
- Opening a book with thousands of chapters and visiting Browse take less work in the background.
- Novel sources: a source no longer uses a wrong address until the app is restarted, a chapter list that loads only
  partly is an error instead of removing chapters, and chapter dates, text encodings and filters are read right.
- A source with nothing to show says "No results found".
- Trying a failed download again asks the source for new picture addresses. Autoplay no longer goes to the next
  episode when a stream breaks off in the middle.
- Duplicate finder: one copy of each book always stays in the library, also when every copy is selected.
- Manga reader: a damaged picture is named as such, and the page number is right when going back to a split page.
- Duplicate finder: choosing a filter no longer starts a search, and it says when hidden books are left out or could not
  be deleted.
- Adding many links at once: links with commas or brackets are read correctly.
- EPUB: the table of contents is found in more books.
- Your own sources: several repairs to the setup steps and to sources with more than one chapter page.
- Restoring a large LNReader backup no longer runs out of memory.
- Extensions: a store that could not be reached keeps its extensions in the list, and its update marks.
- Trackers: syncing keeps the status the service set, Kavita works with more than one server, and a MangaUpdates
  wish list entry no longer counts as one chapter read.
- Global search: two sources with the same name and language are both shown.
- Opening a link, file picker or system screen that no app on the device handles shows a message instead of crashing.
- Websites opened in the app see the same browser details as Chrome, so fewer of them refuse to load.
- Reader: a next chapter that failed to load could be marked read with the previous chapter's progress.
- A find-and-replace rule that never finishes is now stopped.
- Book page: stray commas and gaps in author names are removed.
- Extensions: a stray dot no longer appears before some rows.

### Security
- Chapter text from a site can no longer run its own code in the reader, unless Embedded JavaScript is on.
- A link that adds a novel repository now asks first.
- Tracker login cookies are no longer written to the log. Translation keys stay out of backups unless you include
  sensitive settings.

## [0.2.6] - 2026-11-29

### Fixed
- Anime: scrolling an anime's page no longer stalls for a moment after you open it from the Library; episode,
  season and refresh work now happens in the background.
- Anime player: the −85 s and +85 s skip buttons only show with the playback controls, so they no longer sit
  on the video. The AniSkip button still appears on its own during a known opening or ending.

## [0.2.5] - 2026-11-29

### Added
- Read aloud (natural voice, Kokoro): More voices. Settings › Read aloud › More voices downloads 27 more English
  voices once (about 116 MB), including male voices: 11 US female, 8 US male, 4 UK female and 4 UK male.
  Choose any of them under Kokoro voice; the three original voices stay.
- Read aloud: prepare audio ahead. The read-aloud bar's download button makes the audio for this chapter and the
  next ones, and a bar under it shows how far each chapter is. Prepared chapters play straight from storage with
  no waiting. Also from the book page (select chapters › Prepare read-aloud audio) and, if you turn it on, after
  each chapter downloads.
- Read aloud: Prepare ahead while listening (on by default) prepares the next 1, 3 or 5 chapters as soon as you
  start listening. Saved audio and its size are in Settings › Read aloud, with Delete.

### Changed
- Read aloud with Kokoro no longer pauses between sentences and paragraphs: it now makes speech on two engines
  side by side and keeps several sentences ready.
- Kokoro now reads nearly everything itself instead of switching to the phone voice: numbers ("90%", "3rd",
  years), names and words missing from its dictionary (it works out a pronunciation), and made-up compound
  names. When it really cannot read something, only that sentence uses the phone voice, not the whole paragraph.
- After the phone voice reads a line, Kokoro continues right away instead of after a pause.

## [0.2.4] - 2026-11-29

### Added
- Anime: In Settings › Downloads, choose 2, 3, 5 or 10 episodes to download ahead. When the current and next
  episodes are already saved, watching 35% of the current episode queues upcoming unwatched episodes.
- Anime: In Player settings › Watching, turn on marking other releases of the same episode as seen when you
  finish watching one. Both new settings are off by default.
- Anime: Play with lets episodes open in another video app (MX Player, VLC, mpv and others) or ask each time;
  where you stop there is saved as your progress.
- Anime: Simkl tracking. Sign in under Settings › Tracking › Anime trackers; status, watched episodes and your
  rating are sent to Simkl (changes made on Simkl's site are not read back).
- Anime: real next-episode airing times from AniList for anime tracked there, on the details page and in Airing
  today.
- Anime: Screenshot in the player's settings menu saves the current frame to Pictures/Tsuzuki, with Share.
- Anime: Local anime. Put each show in its own folder under `localanime/` in Tsuzuki's storage folder (mp4, mkv or
  webm, with optional cover.jpg, details.json and matching .srt/.ass subtitles); it appears in Browse › Anime under
  On this device.
- Anime: downloaded episodes keep the source's extra subtitles, audio tracks and player options.
- Restoring an Aniyomi backup now says so in the restore preview.
- Predictive Back: swiping back previews the screen behind (details, settings pages, browse); screens now slide
  in with a short shared-axis motion.

### Changed
- Smoother overall: Tsuzuki's own screens are included in the startup profile, details pages draw their first
  frame faster, and going back to the Library takes about 30 ms instead of 40.
- Opening and closing the reader and the video player, and going back, now take 300 ms instead of 450 ms.
- Library: switching to Anime slides like switching between Novels and Manga, instead of fading the whole screen.
- Anime details: episodes appear with the page instead of popping in, and the page no longer jumps when the
  continue button arrives; the anime library no longer flashes "empty" while it loads.
- Empty lists show their face upright in the body font, with a clearer message.
- Tablet novel reader: smaller side margins by default (reading column up to 720 dp).
- MyAnimeList now signs in through Tsuzuki's own registration. **If you were signed in to MyAnimeList, sign in
  again** under Settings › Tracking.
- Screen reader: pills, section labels, the Home hero and the custom source wizard announce their state.

### Fixed
- Starting or resuming an anime episode no longer flashes a still frame before playing, and resuming starts
  sooner (from the nearest keyframe).
- Novel recap: shows again after a break (it took the previous chapter from a filtered list), fetches the previous
  chapter when it is not downloaded, and appears as an overlay when you resume mid-chapter.
- Extensions: the "JS" tag follows the theme accent, and the source's "Reverse chapter list" setting is translated.
- Anime: Continue watching from Watch or the anime Library no longer waits for every extension to load first.
- Anime: videos from extensions that serve them through their own local server (newer extensions) now play.

## [0.2.3] - 2026-11-28

### Added
- Anime details: Edit info changes an anime's title, author, artist, synopsis, status and tags. Your edits stay when
  the source refreshes, and Reset brings back the source's details.
- Anime details: tap the title or author, or Search in a genre's menu, to search it on the Anime pill of Global
  search, as for books.
- Watch shows a preview card even before you have played anything: "Start watching" for the newest show in your
  library.
- Anime player: the seek bar marks chapters and shows the current chapter's name. Skip intro also works from the
  opening and ending times a source sends, without AniSkip; a new setting skips AniSkip when the video already has
  chapters (on by default).

### Changed
- The anime player is redesigned: a cleaner control layout with Speed, Lock, Episodes, Audio & subtitles and Next
  episode along the bottom, an episodes side panel, one Audio & subtitles panel with a preview, a ±85 s skip, a
  next-episode countdown and a "Resuming at" cover while the video catches up.
- Anime episodes start much sooner when a source has a slow mirror: playback begins with the first good stream and
  the slower ones keep loading for the quality list and as a fallback.
- More of the app is translated: the Library filter sheet, EPUB import, edit entry, mass import, advanced and
  library settings, source filter presets, quick migrate and tracker sign-in, and the History, Updates and Browse
  toolbar labels.

### Fixed
- Opening the reader panel no longer leaves a blank band above the text.
- Starting or resuming an anime episode no longer shows a stuck frame for a moment.

## [0.2.2] - 2026-11-24

### Added
- **Anime works like your books.** Anime now has the same tools as manga and novels:
  - Library: long-press to select anime, then move them to shelves, mark them watched or unwatched, download the
    next 1, 5 or 10 episodes (or every unwatched one), delete downloads, remove them (with Undo) or migrate them.
  - Library: the filter button opens the same Filter, Sort and Display sheet as books: filter by downloaded,
    unwatched, started, completed or tracked; sort by title, last watched, latest episode, unwatched count, date
    added or total episodes; show a comfortable, compact or cover-only grid or a list, with the book library's
    column setting. Covers show unwatched, downloaded and language badges when those are switched on in Library
    settings. The menu offers Update shelf and Open random entry.
  - Episode lists: long-press to select episodes and act on them from the bar at the bottom, and swipe an episode
    to mark it watched, bookmark it or download it, using your Library swipe settings.
  - Anime details: notes, a full-size cover you can save or share, and when the source lists an upcoming episode,
    how many days until it airs.
  - Updates: new episodes look like new chapters, can be selected, downloaded, marked watched or bookmarked, and
    the New and Save all tiles count them. History shows anime like books and can clear anime history.
  - Browse: anime catalogues can show a grid or a list, add or remove a title with a long-press, mark titles
    already in your library, open the source in WebView and search every anime source at once. Anime extensions
    have a details page and are visible before you add a repository.
  - Watch on Home shows New episodes and Watched today. Stats shows a watch-time chart for the week, month or year.
    A tall Continue Watching widget also shows this week's and this month's watch time.
  - Downloads: the anime queue can pause or resume everything, retry or clear failed episodes and move an episode
    to the top or bottom. A new setting deletes anime episodes after you watch them (off by default).
  - Anime details use the book details layout: the same header, action tiles and description with genre pills and
    notes, and on tablets the same two-pane split. Episode lists can select a range with a second long-press, sort
    by source order, show episode numbers only, and mark every episode before the last one you watched.
  - History shows Today, Episodes and Streak tiles for anime. On tablets, Updates previews the tapped episode next
    to the list, and in Updates › All episodes can be selected together with chapters.
- Anime is easier to find: Home always shows Read and Watch, and Settings, More and the first-run setup can turn
  anime on. Links from Aniyomi and Animetail that add an extension repository open in Tsuzuki.
- Novels: look up words offline in English and Japanese right away (the dictionaries are now built in), or import
  another dictionary file.

### Changed
- Backups keep your anime even while Anime is switched off, and the restore preview counts anime titles, shelves
  and history.
- Settings > Data and storage counts anime and episodes and includes downloaded episodes in the storage total.
- The anime download notification shows real progress, which episode of how many, Pause, Cancel and Retry, and
  says when it is waiting for Wi-Fi.
- Removing anime from the Library asks first, as for books, and can also delete their downloaded episodes.
- Anime catalogues and details open and close with the same fade and cover movement as book screens.

### Fixed
- Anime details no longer close when the screen rotates or after returning from the player in landscape.
- Downloaded episodes are kept while you are still watching them, even with "delete after watching" on.

## [0.2.1]

### Added
- **Natural English voice (Kokoro).** Settings > Text-to-speech > Natural voice: download the voice pack once
  (about 124 MB; every file is checked before it is installed) and novels in English are read aloud by an offline
  natural voice. Text it cannot read, and books in other languages, keep the phone voice. Needs a 64-bit ARM phone.
  Off by default; the phone voice stays the default.
- Settings > Text-to-speech: choose the phone voice by language, play a sample, open Android's speech settings, and
  set playback and read-along in one place (also reachable from the Listen panel).

### Changed
- Browse > Anime: the extensions and sources pages are redesigned, with extension icons, names without the
  "Aniyomi:" prefix, search, Update all and language pills.
- Anime migration shows readable titles.

### Fixed
- Pausing Listen at the very end of a chapter no longer replays the last sentence.
- The anime details page no longer shows a second loading spinner while it refreshes.
- Opening the reader menu no longer pushes the page down.
- Downloaded episodes from sources such as AnimeKai play offline (older downloads are repaired the first time
  you play them).

## [0.2.0]

### Added
- **Anime (beta).** Turn on Settings > Browse > Anime (beta) to watch anime alongside your books. It is off by
  default, so nothing changes until you switch it on, and it needs a 64-bit ARM phone (most phones from the last
  few years).
  - Install anime extension repositories and sources (Aniyomi extensions), browse and search them, and add
    anime to your library on their own shelves. Seasons of the same show are grouped.
  - A full-screen player with picture-in-picture, subtitle and audio track choice, preferred subtitle and audio
    languages, playback speed, and skipping of openings and endings for anime linked to AniList or MyAnimeList.
  - Streams load the way Aniyomi loads them: the source's own headers and order, its servers grouped in the quality
    sheet, and a server that fails doesn't stop the others from loading.
  - Subtitles always render, including subtitles embedded in the video or given inline by a source, and their
    size, boldness, colour, outline, background and position can be changed.
  - Headphone and Bluetooth buttons, the lock-screen media controls and the picture-in-picture buttons control
    playback, and the player remembers where you were if Android closes it in the background.
  - Episode rows and the Watch home show a picture from where you stopped watching.
  - Download episodes to watch offline, track anime on AniList, MyAnimeList or Kitsu, see new episodes and airing
    dates in Updates, keep a watch history, and see watch time in Stats.
  - Each source's own settings page, included in backups.
  - Migrate anime between sources, check for duplicates before adding, and filter releases by subtitle group.
  - Back up your anime with the rest of the library, and import an Aniyomi backup.
  - A Continue Watching home-screen widget.
- When anime is on, it also appears in the places that show books: Library > All (in its own section), History,
  Updates, global search, the download queue, shelves and tracking settings.
- Library selection > More > **Mark until last read** marks the unread chapters before the furthest chapter you
  have read. Undo is offered first, and if some chapters can't be saved the message says so.

### Changed
- More of the app is translated: Home labels, tracking settings and the remaining English-only settings now follow
  the app language in all eight languages.
- The novel download queue shows its rows and statuses in the app language.
- Japanese text in the TextView novel reader uses the reading font's Japanese partner (Noto Serif JP with Literata).
- Library search keeps the All, Novels and Manga pills visible and hides the library totals while searching.
- Migration offers sources of the same kind (novel sources for a novel, manga sources for manga) and keeps your
  chosen order. Migration rows show the cover, title and selection more clearly.
- About: the licences entry shows its full label, and credits are spaced out.

### Fixed
- Manga: the loading indicator stays visible, and Next no longer skips two chapters.
- A library update that starts while the app is closed waits for your sources to load instead of skipping books.

## [0.1.1]

### Added
- When you return to a novel after 24 hours or more, the chapter opens with a "Previously" card showing the last few
  paragraphs of your previous chapter. It works offline and can be turned off in reader settings.
- Long-press a word in a novel to look it up with your phone's lookup or a web search. The app can also read optional
  offline English and Japanese dictionary packs (Settings > Reader > Dictionaries), but none are available to
  download yet.
- Upcoming: an optional bell on each book reminds you on its expected release date. Off by default.
- Backups can keep 2, 4, 8 or 12 copies, show when the last backup ran and how big it was, and preview what a backup
  file holds (books, shelves, history) before you restore it.
- Novel reading shows time left in the chapter and in the book, once there is enough reading history to estimate it.
- Home: swipe left or right on the cover stack to move between books.
- Download queue: pause and resume a manga source's downloads, and retry a failed download.
- Stats count listening: each chapter you listen to is counted once, and Stats show listening time and chapters.
- Errors say what failed and offer Retry or Open in WebView, and long waits show the current step.
- Manga page loading keeps its download percentage visible.

### Changed
- New installs come with no source repositories. Add the ones you want in Browse. Repositories that 0.1.0 already
  added stay until you remove them.
- On wide tablet screens, novel text sits in a centred column about 600 dp wide.
- When a source's title states a chapter number, that number is shown in chapter lists and the reader. Your chapter
  order and stored numbers stay the same.
- Tracking: novel accounts are listed first. The update schedule offers all four smart-update restrictions.
- In Dot and Colour settings, long labels keep their full text and the value shortens instead.
- The Listen panel shows the voice's name, marked online or offline, instead of a raw language code.
- Automatic Listen voices follow English or Japanese chapter text; an explicitly chosen voice stays selected.
- English settings use "Greyscale" and "Colour".

### Improved
- Book details open with a shorter cover transition in Dot and Colour.
- The "Library last updated" line on Updates is a quiet caption in Dot and Colour.
- Moving from the end of one chapter to the next uses a smooth transition.
- The sleep timer is in the compact Listen controls.
- LNReader import and CSV export texts are translated.

### Fixed
- Back pressed while book details are opening returns to the screen you opened them from, keeping the selected tab.
- On the end-of-chapter card in the web reader, Next, Mark read and Contents each act once, and the reader bars stay
  hidden.
- The Add repository button is reachable in Dot and Colour.
- A failed or corrupt dictionary update keeps the working pack.
- A scheduled backup that fails no longer removes older backups.
- Restore rejects files that are not Tsuzuki backups. Settings-only backups still restore.
- In paged reading, your place in a chapter stays the same when the recap card appears or is dismissed.
- The highlighted line while listening is no longer hidden under the top bar, and the chapter-end buttons are no
  longer hidden under the bottom bar or the floating Listen controls.
- Text selection is readable in the Dot theme.
- The Listen controls show the chapter that is actually being read aloud.
- Listening no longer repeats the last chapter when a book ends.

## [0.1.0]

The first Tsuzuki release: a reader for light novels, web novels, manga and manhwa in one library.

### Added
- Two app themes: **Dot**, monochrome with one red accent and a dot-matrix display face, and **Colour**, which takes
  its colours from the book you read last. New installs start in Dot; earlier Mihon and Tsundoku themes open in Colour.
- A new Home: tonight's stack of books, resume with one tap, new chapters, today's reading time and your shelf.
- Library with All, Novels and Manga tabs, shelves with book counts, and generated covers for books without art.
- Novel reader: a quick settings sheet plus an All reader settings page, page colours (Book, Paper, Sepia, Sage,
  Night, Black and Custom), and the next chapter loads ahead so turning a chapter doesn't show a blank page.
- Listening: text-to-speech with a sleep timer; on tablets in landscape the Listen panel docks beside the text.
- Tablet layouts: navigation rail, and two-pane Settings, Updates (list plus chapter preview) and Browse.
- Save chapters by chapter-number range; pause and resume novel downloads per book.
- Home-screen widgets for continuing reading and listening.
- Japanese interface with matching Japanese fonts for both themes.
- Settings for accent colour, reduce motion, time format, and keeping covers in colour in Dot.
- Storage breakdown in Data and storage, search result count and time in global search, source counts per extension
  repository, failed extensions listed with the reason, and skipping an app update version.
- The LNReader plugin index (novels) and Keiyoushi (manga) repositories are added on first launch.
- A notification when a new Tsuzuki version is out (checked once a day); tap it to see what's new and update.

### Improved
- Novel chapters download faster: requests wait about 1 second instead of 3, two can go out together, and two books
  download at once. A source's own minimum delay still applies, and slower per-source settings remain available.
- Novels scroll straight from one chapter into the next by default (infinite scroll; it can be turned off).
- Large libraries: Home, Library and Updates do less work when books and badges change.
- Screens keep their selections, sheets and search text when the system closes the app in the background.
- Menus have icons, grouped sections and a separate destructive row; long labels wrap between words.
- Browse: Novels and Manga each have Sources, Extensions and Migrate; swiping stays inside the one you picked.

### Removed
- The System / Light / Dark switch: Dot and Colour are dark designs, so the app always uses its dark look.

### Fixed
- Text-to-speech highlights the paragraph being read, also when a chapter's text is split into several chunks.
- Going back to an already-read chapter opens it at its start, and it scrolls normally again.
- Novel text no longer scrolls under the camera cutout or the gesture bar, and opening the reader menu doesn't move it.
- The rest of the app's settings, novel reader and font manager are now in Japanese.
- On More, tiles no longer slide under the clock when the page scrolls.
- The Next chapter button at the end of a chapter works after a fast scroll to the end, and no longer opens the menu.

### Other
- No telemetry: release builds contain no analytics or crash-reporting libraries.
