# Tokuten-Ban functional specification

## Scoreboard
- Portrait Android smartphone layout.
- Keep the approved physical scoreboard appearance: black housing, white team plates, orange large score panels, compact center match/set plate.
- The top center always shows the latest two completed set scores and the set count.
- Large +1 and -1 controls are provided for each team.
- Undo restores the previous score state.
- Team name plates open the team picker.

## Teams
- Maintain a reusable team registry (no fixed team-count limit).
- Mark participating teams for each event/session; only participating teams appear in the quick picker.
- A team name can also be entered directly from either team plate without pre-registration.
- Directly entered names can optionally be added to the registry.
- Team registry and participant selection persist locally.

## Rules
- Elementary 3-set profile: 21, 21, 15 points.
- General 3-set profile: 25 points in each set.
- General 5-set profile: 25, 25, 25, 25, 15 points.
- Deuce enabled by default; a set requires a two-point lead.
- Match win threshold: two sets for 3-set formats, three sets for 5-set format.

## History and analytics
- Save completed match date, event name, team names, set scores, and winner.
- Team analytics: matches, wins, losses, win rate, sets won/lost, set win rate, points for/against, point differential, recent results, and head-to-head records.
- History and analytics are calculated from locally saved match records.

## Privacy and storage
- No login or network connection is required.
- Data is stored locally using Android SharedPreferences.
- Future work: backup/export, editable match records, tournament ranking and charts, custom point targets, and automated UI/instrumentation tests.
