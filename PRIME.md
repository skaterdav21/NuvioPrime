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
| App Look: Prime, Notflix, Nuvio One, Nuvio Legacy | `core/prime/PrimeLooks.kt`, `ui/theme/PrimeSkins.kt` | Colours and sizes from Notflix Launcher and nuvio-native-legacy (iqui27) |

All of these are GPL-3.0, as is this app. New settings live in the `prime_*` preferences files, which Setup Sync carries.
`scripts/prime/brand_art.py` makes the icons, banners and start-up animation from Nuvio Launcher's.
