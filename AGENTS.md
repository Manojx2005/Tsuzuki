# AGENTS.md — working on Tsuzuki

Tsuzuki is an Android reader for light novels, web novels, manga and manhwa (Kotlin, Jetpack Compose).
It is a fork of Tsundoku (itself a Mihon fork). Read these before changing anything:

- `docs/PLAN.md`: product and engineering plan (the theme system is in §3).
- `docs/design/README.md`: design tokens, nav/rail specs, board index, and **implementation status**.
- `docs/design/specs.md`: the remaining boards written out.
- `docs/design/boards/INDEX.md`: all 16 canvas pages saved offline, with PNGs and per-board HTML.
- `docs/GETTING_STARTED.md`: first-time setup.
- `docs/UPSTREAM.md`: taking Mihon / Tsundoku changes (`scripts/upstream-report.sh`), pick log.

## When the owner says "continue"

1. Read `docs/HANDOFF.md` (the single shared handoff: current state, Codex queue, owner decisions, log), then
   `docs/WORKPLAN.md` (the plan and how Claude and Codex split work) and `docs/ARCHITECTURE.md` (where novel,
   manga and shared code live). Codex: take the first `ready` card in the Codex queue and follow the protocol at
   the top of `HANDOFF.md`. Claude: review `review` cards first, then continue the plan.
2. Find and look at its design board **before making UI changes**. Use the offline canvas snapshot first:
   - **Batch Q (2026-11-06) boards win over older boards where they overlap:** `docs/design/boards/fixes-2026-11/`
     (`README.md` maps each board to its card; PNGs in `png/`, Dot and Colour; bug screenshots in `evidence/`).
   - **Motion system (Batch SM, 2026-11-28): `docs/design/boards/motion-2026-11/README.md`** — every duration, curve and
     transition value; owner-approved 2026-11-28, wins over older motion boards ("Batch SM", SM4, in `docs/archive/HANDOFF-2026-12-24.md`).
     **Owner 2026-12-24: transitions are simple.** Screens, reader and player fade in 150 ms, tabs in 100 ms; no shared
     covers, slides or custom Back animation. Sheets and controls still follow the board.
   - **Remaining cards (V8.2 empty states, A6.6, A6.7, A6.8, AY8): `docs/design/boards/remaining-2026-11/README.md`** — owner-approved 2026-11-28.
   - **`docs/design/boards/INDEX.md`** and `gallery.html`: 139 artboards and 99 individual Dot screens, captured from the owner's Vivaldi session on 2026-11-03. PNGs are in `png/<page>/`; individual Dot screens are in `png/<page>/dot/`. Per-board source is in `html/<page>/`, with original page exports in `exports/`. The index maps exact paths. Archives are reference only.
   - **`docs/design/specs.md`**: the boards for every open task, written out with sizes, colours, states and motion.
     Use these written measurements alongside the relevant screenshot and HTML.
   - `docs/design/boards/*.dc.html` (if present): raw board HTML exported by the owner. The layout is the markup;
     the numbers are in the `renderVals()` script at the bottom.
   - `docs/design/boards/png/*.png`: screenshots of the boards to compare against (see `docs/design/boards/README.md`).
   - `docs/design/README.md`: tokens, nav/rail specs, board index and implementation status.
   If a task's board is in none of these, ask the owner for it instead of inventing a layout.
   Build it for **Dot first**, then check Colour.
3. Build, install on the connected devices, look at a screenshot (see **Test on devices**), and fix what's off.
4. Record the result in `docs/HANDOFF.md` (card Result / log), update the status table in `docs/design/README.md`,
   then report what changed and what you saw on the devices. Codex commits only on its own card branch
   (`tsuzuki/<card>`, owner approved 2026-11-07); Claude reviews and merges into `main` (owner as sole author,
   no push unless asked). **Owner 2026-11-08:** while Claude is out of usage, the Codex *review lane* (HANDOFF
   "Batch T") does Claude's review: it merges passed cards into `main` locally (no push) and uses the tablet and S22.

## Build

Windows machine, Git Bash or PowerShell.

```sh
# JDK 21 is required (the `java` on PATH is JDK 24/25, which this Gradle setup doesn't support).
# Desktop (this repo's usual machine): Android Studio's bundled jbr is 21.0.10.
# Second machine (Android Studio 2026.2 bundles JDK 25 there): Temurin 21.
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
[ -x "$JAVA_HOME/bin/java" ] && "$JAVA_HOME/bin/java" -version 2>&1 | grep -q '"21'   || export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-21.0.13.9-hotspot"
./gradlew :app:compileDebugKotlin     # fast check
./gradlew :app:assembleDebug          # APKs in app/build/outputs/apk/debug/
./gradlew :app:spotlessApply          # format (ktlint) before finishing a task
```

- `spotlessApply` also reformats untouched upstream files and stops on two old upstream lint errors
  (`SettingsNovelReaderScreen.kt`, `LNReaderBackupImporter.kt`). Keep its changes only in files you edited;
  restore any other file it touched with git, so Tsundoku merges stay clean.

- `local.properties` must use forward slashes: `sdk.dir=C:/Users/Manoj/AppData/Local/Android/Sdk`.
- The debug app id is `io.github.manojx2005.tsuzuki.dev` (not `.debug`).
- Kotlin files use LF line endings. When editing from Python on Windows, open files with `newline=''`.

## Test on devices

adb: `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe` (not on PATH).

| Serial | Device | Screen |
|---|---|---|
| `R52Y90HA77L` | Galaxy Tab S11 (SM-X730) | 1600×2560 @ 340 dpi, about 753×1205 dp, so it gets the **rail** and tablet-portrait layout |
| `RZCWA139X1X` | Galaxy S22 (SM-S901E) | 1080×2340, phone layout with the **bottom pill nav** |
| `R5GL23ZYE1V` | Owner's own phone (SM-S948Q) | 1080×2340 @ 450 dpi ≈ 384×832 dp, 120 Hz; runs the **release** app `io.github.manojx2005.tsuzuki` with the owner's real data. Only connected to the second machine; never install debug builds on it without asking |

```sh
ADB="$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
APK=app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
for d in R52Y90HA77L RZCWA139X1X; do
  "$ADB" -s $d shell svc power stayon usb          # keep the screen on while plugged in (owner's request)
  "$ADB" -s $d install -r $APK
  "$ADB" -s $d shell am force-stop io.github.manojx2005.tsuzuki.dev
  "$ADB" -s $d shell monkey -p io.github.manojx2005.tsuzuki.dev -c android.intent.category.LAUNCHER 1
done
"$ADB" -s R52Y90HA77L exec-out screencap -p > tablet.png   # then look at it
"$ADB" -s R52Y90HA77L logcat -d -b crash                   # check for crashes
```

- The devices are set to Japanese, so system strings and Tsundoku's own strings show in Japanese.
- Native libraries are 16 KB-aligned since quickjs-kt 1.0.15; re-check after dependency bumps (see the 16 KB task in the queue).
- Who may use adb: Claude, and the Codex review lane (HANDOFF "Batch T", owner 2026-11-08) on the tablet and S22
  only. Anime-lane implementer threads (Batch AY and the A6 cards) also test their own cards on those two devices
  (owner 2026-11-12), one thread at a time: claim the "Device lock" line in HANDOFF first. Other
  implementer threads never use adb. Nobody installs on `R5GL23ZYE1V` without asking.
- The owner may be using a device while you work. If the screen isn't what you expect, don't tap through system pickers or permission dialogs; ask instead.

## Rules

- **Two themes, one layout.** Screens read colours from `TsuzukiTheme.tokens` (`app/.../presentation/theme/tsuzuki/`)
  and fonts from `MaterialTheme.typography` (display = Doto / Instrument Serif, body = Space Mono / Manrope).
  Don't hardcode theme colours in screens. In Dot, uppercase text with `tokens.case()`-style helpers, keep red
  as the only UI accent. Book covers keep their colours by default (owner 2026-11-15); respect the Appearance
  "Colour covers" preference so a saved grayscale choice still applies.
- **Japanese text** uses a partner font per theme face, chained behind the Latin font in `LnrTypography.kt`
  (Android 10+). Use `MaterialTheme.typography` styles so this applies; never set `fontFamily` directly.
  The Japanese fonts in `res/font/lnr_jp_*.ttf` are subsets (kana + JIS X 0208 kanji) made with the `subset-font`
  npm package; their licences are in `docs/licenses/`.
- **App themes (owner 2026-11-06, card Q12).** Colour and Dot are the only selectable app themes. Stored and
  restored legacy app themes resolve to Colour. Keep the legacy `AppTheme` entries, colour schemes and
  `TsuzukiStyle.NONE` for backup compatibility and Tsundoku merges (keep the `tokens.style != NONE` dispatches).
  The shared novel page choices are Book, Paper, Sepia, Sage, Night, Black and Custom; the saved custom text and
  background colours apply in Custom.
- **Real data only.** Never ship the design's sample numbers. If a tile has no backing data yet (streak, listen,
  source health), leave it out and note it in the task queue.
- **Keep Tsundoku mergeable.** Put new code in `tsuzuki` packages and keep edits to upstream files small
  (already touched: `Navigator.kt`, `CommonMangaItem.kt`, `BaseBrowseItem.kt`, `AppThemePreferenceWidget.kt`, `UpdatesUiItem.kt`, `ListPreferenceWidget.kt`, `SettingsMainScreen.kt`, `HistoryScreen.kt`, `MoreTab.kt`, `ReaderSettingsDialog.kt`, `SettingsAppearanceScreen.kt`, `UiPreferences.kt`, `PreferenceModule.kt`, `HomeScreen.kt`, `MainActivity.kt`, `App.kt`, `TachiyomiTheme.kt`, the two `Lnr*ColorScheme.kt`,
  `MangaCover.kt`, `MangaInfoHeader.kt`, `AppBar.kt`, `LibraryBadges.kt`, `HistoryItem.kt`, `UpdatesUiItem.kt`,
  `MoreScreen.kt`, `res/values/themes.xml`, `MangaScreen.kt` (both), `MangaToolbar.kt`, `ChapterSettingsDialog.kt`,
  `MangaViewModel.kt`, `LibraryContent.kt`, `LibraryPager.kt`, `LibraryViewModel.kt`, `NovelsTab.kt`,
  `presentation-core/.../theme/Color.kt` (`LocalActiveColor`), `NovelReaderAppBars.kt`, `ReaderActivity.kt`, `PreferenceScaffold.kt`, `BasePreferenceWidget.kt`, `TextPreferenceWidget.kt`, `AboutScreen.kt`, `CategoryListItem.kt`, `ExtensionsScreen.kt`, `ExtensionStoresContent.kt`, `ExtensionDetailsScreen.kt`, `GlobalSearchResultItems.kt`, `ui/.../BrowseSourceScreen.kt` (re-indented block, see order 14.9), `BrowseBadges.kt`, `Preference.kt`, `PreferenceItem.kt`, `SettingsLibraryScreen.kt`, `presentation/category/CategoryScreen.kt`, `CategoryFloatingActionButton.kt`, `SourcePriorityScreen.kt`, `ui/setting/SettingsScreen.kt`, `components/DropdownMenu.kt`, `LnrTypography.kt`, `AppLanguageScreen.kt`, `SettingsAdvancedScreen.kt`, `SettingsDataScreen.kt`, `res/xml/locales_config.xml`, `LibraryToolbar.kt`, `BrowseSourceToolbar.kt`, `WebViewScreenContent.kt`, `ReaderTopBar.kt`, `MassImportDialog.kt`, `DownloadHolder.kt`, `DownloadHeaderHolder.kt`, `MigrationConfigScreen.kt`, `JsPluginsTab.kt`, `NovelExtensionsTab.kt`, `ExtensionsTab.kt`, `ImportEpubScreen.kt`, `DownloadQueueScreen.kt`, `presentation/more/NewUpdateScreen.kt`, `presentation/manga/MangaNotesScreen.kt`, `presentation/more/onboarding/{OnboardingScreen,StorageStep,PermissionStep}.kt`, `ui/more/OnboardingScreen.kt`). Prefer a small dispatch at the top of an upstream composable that
  calls a `presentation/tsuzuki/...` version, as `HistoryItem` and `MoreScreen` do.
- **Sources.** Shipped builds (release, preview, foss) come with **no** repositories (owner 2026-11-10). Only the
  debug build seeds default repos, once on first launch, in `eu/kanade/tachiyomi/tsuzuki/DefaultSourceRepos.kt`:
  the LNReader plugin index (novels, via the QuickJS plugin host) and Keiyoushi (`repo.json`, which points at their
  v2 protobuf index; the legacy `index.min.json` only lists an "Outdated App" stub).
- **Reuse the Tsuzuki building blocks** before writing new UI: `TsuzukiPill` / `TsuzukiPillRow`,
  `TsuzukiSectionLabel` (`theme/tsuzuki/TsuzukiPill.kt`), `tsuzukiGroupedTile` (`presentation/tsuzuki/browse/`),
  `TsuzukiTile`, `TsuzukiProgressBar`, `case()` / `tileFill()` / `bodyStyle()` (`theme/tsuzuki/TsuzukiStyleHelpers.kt`)
  and `OneLineAutoSize` for a one-line label that may shrink (not `TextAutoSize.StepBased`: five layouts per label).
  Dialog tabs (`TabbedDialog`), screen tabs (`TabbedScreen`) and preference
  groups (`PreferenceScreen`) already switch to these in the Tsuzuki themes.
- **Additional upstream file touched after the picks merge:** `data/download/Downloader.kt` (recover originals plus partial split images after process death; `de061e0ef`).
- **Small upstream diffs:** don't wrap and re-indent upstream code. Add a slot parameter or a thin wrapper instead
  (see `LibraryToolbar(below = ...)`).
- **Additional already touched file:** `presentation/reader/components/ChapterNavigator.kt` (exclude the invisible width-reserving label from accessibility; layout unchanged).
- **Additional already touched file:** `ui/reader/viewer/ReaderTransitionView.kt` (next-chapter download lookup passed as a lambda to `presentation/tsuzuki/reader/ReaderDownloadStatus.kt`, which runs it on IO).
- **Storage off the caller thread (N20):** `data/download/ChapterContentReader.kt` (public reads are `suspend`, on IO), `data/epub/EpubExportJob.kt` (`readOriginalImages` is `suspend`), `ui/reader/loader/DownloadPageLoader.kt` (`getPages` / `getPageDataStream` on IO), `ui/reader/loader/ChapterLoader.kt` and `ui/reader/ReaderViewModel.kt` (one-line swap to `DownloadManager.isChapterOnDisk`, `tsuzuki/download/ChapterOnDisk.kt`). The synchronous `DownloadProvider` / `DownloadCache` / `DownloadManager` lookups stay for Tsundoku-shared callers.
- **Additional upstream WebView files:** `core/common/.../network/NetworkHelper.kt`, `network/interceptor/CloudflareInterceptor.kt`, `network/interceptor/WebViewInterceptor.kt`, `util/system/WebViewUtil.kt`, `app/.../di/AppModule.kt`, `ui/webview/WebViewActivity.kt`, `ui/webview/WebViewViewModel.kt` (Mihon robustness group; existing rate limiting and Injekt retained).
- **Additional WebView screen adapter:** `ui/webview/WebViewScreen.kt` (header readiness and a separate ViewModel key for each browser route).
- **Restoring a file:** use `git show HEAD:<file> > <file>`.
- **AP batch 2 upstream touches (2026-11-24):** `presentation/updates/UpdatesScreen.kt`, `presentation/updates/UpdatesUiItem.kt`, `ui/updates/UpdatesTab.kt` (mixed book + anime selection in Updates › All via `presentation/tsuzuki/updates/TsuzukiMixedUpdatesSelection.kt`); `presentation/manga/components/MangaInfoHeader.kt` (`MangaSummary`, `MangaActionButton` made `internal` for the anime header).
- **Disk space (owner 2026-11-24):** once a card branch is merged into `main`, remove its worktree and its Gradle output (`build/`, `.gradle/`, `.kotlin/`); keep only the results (move `*/build/review-evidence` to `.worktrees/_evidence/<worktree>/` first; the branch ref stays). Clean throwaway QA/gate worktrees when done. Never remove a worktree with unsaved changes or one another thread is using.
- **Commits:** Claude only when asked; Codex on its own `tsuzuki/<card>` branch when a card is done (never `main` — except the review
  lane merging reviewed cards, Batch T —
  never another card's branch, never amend or rebase someone else's commit). The owner is the sole author: no
  `Co-Authored-By` or "Generated with" trailers.
- **Licences:** Apache-2.0 app. Don't copy GPL code (NovelDokusha and similar); see PLAN.md §1.

- **Installer compatibility files also touched:** `extension/util/ExtensionInstaller.kt`, `ExtensionLoader.kt`, `extension/ExtensionManager.kt`; whole Mihon installer with documented adapters, novel loader features retained.

- **Download provider compatibility:** `data/download/DownloadProvider.kt` now follows Mihon with retained synchronous APIs and novel ZIP support; async caller migration remains open.

- **Anime integration upstream adapters (RV3-S):** `presentation/browse/components/GlobalSearchToolbar.kt`,
  `presentation/more/settings/screen/debug/DebugInfoScreen.kt`, `data/backup/create/BackupOptions.kt`,
  `data/backup/restore/{BackupRestorer,RestoreOptions}.kt`, and the anime API adapter methods in
  `data/track/{anilist/Anilist,anilist/AnilistApi,kitsu/Kitsu,kitsu/KitsuApi,myanimelist/MyAnimeList,myanimelist/MyAnimeListApi}.kt`.
  Existing shared screen/backup hooks listed above also dispatch anime behind `TsuzukiAnime.enabled`.
  `di/AppModule.kt` resolves download protection lazily when episode refresh runs, avoiding a constructor cycle.

## Progress, plan and history

- Live state, Codex queue, owner decisions and log: **`docs/HANDOFF.md`** (the only handoff; don't create others). Older cards, results and log: `docs/archive/`.
- Plan, roles, model tiers, parallelism rules and the anime plan: **`docs/WORKPLAN.md`**.
- The old task queue and orders 1–14 (with per-order notes) are in git: `git show 8f7f12e3b:AGENTS.md`.

- **Overnight 2026-11-06 additional upstream touches (small hooks):** `SourcesScreen.kt`, `GlobalSearchScreen.kt`, `SearchViewModel.kt`, `ExtensionStoresViewModel.kt`, `ExtensionStoresScreen.kt`, `ExtensionsScreen.kt`, `ExtensionDetailsScreen.kt`, `SettingsBrowseScreen.kt`, `SourcePreferences.kt`, `GetExtensionsByType.kt`, `ExtensionLoader.kt`, `ExtensionManager.kt`, `ExtensionInstallReceiver.kt`, `LoadResult.kt`, domain `Extension.kt`, `NovelStatusBar.kt` (body moved into a themed content fn), `ReaderTopBar.kt` (actions lambda), `ReadingModePage.kt` (import aliases), `StatusBarElementsScreen.kt`, `ScanlatorFilterDialog.kt`, `DownloadQueueScreen.kt`/`ViewModel.kt`, `CategoryViewModel.kt`, `categories.sq`/`mangas.sq` (read-only queries), `MangaRepository(Impl)`, `ChapterRepository(Impl)`, `NotificationReceiver.kt`, `Notifications.kt`, `InfoScreen.kt`, `BasePreferences.kt`, `CrashLogUtil.kt`, `NewUpdateScreen(Model).kt`, `TtsPlaybackService.kt`, `NovelWebViewViewer.kt` (find API), `MangaCover.kt` + cover call sites, `app/build.gradle.kts` (debugImplementation anime-player). See docs/UPSTREAM.md and the HANDOFF log for each.

- **Batch Q upstream touches (merged 2026-11-07):** `NovelReaderAppBars.kt` (Tsuzuki row dispatch), `ReaderActivity.kt` / `ReaderViewModel.kt` (visible-chapter next/prev, pending replay), `NovelViewer.kt`, `NovelWebViewViewer.kt`, `NovelWebViewStyler.kt` (themed chapter-end card + `assets/novel-reader/chapter-end-card.js`), `ThemeUtils.kt`, `ReaderPreferences.kt`, `NovelPage.kt` (Tsundoku theme lists removed, Q12), `SettingsNovelReaderScreen.kt`, `SettingsAppearanceScreen.kt`, `AppThemePreferenceWidget.kt`, `UiPreferences.kt`, `PreferenceRestorer.kt`, `App.kt` (theme + shelf migrations), `LNReaderBackupImporter.kt` (LN Default → system shelf), `LibraryTabs.kt`, `LibraryContent.kt`, `LibraryTab.kt`, `LibraryViewModel.kt`, `NovelsTab.kt`, `MangaScreen.kt`, `MangaInfoHeader.kt` (hourglass tile wrapped in an `if` — small re-indent), `MangaToolbar.kt`, `MangaViewModel.kt`, `BrowseTab.kt`, `SourcesScreen.kt`, `TabbedScreen.kt`, `HomeScreen.kt`, `MoreTab.kt`, `MoreScreen.kt`.

- **v0.1 release upstream touches (2026-11-07):** `App.kt` (one line schedules `tsuzuki/update/TsuzukiAppUpdateJob`), `MainActivity.kt` (update-notification tap opens `NewUpdateScreen`; launch check skips if it is already open), `presentation/browse/MigrateSourceScreen.kt` (dispatch to `tsuzuki/browse/TsuzukiMigrateSourceList.kt`), `domain/.../download/service/NovelDownloadPreferences.kt` (faster pacing defaults: 1 s + 0.5 s jitter, 2 permits, 2 books at once; owner 2026-11-07), `domain/ui/model/ThemeMode.kt` (one-line hook: Dot and Colour always use night mode via `theme/tsuzuki/TsuzukiThemeMode.kt`; the System/Light/Dark switch is removed from Appearance, owner 2026-11-07), `data/.../release/ReleaseServiceImpl.kt` (preview builds read the release list, newest `r…` tag), `domain/.../release/interactor/GetApplicationRelease.kt` (ignore the other channel's tag), `.github/workflows/release.yml` (rewritten for Tsuzuki), `app/google-services.json` (deleted), `CHANGELOG.md` (Tsuzuki's own; Tsundoku's in `docs/CHANGELOG-tsundoku.md`).

- **Batch Q part 2 upstream touches (merged 2026-11-07):** Q9: `AppBar.kt`, `HistoryScreen.kt`, `HistoryItem.kt`, `HistoryTab.kt`, `CommonMangaItem.kt`, `LibraryToolbar.kt`, `MangaScreen.kt` (both), `MangaBottomActionMenu.kt`, `MangaChapterListItem.kt`, `MangaToolbar.kt`, `PreferenceScaffold.kt`, `PreferenceScreen.kt`, `UpdatesScreen.kt`, `UpdatesUiItem.kt`, `UpdatesTab.kt`, `UpdatesViewModel.kt`, `LibraryTab.kt`, `LibraryViewModel.kt`, `NovelsTab.kt`, `MangaViewModel.kt`; Q8: `ChapterHeader.kt`; Q11: `NovelPage.kt`, `ReaderSettingsDialog.kt`, presentation-core `SettingsItems.kt` (opt-in `LocalStackedSettingsLabel`); X1: `ReaderActivity.kt` / `ReaderViewModel.kt` (now one-line calls into `presentation/tsuzuki/reader/`); X3: `Preference.kt`, `PreferenceItem.kt`, `SettingsTranslationScreen.kt`, `EditTextPreferenceWidget.kt`; X4: `MigrationConfigScreen.kt`, `MigrationConfigScreenSheet.kt`; Claude fixes: `TabbedScreen.kt` (custom header → `TsuzukiPagerHeader`), `NovelTextRenderer.kt` (`removeBlankLines()`).

- **Batch T RV1 upstream touches:** `TtsController.kt` (voice label adapter), `GetUpcomingManga.kt` (eligible-book lookup), `NovelImageGetter.kt` (illustration sizing), `NovelTextRenderer.kt` (illustration span reflow), `NovelWebViewStyler.kt` (reader column CSS).

- **RV2 upstream touches (2026-11-13):** `data/backup/BackupFileValidator.kt`, `BackupProtoReader.kt`, `create/BackupCreateJob.kt`, `create/BackupCreator.kt`, `presentation/more/settings/screen/data/RestoreBackupScreen.kt`, and `ui/reader/viewer/text/webview/NovelWebViewDocumentBuilder.kt` (backup validation/counts and paged recap separation; other reader/settings hooks were already listed).
- **AY2 upstream touch (2026-11-21):** `data/backup/create/creators/PreferenceBackupCreator.kt` (one `.plus(...)` hook appending anime source settings from `tsuzuki/anime/backup/AnimeSourcePreferencesBackup.kt`; the restorer already restores `source_<id>` by name).
- **AY6 (2026-11-21):** `app/proguard-rules.pro` keeps `network.JavaScriptEngine` (R8 dropped the constructor extensions call); new `source-api` files `util/CoroutinesExtensions.kt` and `util/JsonExtensions.kt` (extensions-lib helpers). Re-run `scripts/anime-abi/` after dependency bumps (its README).
- **ERR1 upstream touches (2026-11-14):** `presentation/browse/BrowseSourceScreen.kt`, `presentation/browse/MigrateSearchScreen.kt`, `presentation/browse/GlobalSearchScreen.kt`, `ui/browse/source/globalsearch/{SearchViewModel,GlobalSearchScreen,NovelGlobalSearchScreen}.kt`, `ui/browse/migration/search/MigrateSearchScreen.kt`, `ui/reader/viewer/ReaderProgressIndicator.kt`, `viewer/pager/PagerPageHolder.kt`, `viewer/webtoon/WebtoonPageHolder.kt`, `viewer/text/textview/NovelTextViewInlineFeedback.kt`, `viewer/text/webview/NovelWebViewInlineFeedback.kt` (small dispatches to `presentation/tsuzuki/components/TsuzukiErrorState.kt` and `tsuzuki/error/ErrorCopy.kt`; per-source search retry).

- **V8.3 migration source kind (2026-11-19):** `mihon/feature/migration/config/MigrationConfigScreen.kt` (Model takes the book ids, filters targets by kind, merges saved sources), `mihon/feature/migration/list/MigrationListViewModel.kt` and `ui/browse/migration/search/MigrateSearchViewModel.kt` (one filter each); logic in `tsuzuki/migration/MigrationSourceKind.kt`.
- **V8.4 (2026-11-19):** `MigrationConfigScreen.kt` (source row: name + badge in one weighted row so language pills align) and `ui/browse/migration/manga/MigrateMangaScreen.kt` (Tsuzuki dispatch to `TsuzukiMigrateBookRow`).
- **READER-JP-FONT (2026-11-19):** `ui/reader/viewer/text/textview/NovelViewer.kt` (Literata branch calls `presentation/tsuzuki/reader/readingTypeface()` first: Literata + bundled Noto Serif JP, Android 10+).
- **STR3 (2026-11-19):** `SettingsTrackingScreen.kt` — 32 hardcoded English titles/subtitles/info/instructions/toast replaced by `tsz_track_*` resources (literal swaps only).
- **STR4:** `presentation/library/LibrarySettingsDialog.kt` — hardcoded English labels/content descriptions replaced by `tsz_libsettings_*` and existing resources (literal swaps only).
- **STR6 (2026-11-24):** hardcoded English replaced by `tsz_str6_*` / existing string resources (literal swaps only; two private helpers in `ImportEpubScreen.kt` gained `@Composable`): `ui/library/ImportEpubScreen.kt`, `presentation/manga/components/EditMangaDialog.kt`, `presentation/library/components/MassImportDialog.kt`, `SettingsLibraryScreen.kt`, `SettingsAdvancedScreen.kt`, `ui/browse/source/browse/{SourceFilterDialog,FilterPresetsDialog}.kt`, `ui/browse/migration/manga/QuickMigrateDialogs.kt`, `ui/webview/TrackerWebViewLoginActivity.kt`.
- **AY9 preview adapters:** `App.kt` (Coil model fetcher/keyer registration), `di/AppModule.kt` (frame-store factory and cleanup callback). All frame capture, storage, fetch and UI logic lives in Tsuzuki anime packages.
- **AY-INT (2026-11-19, in progress):** `SettingsMainScreen.kt` (anime player row filtered in composition, `isAnimeOnly`), `SettingsSearchScreen.kt` (anime player entries from `presentation/tsuzuki/settings/AnimeSettingsSearch.kt` while anime is on), `ui/download/DownloadQueueScreen.kt` (passes queued anime count to the Tsuzuki header), `presentation/category/CategoryScreen.kt` (top-bar `actions` slot → `tsuzuki/category/TsuzukiAnimeShelvesAction.kt`), `SettingsTrackingScreen.kt` (one spread line → `tsuzuki/settings/AnimeTrackingPreference.kt`). 2026-11-20: `presentation/history/HistoryScreen.kt` (`HistoryUiModel.Anime` + All merge via `presentation/tsuzuki/history/TsuzukiMixedHistory.kt`), `ui/history/HistoryTab.kt` and `presentation/history/components/HistoryDialogs.kt` (clear-all also clears anime; optional `note`), `ui/updates/UpdatesViewModel.kt` (one line: Update library also starts `AnimeLibraryUpdateJob`), data `anime_history.sq` (`clearAllHistory`, `refreshAllAnimeLastSeen`).
- **PERF-START-2-F2 (2026-11-21):** `source/AndroidSourceManager.kt` (combine the after-scan flows; `isInitialized` only with a map built from both completed scans), one property each in `extension/ExtensionManager.kt` and `jsplugin/JsPluginManager.kt` (`…AfterScan`, helper `tsuzuki/update/SourcesAfterScan.kt`). The synchronous WebView user-agent warm-up in `App.kt` stays (part 2 dropped).
- **TTS-SETTINGS upstream adapters (2026-11-15):** `SettingsMainScreen.kt`, `SettingsSearchScreen.kt`, `SettingsNovelReaderScreen.kt` add the dedicated Tsuzuki TTS settings entry; manifest queries installed TTS services. Listen dock/panel/settings use `presentation/tsuzuki/`; no neural runtime gate changes.

- **TTS-SETTINGS playback adapter:** `TtsController.kt` also closes an active queue when pausing during the silent gap before a pending handoff; queue/resume regression test included.

- **KOKORO-INTEGRATION upstream touches (2026-11-15, Debug-only Kokoro listening test):** `App.kt` (a worker process `:neural_tts` returns before Injekt/telemetry setup), `ui/reader/viewer/text/shared/TtsController.kt` (delegates neural playback, per-chunk phone fallback and engine-specific re-chunking to `tsuzuki/tts/NeuralSession.kt` / `TtsChunker.kt`; two optional constructor hooks), `ui/reader/viewer/text/shared/TtsTextUtils.kt` (`allowLongWords` flag so neural chunks never exceed 180 characters), `app/build.gradle.kts` (pinned `debugImplementation` of the source-built AAR; `verifyKokoroRuntime` hash check; release, preview and FOSS never depend on it), `app/src/debug/AndroidManifest.xml` (`:neural_tts` service), `TtsSettingsScreen.kt` (one call into `presentation/tsuzuki/settings/KokoroTestSettings.kt`), `.gitattributes` (AAR binary). `app/libs/*.aar` stays untracked pending an owner decision.

- **KOKORO-RELEASE (0.2.1, owner 2026-11-22):** the Kokoro voice ships in every arm64-v8a build. `KokoroTtsService` and its `:neural_tts` service moved to the main source set; `app/libs/sherpa-onnx-2.0.1-tsuzuki-kokoro-arm64.aar` is committed and `implementation` for all variants, hash-checked by `verifyKokoroRuntime` before every `pre*Build`; R8 keeps `com.k2fsa.sherpa.onnx.**` and `KokoroProgressCallback`. Pack manifest in `app/src/main/assets/kokoro-test-manifest.json` (name kept), pack built by `scripts/package-kokoro-cmu-test.py`, hosted as GitHub release `voices-v1`. Licences in About via `app/aboutlibraries/` and `docs/licenses/neural-tts/`.
- **More voices pack (2026-11-29, owner approved download + publish):** `scripts/package-kokoro-v1en.py` builds `kokoro-v1en.zip` (Kokoro v1.0 int8 from k2-fsa `kokoro-int8-multi-lang-v1_0`, SHA-256 `72c34723…0653`, plus the same reviewed CMUdict lexicon); manifest in `app/src/main/assets/kokoro-v1en-manifest.json`; hosted as GitHub release `voices-v2`. Voices and packs: `tsuzuki/tts/KokoroVoices.kt` (27 English voices from speaker ids 0–27, `am_santa` left out).
- **TTS audio ahead (2026-11-29):** `data/download/NovelDownloadEngine.kt` (one line in `onDownloaded` → `tsuzuki/tts/KokoroPrepareJob.kt` `prepareKokoroAfterDownload`), `presentation/manga/components/MangaBottomActionMenu.kt` (`onPrepareAudioClicked` slot passed to the Tsuzuki bar and the stock overflow), `presentation/manga/MangaScreen.kt` (one argument → `presentation/tsuzuki/reader/KokoroPrepareAction.kt`). Kokoro engines, saved audio, chunking and the prepare job live in `tsuzuki/tts/`.
- **A5.4 / V8.7 (2026-11-28):** `ui/setting/track/TrackLoginActivity.kt` (one `simkl-auth` line → `tsuzuki/anime/track/simkl/SimklAuth.kt`), `SettingsTrackingScreen.kt` (logout lambda passed to `animeTrackingPreferences`), manifest (`tsuzuki://simkl-auth`), `ExtensionsScreen.kt` (JS badge colour), `ui/browse/extension/details/SourcePreferencesScreen.kt` (two string swaps).
- **Whole-app check (2026-12-24):** `mihon/feature/migration/list/search/BaseSmartSearchEngine.kt`, `jsplugin/library/JSLibraryProvider.kt`, `jsplugin/source/JsSource.kt`, `jsplugin/JsPluginManager.kt`, `jsplugin/library/JsWebViewFetcher.kt` (new, from Tsundoku), `ui/browse/extension/details/SourcePreferencesScreen.kt`, `ui/browse/extension/NovelExtensionReposScreen.kt` (one line → `presentation/tsuzuki/browse/RepoLinkConfirmDialog.kt`), `data/.../source/SourcePagingSource.kt`, `util/chapter/ChapterImageEmbedder.kt`, `ui/reader/viewer/text/shared/{RegexReplacementsProcessor,RegexTimeout,HtmlUtils}.kt` (HtmlUtils: one line → `tsuzuki/reader/NovelActiveContent.kt`), `ui/webview/TrackerWebViewLoginActivity.kt` (cookie logs removed), `TranslationPreferences.kt`, `StorageManager.kt`, `NetworkPreferences.kt`, `SettingsDownloadScreen.kt` (one line → `animeDownloadNewPreference`), `MangaInfoHeader.kt` (names through `tidyPeopleNames`), `gradle/libs.versions.toml` (navigationevent).
- **ANIME-GAPS (2026-12-24):** `data/track/shikimori/{Shikimori,ShikimoriApi}.kt`, `data/track/bangumi/{Bangumi,BangumiApi}.kt` (one accessor each for the anime APIs in `tsuzuki/anime/track/`; they reuse the signed-in client).
- **AG1–AG4 anime gap adapters (2026-12-24):** `data/backup/create/creators/PreferenceBackupCreator.kt` and
  `data/backup/restore/BackupRestorer.kt` export and remap anime shelf preferences. `SettingsLibraryScreen.kt`,
  `SettingsDownloadScreen.kt` and `AnimeTrackingPreference.kt` expose the corresponding shelf, download and tracker
  controls. The player, details, catalogue, calendar and download logic is in Tsuzuki packages.
- **Phase 1 fixes (2026-12-24):** P1.1/P1.6: `data/track/shikimori/dto/SMOAuth.kt`,
  `data/track/kavita/{Kavita,KavitaInterceptor}.kt`, `data/track/mangaupdates/{MangaUpdatesApi,dto/MUListItem}.kt`,
  `data/track/myanimelist/dto/MALManga.kt`, `domain/track/interactor/{SyncChapterProgressWithTrack,TrackChapter}.kt`,
  `presentation/track/TrackerSearch.kt`; `util/system/ContextExtensions.kt`, link and picker callers use
  `tsuzuki/StartOrToast.kt` (`startActivityOrToast`, `launchOrToast`; use these for any new link or picker).
  P1.3: `ui/reader/loader/{HttpPageLoader,PageLoader}.kt`, `source-api/.../online/HttpSource.kt` (`getImage`),
  `data/download/Downloader.kt`. P1.4: `core/common/.../network/NetworkPreferences.kt`.
  P1.5: `ui/reader/viewer/text/shared/HtmlUtils.kt`, `textview/NovelViewer.kt`,
  `webview/{NovelWebViewViewer,NovelWebViewStyler,NovelWebViewChapterMeta,NovelWebViewImageCache}.kt`, new from Tsundoku
  `webview/{NovelWebViewHosts,NovelWebViewRemoteImageClient}.kt`, `ui/reader/{ReaderActivity,ReaderViewModel}.kt`,
  `ui/reader/model/ReaderChapter.kt`, `SettingsAdvancedScreen.kt`, `assets/novel-reader/{fragment-links,paged-reader}.js`.
  P1.7: `data/translation/` (service, cache policy, HTML helpers, engines, new `engine/ModelLists.kt`),
  `source/SourceExtensions.kt`, both `MangaScreen.kt`, `MangaViewModel.kt`, `SettingsTranslationScreen.kt`,
  `mihon/core/migration/migrations/{Migrations,HuggingFaceEngineIdMigration}.kt`, `TranslatedChapterRepositoryImpl.kt`,
  domain `translation/model/TranslationEngine.kt` and `translation/service/TranslationPreferences.kt`.

- **P1.8 (2026-12-24):** `data/track/TrackerManager.kt` (`loggedInTrackersFlow()` is one shared flow, `tsuzuki/track/SharedWhileUsed.kt`).
- **P2.1 Settings adapters (2026-12-24):** `SettingsMainScreen.kt`, `SettingsSearchScreen.kt`, `SettingsDownloadScreen.kt`,
  `SettingsNovelDownloadScreen.kt`, `PreferenceItem.kt`, `BasePreferenceWidget.kt`, `ui/setting/SettingsScreen.kt` (one Reader
  and one Downloads page; logic in `presentation/tsuzuki/settings/`).
- **P2.4 smaller Browse top (2026-12-24):** `presentation/components/TabbedScreen.kt` (`titleContent` slot) and
  `ui/browse/BrowseTab.kt`; the pills and the folded buttons are in `presentation/tsuzuki/browse/TsuzukiBrowseHeader.kt`.
  **The owner rejected a new Browse and Home on 2026-12-24: keep the older layouts.**
- **P2.4b source-health adapters:** `NetworkHelper.kt` installs the passive recorder and `CloudflareInterceptor.kt` exposes its existing typed challenge result. `HttpSource.kt`, `AnimeHttpSource.kt`, `SourcePagingSource.kt`, `SearchViewModel.kt`, `UpdateMangaFromRemote.kt`, `SmartSourceSearchEngine.kt`, `MassImport.kt`, `DeeplinkResolver.kt`, `MassImportJob.kt`, and `JSLibraryProvider.kt` / `PluginRuntime.kt` / `JsSource.kt` carry in-process source tags. `AppModule.kt` wires the shared store. Legacy `SourcesScreen.kt`, `SourcesTab.kt`, and `NovelSourcesTab.kt` link to the restored screen or display its status marks. The database table is added by `40.sqm`.
- **P2.5 / P2.6 search options and matching menus (2026-12-25):** `LibraryToolbar.kt` (search options button while searching,
  `onClickUpdateCategory` slot), `LibrarySettingsDialog.kt` (search block removed), `LibraryTab.kt`, `NovelsTab.kt` (one line
  each), `MangaToolbar.kt`, `MangaBottomActionMenu.kt` (labels). **`docs/design/ACTIONS.md` lists where each action is for
  books and anime: update it when you add or move one.**
- **Library categories in the title (owner 2026-12-25):** `LibraryToolbar.kt` (`LibraryToolbarTitle.categories`),
  `LibraryContent.kt` (`categoryJump`), `LibraryTab.kt`, `NovelsTab.kt`, `LibraryViewModel.kt` (totals removed),
  `LibrarySettingsDialog.kt` (tab switches only in the stock style). Logic in `presentation/tsuzuki/library/LibraryCategoryTitle.kt`.
  **Do not bring back a category bar.**
- **Old branches ported (2026-12-25):** `SearchableSettings.kt` (reset texts translated), `InfoWidget.kt` (one line →
  `presentation/tsuzuki/settings/TsuzukiPreferenceInfo.kt`), and the app name in the requests of `data/track/`: `AnilistInterceptor.kt`,
  `KavitaApi.kt`, `KavitaInterceptor.kt`, `KitsuInterceptor.kt`, `KomgaApi.kt`, `MangaBakaApi.kt`, `MangaUpdatesInterceptor.kt`,
  `MyAnimeListInterceptor.kt`. Shikimori and Bangumi keep "Tsundoku" while they use its registered client.
- **P3.3 Browse (2026-12-25):** `domain/source/model/FilterPreset.kt` (`isFavorite`), `domain/source/interactor/ManageFilterPresets.kt`
  (favourites; filters inside groups; presets match filters by name), `ui/browse/source/browse/BrowseSourceViewModel.kt`,
  `BrowseSourceScreen.kt` and `FilterPresetsDialog.kt` (one call each). Chips in `presentation/tsuzuki/browse/FavouritePresetChips.kt`.
  Search in long filter groups (`FilterGroupSearch.kt`): `ui/browse/source/browse/SourceFilterDialog.kt`.
  Refresh by type (`tsuzuki/update/ExtensionTypeRefresh.kt`): `extension/ExtensionManager.kt`, `extension/api/ExtensionApi.kt`,
  `ui/browse/extension/{ExtensionsViewModel,NovelExtensionsViewModel,ExtensionsTab,NovelExtensionsTab}.kt`.
  No wait for a source that isn't installed (`findUntilLoaded` in `tsuzuki/update/SourcesReady.kt`): `ui/reader/loader/ChapterLoader.kt`.
- **P3.1a tracking offered on add (2026-12-25):** `domain/track/service/TrackPreferences.kt` (`trackOnAddingToLibrary`),
  `SettingsTrackingScreen.kt` (its switch, for books and anime), `MangaViewModel.kt` (`offerTracking()`). Rule in
  `tsuzuki/track/OfferTracking.kt`.
- **Novel reader (2026-12-25):** P1.5b failed pictures: `ui/reader/viewer/text/textview/{NovelImageGetter,NovelTextRenderer,NovelViewer,ChapterTextBlock}.kt`,
  `webview/{NovelWebViewStyler,NovelWebViewDocumentBuilder,NovelWebViewViewer,NovelWebViewImageCache}.kt`. The box is drawn in
  `tsuzuki/reader/FailedPicture.kt` and `assets/novel-reader/failed-pictures.js`; saved edits go through its `chapterHtml()`.
- **Small flaws, old branches, accessibility (night of 2026-12-25):** `LibraryPager.kt`, both `MangaScreen.kt`, `DuplicateMangaDialog.kt`,
  `MangaToolbar.kt`, `MangaInfoHeader.kt`, `ui/.../BrowseSourceScreen.kt`, `NovelsTab.kt`, `LibraryViewModel.kt`, `SearchableSettings.kt`,
  `InfoWidget.kt`, `BasePreferenceWidget.kt`, `NovelReaderAppBars.kt`, `data/track/mangabaka/MangaBakaApi.kt`, `MainActivity.kt`,
  `ReaderActivity.kt`, `ReaderViewModel.kt`, `NovelViewer.kt`, `NovelWebViewViewer.kt`. Spoken names: `CategoryFloatingActionButton.kt`,
  `MigrateMangaScreen.kt`, `MigrateSourceSearchScreen.kt`, `MigrationConfigScreen.kt`, `DownloadQueueScreen.kt`, `UpdatesUiItem.kt`.
  **An extended floating button only reads out its icon, never its text: always give the icon a `contentDescription`.**
  For a one-word label that must fit at large text sizes, use `oneWordMinSize()` with `OneLineAutoSize` or `WholeWordAutoSize`.
- **P3.2 smarter updates (2026-12-25, Mihon `292381662`, `ba4481525`, `b8070cdc9`):** domain
  `manga/interactor/{FetchInterval,ReleaseSchedule,ReleasePattern}.kt` (ours use millisecond dates; `episodeFetchInterval`
  is the entry point for anime), `library/model/LibraryMangaForUpdate.kt`, data `mangas.sq` (`libraryForUpdate`),
  `MangaMapper.kt`, `MangaRepositoryImpl.kt`, `SyncChaptersWithSource.kt`, `UpdateManga.kt`, `LibraryUpdateJob.kt`,
  `data/backup/models/BackupManga.kt` (field 113), `create/creators/MangaBackupCreator.kt`, `restore/restorers/MangaRestorer.kt`.
- **P3.6 chapters without a translator group (2026-12-25):** `domain/chapter/interactor/{GetAvailableScanlators,SyncChaptersWithSource}.kt`,
  `presentation/manga/components/ScanlatorFilterDialog.kt`, `MangaViewModel.kt` (one line: count again after hiding groups),
  data `chapters.sq`, `mangas.sq`, `updates.sq` and `41.sqm`. An empty name in `excluded_scanlators` means "no group", so every
  join on that table needs `coalesce(scanlator, '')`. Choices and counts: `tsuzuki/library/ChapterGroups.kt`.
- **P3.9 Ctrl + wheel zoom in the manga reader (2026-12-25):** `ui/reader/viewer/ReaderPageImageView.kt` (`zoomBy`),
  `viewer/pager/PagerViewer.kt`, `viewer/webtoon/{WebtoonViewer,WebtoonRecyclerView}.kt` (`zoomAt`). Logic in
  `tsuzuki/reader/MangaWheelZoom.kt`; the wheel without Ctrl does what it did.
- **R3 how far the volume keys scroll in the novel reader (2026-12-25, Tsundoku `39ca6ff5b`, same key and values):**
  `ReaderPreferences.kt` (`novelVolumeKeysScrollAmount`), `NovelViewer.kt`, `NovelWebViewViewer.kt`, `NovelPage.kt`,
  `SettingsNovelReaderScreen.kt` (one call each). Logic in `tsuzuki/reader/VolumeKeyScroll.kt`, the row in
  `presentation/tsuzuki/novel/VolumeKeyScrollSetting.kt`.
- **R1 links between chapters (2026-12-25, Tsundoku `3d4ad134b`, `26b6ca2e2`):** `ui/reader/{ReaderActivity,ReaderViewModel}.kt`,
  `ui/reader/model/ViewerChapters.kt` (`landing`), `textview/{NovelViewer,NovelTextRenderer,ChapterTextBlock,LinkOnlyMovementMethod}.kt`,
  `webview/{NovelWebViewViewer,NovelWebViewStyler}.kt`, `assets/novel-reader/fragment-links.js`. Logic in
  `tsuzuki/reader/{NovelChapterLinks,NovelLookUp,NovelAnchors,NovelTextPlaces}.kt`, `presentation/tsuzuki/reader/TsuzukiNovelLinks.kt`
  and `assets/novel-reader/novel-links.js`. **While `novelLookUp` is active no reading progress is saved.** Names of chapters
  without a title (`presentation/tsuzuki/novel/ChapterTitleOrNumber.kt`, for showing only, never to find a download):
  `ChapterSearchScreen.kt`, `MangaScreen.kt`, `ChapterTransition.kt`, `ChapterNumberFormatter.kt`, `DownloadNotifier.kt`,
  `DownloadHolder.kt`, `DownloadQueueScreen.kt`, `DownloadQueueViewModel.kt`.
- **R2 pictures and "Read from here" when listening (2026-12-25, Tsundoku `3d4ad134b`):** `ui/reader/viewer/text/shared/{TtsController,TtsTextUtils}.kt`,
  `textview/NovelViewer.kt`, `webview/NovelWebViewViewer.kt`. Logic in `tsuzuki/tts/{TtsChunker,SpokenPicture}.kt`. **A picture stays
  U+FFFC in the text and the chunks; the word for it goes only into the string handed to the voice**, through `kokoroText` both when
  listening and in `KokoroPrepareJob`, as saved audio is found by the exact text.
- **V1 review fixes and reader checks (2026-12-25):** `extension/ExtensionManager.kt`, `extension/api/ExtensionApi.kt`,
  `data/.../repository/ExtensionStoreRepositoryImpl.kt`, `domain/.../repository/ExtensionStoreRepository.kt` (a store that fails to
  load is reported, so its entries stay), `restore/restorers/MangaRestorer.kt` (counts after a restore), `presentation/util/Navigator.kt`
  (Back after a theme change), `ui/reader/ReaderActivity.kt` (Play calls `startTtsFromViewport()`, never `startTts()`),
  `ui/reader/ReaderViewModel.kt` and both novel viewers (`onNovelJump`: a chosen step back is saved, `tsuzuki/reader/NovelJump.kt`).
- **Tsundoku fixes taken one by one (2026-12-25, `docs/UPSTREAM.md`):** `MassImport.kt`, `DeeplinkResolver.kt`, `MassImportJob.kt`,
  `MassImportStore.kt`, `NovelStatusBar.kt`, `source/custom/{CustomNovelSource,CustomSourceManager}.kt`, `ui/customsource/`,
  `ui/browse/source/custom/CustomSourcesScreen.kt`, `ui/library/duplicate/`, `FindDuplicateNovels.kt`, `LibraryClearJob.kt`,
  `DownloadManager.kt`, `EpubReader.kt`, `MangaRepository(Impl).kt`, `mangas.sq` (one read-only query), `source-local/` (delete by exact entry),
  `ui/reader/loader/`, `viewer/text/shared/NovelPageLoader.kt`, `NovelViewer.kt`, `BrowseSourceScreen.kt`, `BrowseSourceViewModel.kt`,
  `LNReaderBackupImporter.kt`. Merging all of Tsundoku was tried and dropped: one of its migrations clashes with one we shipped.
- **Names in Updates (2026-12-25):** data `updates.sq` and `UpdatesRepositoryImpl.kt`, domain `UpdatesWithRelations.kt` (`chapterNumber`),
  `presentation/updates/UpdatesUiItem.kt` (one line → `presentation/tsuzuki/updates/UpdatesChapterName.kt`).
- **Long words (2026-12-25):** `presentation/components/AppBar.kt` (title shrinks before it is cut), `presentation/updates/UpdatesScreen.kt` and
  `ui/home/HomeScreen.kt` (one line each, `tsz_nav_*`). Check new labels in German and French in Dot, whose font is the widest:
  `adb shell cmd locale set-app-locales <app id> --user 0 --locales de` (`--locales ""` puts it back).
- **Turning the phone in a novel (2026-12-25):** `textview/{NovelViewer,NovelTextRenderer}.kt`, `ui/reader/ReaderViewModel.kt` (no reload for novels when
  the orientation changes). Logic in `tsuzuki/reader/NovelScrollView.kt` and `joinChunks` (`NovelTextPlaces.kt`). **A scroll position in pixels is
  only valid for one text width: keep a character offset (`placeAt` / `lineTopOf`).**
- **Page mode of the web view (2026-12-25):** `assets/novel-reader/{paged-reader,reader-chrome}.js` (space for the listening bar). **The anchor
  `pageAnchor` stays the same until the reader turns the page: a reflow that takes a new one moves them back.**
- **Translated texts (2026-12-25):** `presentation/manga/components/TranslateMangaDetailsDialog.kt` (errors, Save, Cancel; literal swaps).
- **C4 (2026-12-25):** `ui/download/DownloadQueueScreen.kt` and `ui/more/MoreTab.kt` ask small tested functions what to show (`ui/download/DownloadQueuePresentation.kt`).
- **Damaged entries in backups (E2, 2026-12-25):** `data/backup/restore/{BackupRestorer,LNReaderBackupImporter}.kt` skip and report a book that can't be read.
  `data/backup/BackupFileValidator.kt`: `skipDamaged` is only for the restore screen; the check of a backup just written stays strict.
- **Tall pictures in page mode (E3, 2026-12-25):** `webview/NovelWebViewDocumentBuilder.kt` and `paged-reader.js` (`--tsz-page-height`: a page can't scroll).
- **Kept when the screen turns (F2, 2026-12-25):** the translation of a book's details runs in `MangaViewModel.kt` (logic in
  `data/translation/MangaDetailsTranslationPreview.kt`), not in the dialog. Dialogs keep ids and typed text with `rememberSaveable`,
  **never passwords or long lists** (the saved state has a size limit). "Edit info" saves on Close and Back, for books and anime.
- **Listening in the web view (E4, 2026-12-25):** `assets/novel-reader/novel-speech.js` is the only place that decides which paragraphs and
  pictures are read; `NovelWebViewViewer.kt` highlights by its `elements()`. The translation engines return an empty message when they
  have none, and the screens show `tsz_translation_failed`.
- **Typed text and running work (G1, 2026-12-25):** `MainActivity` and the anime catalogue are rebuilt when the phone turns; the reader and the
  player are not. Short text and switches: `rememberSaveable`. Long lists, objects and anything secret-like: `retain` (survives a turn, never
  written to the saved state). Work that must not stop: `rememberRetainedScope()` in `presentation/tsuzuki/components/RetainedScope.kt`.
  Touched: `ImportEpubScreen.kt`, `MassImportDialog.kt`, `SettingsAdvancedScreen.kt`, `CategoryDialogs.kt`, `SourcesScreen.kt`, `NovelPage.kt`,
  `NovelExtensionReposScreen.kt`, `JsPluginsTab.kt`, `FilterPresetsDialog.kt`, `SourceFilterDialog.kt`, `CustomSourcesScreen.kt`, `CreateCustomSourceScreen.kt`.
- **Long EPUBs (2026-12-25):** `ArchiveReader.getInputStream` reads the archive from its start on every call, so **never call it once per
  chapter**. `EpubReader.kt` (`getFirstImageFromPages`), `EpubReaderExtensions.kt`, `LocalSource.kt`. `ImportEpub.kt` writes `details.json` for every
  book through `MangaDetails`.
- **Texts (G2, 2026-12-25):** every text a person sees or hears comes from the resources, also in notifications, messages and `contentDescription`.
  `SameWordForTwoChoicesTest` fails when two choices of one group read the same in a language. Texts moved to resources in:
  `BrowseSourceToolbar.kt`, `BrowseSourceScreen.kt`, `SettingsTrackingScreen.kt`, `NovelExtensionReposScreen.kt`, `NovelReaderAppBars.kt`, `NovelStatusBar.kt`,
  `QuotesSheet.kt`, `ReaderBottomBarEditorSheet.kt`, `TrackerSearch.kt`, `MigrateMangaScreen.kt`, `LibraryExportJob.kt`, `MassImportJob.kt`, `LibraryUpdateJob.kt`,
  `LibraryViewModel.kt`, `UpdatesViewModel.kt`, `DownloadQueueViewModel.kt`, `CrashLogUtil.kt`, `SourceTrackerDispatcher.kt`, `Notifications.kt`,
  `TtsPlaybackService.kt`, `ImportEpub.kt`, `LibrarySettingsDialog.kt`, presentation-core `SettingsItems.kt`.
- **Restoring a backup (G3, 2026-12-25):** `data/backup/restore/{BackupRestorer,LNReaderBackupImporter}.kt`, `restorers/{MangaRestorer,PreferenceRestorer}.kt`,
  data `mangas.sq` (`finishRestore`). The higher `version` wins, but a book not in the library here takes the
  backup's values; the other one only fills what is empty; progress never goes down. **Every restore of a book ends with `finishRestore`**, or later
  changes to it do not raise its version. A category is found by name **and** kind (books or manga).
- **Own sources and error lists (G5, 2026-12-25):** `source/custom/{CustomNovelSource,CustomSourceManager}.kt`, `ui/customsource/{ElementSelectorScreen,ElementSelectorViewModel}.kt`,
  `ui/browse/source/custom/CustomSourcesScreen.kt`, `ui/browse/source/browse/BrowseSourceScreen.kt`, `util/source/SourceUrlUtil.kt`, `data/translation/TranslationService.kt`,
  `presentation/manga/MangaScreen.kt` (one line: a chapter without a number shows its name). Texts in `tsuzuki/source/OwnSourceTexts.kt` and `tsuzuki/translation/TranslationErrorText.kt`.
  **A stored path of an own source belongs behind `addressBase`, never behind `baseUrl`**, which may be a page of the site. Chapters are stored newest
  first. After changing `ELEMENT_SELECTOR_JS` run `node scripts/test-source-picker.cjs`. The progress of `KokoroPrepareJob` is for one book: compare `mangaId`.
- **Fading a tile:** use `fadedWhile()` (`TsuzukiStyleHelpers.kt`), not `alpha(if (x) 0.5f else 1f)` behind a background: when alpha gets back to 1, Compose
  drops the layer and the background is gone.
- **Text typed for one item (V4, 2026-12-25):** in a dialog that can open for different items, use `rememberSavedFor(item.id) { … }`
  (`presentation/tsuzuki/components/`), or `key(item.id)` around it when it holds a date picker or text field state. `rememberSaveable` keeps a value under
  its place on the screen, and its inputs are not compared when it is restored, so after Android closed the app item B gets item A's text.
  Labels of the tiles on the book and anime page: `shortTitle` of `MangaActionButton` (`MangaInfoHeader.kt`) for texts over 16 letters.
- **G6 (2026-12-25):** `presentation/updates/UpdatesFilterDialog.kt`, `presentation/category/CategoryScreen.kt` (one line each). A text next to a switch needs `weight(1f)`.
- **G7 (2026-12-25):** `BasePreferenceWidget.kt` (titles up to four lines), `PreferenceItem.kt` (line height of slider titles).
- **H1 to H5 (2026-12-25):** `NovelPage.kt` (two titles get `weight(1f)`). Categories of books are called categories, only anime has shelves, in all languages.
  A saved episode's subtitles and audio are written before the video, because a folder with a playable video counts as finished (`saveAnimeEpisode`).
  Sizes of files: Android's `Formatter`, never an own function.
- **A button clips its content to its own shape** (a pill by default). A tile drawn by a modifier on a button needs the same `shape` on the button, or wide labels lose their corners (`MangaActionButton`).
- **J1 to J3 (2026-12-25), more upstream files touched:** `data/download/{DownloadJob,DownloadStore,NovelDownloadEngine}.kt`, `LibraryUpdateJob.kt`, `LibraryClearJob.kt`,
  `UpdateMangaFromRemote.kt`, `LocalSource.kt`, `mihon/domain/migration/{QuickMigrateJob,MigrationJob}.kt`, `MigrateMangaUseCase.kt`, `MigrationListViewModel.kt`,
  `MigrateMangaDialog.kt`, `EpubExportJob.kt`, `ImportEpub.kt`, `AddTracks.kt`, `TrackChapter.kt`, `DelayedTrackingStore.kt`, `HistoryViewModel.kt`, `TtsHandoffState.kt`.
  **Save first, delete last.** A folder that can't be read is not an empty folder. Android stops a job and runs it again with the same input: keep its files until it is
  done and skip what is finished. In listening, `stop(preserveListeningRun = true)` ends only the chapter; anything that starts the voice later asks `deferredTtsStart` first.
  Outside a class use `logcat("Tag", LogPriority.X) { }`: the app's own `logcat` needs a class.
- **K1 and K3 (2026-12-25), more upstream files touched:** `QuoteManager.kt`, `Downloader.kt`, `DownloadManager.kt`, `NotificationReceiver.kt`, `DownloadQueue{Screen,ViewModel}.kt`,
  `MassImportJob.kt`, `BackupCreator.kt`, `EpubReader.kt`, `ExtensionLoader.kt`, `ExtensionApi.kt`, `JsPluginManager.kt`, `TranslationService.kt`, `NovelUpdates.kt`, `NovelList.kt`, `RanobeDb.kt`, `HikkaApi.kt`, `Suwayomi.kt`.
  A tracker that replaces the whole entry must send back what the app doesn't know (notes, volumes), and must throw when sending fails: only then is the chapter sent again.
  In tests `UniFile.fromFile` needs `mockkStatic(TextUtils::class)` with `isEmpty` answered.
- **K2 (2026-12-25), more upstream files touched:** `core/archive/{ArchiveReader,ArchiveInputStream}.kt` (memory is freed after the last stream closes, `SharedMapping.kt`; the stream
  gives its share back itself when opening fails, so never release it a second time), `LocalNovelSource.kt`, `ArchivePageLoader.kt`, `ChapterLoader.kt`, `ReaderPageImageView.kt`,
  `PagerViewerAdapter.kt`, `Webtoon{RecyclerView,TransitionHolder,Viewer}.kt`, `HtmlUtils.kt`, `NovelWebViewDocumentBuilder.kt`, `paged-reader.js`. Always close a stream from `getInputStream`.
- **L1 (2026-12-25):** `DuplicateDetectionViewModel.kt`, `DuplicateDetectionScreen.kt`, `DeleteLibraryMangaDialog.kt` (`keepsCopies`), `ReaderViewModel.kt` (`onPageSelected`: second half of a split page).
  **The duplicate finder never removes the last copy of a book** (owner): any new way to remove books there goes through `copiesToKeepNow` (`tsuzuki/library/KeepOneCopy.kt`).
- **M1 (2026-12-25):** `JsPluginManager.kt`, `TranslationStore.kt`, `MassImportJob.kt`, `ParseEpubPreview.kt`. **To rewrite a small file use `replaceText`** (`tsuzuki/storage/SafeReplace.kt`; for a plain file or one in the storage folder), never delete and create.
- **M2 (2026-12-25):** all of `data/translation/engine/`, `BrowseSourceViewModel.kt`. An engine **never returns the original text when it fails**, that would be saved as a translation: return `TranslationResult.Error`. Get the client from `translationClient` (`tsuzuki/translation/TranslationRequests.kt`) and send with `await()`. `Json` leaves out fields that have their default value.
- **N1 (2026-12-25):** `jsplugin/source/JsSource.kt`, `jsplugin/library/JSLibraryProvider.kt`, `Downloader.kt` (a failed chapter forgets its page list). What a plugin answers is read with
  `text()`, `chaptersOfPage()` and `pluginDate()` in `tsuzuki/source/PluginAnswers.kt`. **Never keep an answer from a plugin call that failed or was cancelled**, and an unreadable chapter page is an error, not an empty one.
- **O1 (2026-12-26):** `DownloadCache.kt` (one filter), `presentation/util/Resources.kt`. `tsuzuki/download/DownloadedNames.kt` may only rule a chapter out when it is certain: **when you change how downloads are named,
  add the new form to `DownloadedNamesTest`.** Flame graphs: `scripts/perf/flame.sh`.
- **O2 (2026-12-26):** `MangaViewModel.kt` (one shared read of book and chapters), `DownloadManager.kt`, `Downloader.kt` (`putBack`), `UpdateManga.kt`. Anything that changes the title of a book goes through
  `RenameBook` (`tsuzuki/library/`, O3): chapters, quotes and translations are stored under the title.
- **S22 (owner 2026-12-26):** keep its screen on (`svc power stayon true`, it charges without a computer) and **never send the sleep key**: only the owner can unlock it.
- **O4 (2026-12-26):** `QuickMigrateJob.kt`, `DownloadManager.kt` (`putBack`). Moving the files of a book empties its queue: remember it first and put it back after the book is saved.
- **O5 (2026-12-26):** data `mangas.sq` (`insertNetworkManga`: the title of a book with chapters stays). In a `CASE`, SQLDelight types `:flag AND …` as text: nest the conditions.
- **O6 and O7 (2026-12-26):** `gradle/build-logic/.../Project.kt` (full test errors in the log). When you settle an upstream commit, add it to `docs/upstream-settled.txt`.
- **P1-folders (2026-12-26):** `Downloader.kt`, `DownloadManager.kt`, `ReaderViewModel.kt` (`_tmp` folders, `tsuzuki/download/UnfinishedDownloads.kt`). They stay while a chapter waits, is paused, failed, or its book is renamed or moved; only a real cancel deletes them. A chapter you take out of the queue to put back later: `cancelQueuedDownloads(…, keepUnfinished = true)`.
- **Q1 (2026-12-26):** `ReaderSettingsDialog.kt` (one line, `rememberMangaSettingsPager`). After a release that changed the database, add its frozen file in
  `app/src/test/resources/database/` and a line to `RELEASES` in `ReleasedDatabaseUpgradeTest`. Never edit a file already there.
- **Q2 (2026-12-26):** `TranslationService.kt` (a run that ends looks at the queue once more, under the same lock as `start()`), `extension/installer/{Installer,ShizukuInstaller}.kt`. `novel-speech.js` walks the text once in
  reading order; after changing it run `node scripts/test-paged-recap.cjs`. Text the app adds to the page belongs outside `tsundoku-chapter`, or it is read aloud.
- **N31 one design for all types (2026-12-31):** novels, manga and anime use the **same** composables; give anime its data through a slot (`cover = …`), never a copy
  of the card. Downloads: `presentation/tsuzuki/download/TsuzukiQueue.kt`. Upstream files: `DownloadQueueScreen.kt`, `DownloadQueueViewModel.kt`, `TranslationQueueContent.kt`,
  `ExtensionsScreen.kt`, `GlobalSearchCardRow.kt`, `HistoryDialogs.kt`, `CommonMangaItem.kt`, `LibraryComfortableGrid.kt`, `LibraryCompactGrid.kt`, `LibraryList.kt`,
  `MangaChapterListItem.kt`, `MissingChapterCountListItem.kt`, `UpdatesUiItem.kt`.
- **N31 switch between books and anime (2026-12-31):** `HomeScreen.kt`, `NovelsTab.kt`, `LibraryTab.kt`, `BrowseTab.kt`, `HistoryScreen.kt`. A tab is thrown away when another opens, so what it shows
  first must come from `rememberWarm` / `WarmFlows` (`presentation/tsuzuki/components/`), **never from an empty list**: an empty first frame flashes and loses the scroll position.
- **N31 Mihon screens and reader (2026-12-31), more upstream files touched:** `ReaderActivity.kt`, `ReaderViewModel.kt`, `ReaderPreferences.kt`, `ReaderPageImageView.kt`, `WebtoonViewer.kt`, `ReaderAppBars.kt`,
  `ChapterNavigator.kt`, `GeneralSettingsPage.kt`, `SettingsReaderScreen.kt`, `SettingsSearchScreen.kt`, `SettingsDataScreen.kt`, `ClearDatabaseScreen.kt`, `App.kt`, `MainActivity.kt`, `SecureActivityDelegate.kt`,
  `MangaCoverFetcher.kt`, `MangaCoverViewModel.kt`, `ui/manga/MangaScreen.kt`, `UpdatesViewModel.kt`, `UpcomingViewModel.kt`, `AppBar.kt`, both `AdaptiveSheet.kt`, `CircularProgressIndicator.kt`, `WheelPicker.kt`,
  `TrackInfoDialog.kt`. Auto scroll: `tsuzuki/reader/MangaAutoScroll.kt`. **Measure how long something took with `SystemClock.elapsedRealtime()`**, never with the clock, which the user can set.
- **N31 Tsundoku (2026-12-31), more upstream files touched:** `AndroidManifest.xml`, `DomainModule.kt`, `ManageFilterPresets.kt`, `FilterPreset.kt`, `SourcePreferences.kt`, `WordDensity.kt`, `WordCountDialog.kt`,
  `BrowseSourceToolbar.kt`, `CategoryDialogs.kt`, `CategoryListItem.kt`, `Preference.kt`, `SettingsAdvancedScreen.kt`, `SettingsNovelReaderScreen.kt`, `NovelPage.kt`, `CategoriesRestorer.kt`, `MangaRestorer.kt`, `EpubExportJob.kt`,
  `ExtensionManager.kt`, `MigrateSourceSearchScreen.kt`, `BrowseSourceScreen.kt`, `BrowseSourceViewModel.kt`, `FilterPresetsDialog.kt`, `SourceFilterDialog.kt`, `SearchViewModel.kt`, `CategoryScreen.kt`, `CategoryViewModel.kt`,
  `MainActivity.kt`, `MangaViewModel.kt`, `ReaderPreferences.kt`, `RegexReplacementsProcessor.kt`, `ThemeUtils.kt`, `NovelTextViewPreferenceObserver.kt`, `NovelWebView{ChapterMeta,PreferenceObserver,Styler,Viewer}.kt`,
  `CategoryRepository(Impl).kt`, `categories.sq` and `mangas_categories.sq` (queries), `SettingsItems.kt`. The type of a category can change, so a restore finds one through `restoreMatch` / `restoreTarget`
  (`tsuzuki/backup/RestoredCategory.kt`). Data kept by scripts stays **off by default**: a chapter's own scripts could read it. Limits of the novel reader's sizes: `NovelReaderLimits`.
- **N31 Mihon data (2026-12-31), more upstream files touched:** `domain/manga/model/Manga.kt`, `domain/track/interactor/{AddTracks,TrackChapter}.kt`, `DelayedTrackingStore.kt`, `SetReadStatus.kt`, `DeleteDownload.kt`,
  `BackupNotifier.kt`, `NotificationReceiver.kt`, `data/track/` (`BaseTracker.kt`, `EnhancedTracker.kt` and most trackers and their interceptors), `PackageInstallerInstaller.kt`, `ExtensionLoader.kt`,
  `SourceExtensions.kt`, `ExtensionFilterScreen.kt`, `MigrationJobFactory.kt`, `SmartSourceSearchEngine.kt`, `QuotesPortableMigrator.kt`, `TranslationsPortableMigrator.kt`, `CloudflareInterceptor.kt`,
  `ExtensionStoreRepositoryImpl.kt`, `manga_sync.sq` (queries), `DeleteCategory.kt`, `EpubReaderExtensions.kt`.
  **The name of a source in a folder or a stored key is `source.displayName`, never `source.toString()`**: a source without its own `toString()` gets a new name on every start.
  A login is renewed inside `synchronized`, after looking again whether it is still expired.
- **Search over everything (owner 2026-12-31):** `LibraryViewModel.kt`, `LibraryContent.kt`, `LibraryTab.kt`, `NovelsTab.kt`, `presentation/browse/GlobalSearchScreen.kt`, `ui/browse/source/globalsearch/`.
  A library search has one page for all categories (`groupAllMatches`, `Category.isAllMatches`). **That page is not a stored category:** use `activeCategory` and `shownCategories` of the state
  for anything that changes a category, `pageItems` for what is on screen. The kinds of the source search are in `tsuzuki/search/BookSearchKind.kt`.
