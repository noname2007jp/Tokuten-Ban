# Tokuten-Ban

Android smartphone volleyball scoreboard and team statistics app.

## Features
- Physical scoreboard-inspired UI: black body, white team plates, orange flip-score panels.
- Team registry, match participant selection, and direct custom team entry.
- Configurable volleyball formats: elementary 3-set (21/21/15), general 3-set (25/25/25), general 5-set (25/25/25/25/15), and custom.
- Deuce support (two-point margin), score correction, undo, set history (latest two shown on the scoreboard), and match completion.
- Local match history and team analytics: win rate, set win rate, head-to-head, points for/against, recent form, and tournament summaries.
- Local persistence; no account or network connection required.

## Build
Open this project in Android Studio (Hedgehog or newer), let Gradle sync, then run the `app` configuration on an Android device (minSdk 23).

## Data
Team registry, settings, and match records are stored locally on the device. Export/backup can be added in a later iteration.

## Package
`jp.noname2007.tokutenban`
