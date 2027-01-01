# Nuvio Prime

One Nuvio for the TV: Nuvio Launcher 1.3.0-beta.3 (Br0ck25/NuvioTVLauncher) with the best of the other forks added as
small parts of their own, and the hooks Nuvio Remote uses.

| Part | Where | From |
|---|---|---|
| Translate Subtitles with AI | `core/subtitles/`, `ui/screens/player/SubtitleTranslationOutput.kt`, `PlayerRuntimeControllerSubtitleTranslation.kt` | Nuvio TV Enhanced (Hossam-Ali) |
| Hide Duplicate Titles, ratings and New badges on posters | `core/prime/PrimeHome.kt`, `ui/screens/home/PrimeHomeRows.kt`, `ui/components/PosterBadges.kt` | Nuvio TV Enhanced |
| Mixes in order | `nextInOrder` in `domain/model/DiscoverMix.kt` | Nuvio ReSeq's TV Mix (abbaskip) |
| Best Match passes over upscales | `core/player/DeviceMatchScore.kt` | Nuvio Alpha (se7enfloor) |
| Settings from the phone | `core/server/PhoneSettingsProvider.kt` | Notflix Launcher |
| Full backup, every sign-in in one PIN-locked file | `core/prime/FullBackup*.kt`, `ui/screens/settings/FullBackup*.kt` | Shape after Nuvio KE (Arshad-Kamal) and Arc (ysosrs123) |
| App Look: Prime, Notflix, Nuvio One, Nuvio Legacy, Eclipse, Cinema | `core/prime/PrimeLooks.kt`, `ui/theme/PrimeSkins.kt` | Colours and sizes from Notflix Launcher and nuvio-native-legacy (iqui27) |
| Menu Across the Top | `` | Notflix |
| All Sections on One Page (a title's page) | `ui/screens/detail/DetailStackedSections.kt`, `MetaDetailsContent.kt` | Order after nuvio-native-legacy's `src/detail.c` |

All of these are GPL-3.0, as is this app. New settings live in the `prime_*` preferences files, which Setup Sync carries.
`scripts/prime/brand_art.py` makes the icons, banners and start-up animation from Nuvio Launcher's.

## USA Channels

Live TV opens on one clean page (`livetv/data/UsLineup.kt`): a city's own stations, then about 150 national channels in a
cable guide's order, one row each, playing the best feed that has listings. The city follows the TV's time zone until one is
picked in Settings > Live TV > Groups > Local Stations. The free US guides below are added for it once, by itself. Everything
else in the playlist stays in its own group, one press of Left away.

## Fill Missing Guide

Settings > Live TV > Fill Missing Guide lists the countries your channels are from and how many have no guide. Switching a
country on adds public guides as ordinary EPG sources (`livetv/data/GuideHelpers.kt`):

- [EPGenius](https://epgenius.org)'s published guide files ([ferteque/Curated-M3U-Repository](https://github.com/ferteque/Curated-M3U-Repository)),
  first the one for its "GanjaRelease | Strong 8K" playlist (US, UK, Canada, Australia, New Zealand, Ireland).
- [EPGTalk](https://github.com/acidjesuz/EPGTalk) for the US, US locals, the UK and Latin America; [EPGShare01](https://epgshare01.online) by country.

They are matched by id, exact name, then a looser reading of the name (`GuideLooseNames.kt`), only within their own country.
The rules for `US ★ FOX 6 BIRMINGHAM HD` style names follow [strong8k-epgenius-bridge](https://github.com/aburt1/strong8k-epgenius-bridge) (MIT).
A provider's own listings win whenever they are real and not run out.

## The Player: Controls, Pause Screen and X-Ray

- The film player has big controls laid out like Netflix's (`PlayerStageControls.kt`): title on top, Play between the two
  skips, and the seek bar over named buttons, with the rest under More. Settings › Playback › Player Interface ›
  **Netflix-Style Controls** brings the small icon row back. Phones and nuTube keep their own.
- Five seconds after a pause the pause screen comes up (from Notflix Launcher): dimmed picture, ratings, Trakt reviews
  without spoilers, the cast, and where the video stopped. Each part has its own switch.
- **X-Ray** (`PauseXRay.kt`): Up from the pause screen, or the X-Ray button. Cast (for an episode, that episode's own people
  and guests, from TMDB), Scenes (the file's chapters; OK plays from there, so Show Chapters is on by default), Reviews (they need the `TRAKT_CLIENT_ID` build key) and About. OK on an actor shows their
  life and what else they are known for. TMDB doesn't say who is on screen at a given second, so it lists the whole episode or film.
- `crash-check.yml` mode `player` plays a made-up clip and photographs all of this (its addon is the `test-addon` branch).
