# Architecture

```
┌────────────────────────── :app ──────────────────────────┐
│ ui/screens   Compose screens + ViewModels                │
│ ui/board     Canvas board: layout, animation, input      │
│ ui/components  Buttons, dialogs, sprites, scenery        │
│ game/        GameDefinition  ◄── game/fruity (this game) │
│ data/        ProgressManager (DataStore), Economy, ...   │
│ audio/       monetization/                               │
└───────────────────────────┬──────────────────────────────┘
                            ▼
┌──────────────── :engine (pure Kotlin) ───────────────────┐
│ GameState · Container · SortItem · LevelConfig           │
│ SortingRule → MoveValidator → MoveController             │
│ Solver → HintProvider · Shuffler · LevelValidator        │
│ LevelManager · ScoreCalculator                           │
└──────────────────────────────────────────────────────────┘
```

## Engine

All types are immutable; every operation returns a new value.

- `SortingRule` holds what differs between games: how many items lift together and what stacks on what.
- `MoveValidator` adds the structural rules (capacity, locks, labels, take-out only) and names the reason for a refusal.
- `MoveController` applies moves to a `GameSession` (board + undo history).
- `Solver` is a weighted A* that uses the same `MoveValidator` as the player. Hints, shuffles and level validation
  therefore can never disagree with the actual rules.

## App

**MVVM.** `GameViewModel` runs one level and exposes a `StateFlow<GameUiState>` plus one-off `GameEvent`s (sound,
haptics, particles). `MenuViewModel` serves the other screens. Screens render state and forward input.

**Saving.** `ProgressManager` owns one JSON file through DataStore. All changes are atomic read-modify-write
operations built from the pure functions in `Economy`, `DailyRewards` and `Achievements`. Writes run in an application
scope, so leaving a screen cannot cancel them. A corrupt file falls back to a fresh start; unknown fields are ignored;
new fields need defaults.

**Process death.** Navigation restores the route and `GameViewModel` resumes the board from the save. A saved board is
only reused if it still matches the level.

**Board.** `GameBoard` draws everything on one canvas from cached bitmaps (`SpriteSheet`, 24 MB limit). Positions live in
`BoardAnimator` and are read only while drawing, so animation causes no recomposition. `BoardLayout` picks the number of
rows that gives the largest items. Invisible semantic nodes provide one element per basket for TalkBack and tests.

**Dependencies.** `AppContainer` wires everything by hand; tests pass their own store, ads and shop.

**Monetization.** `AdsManager` and `StoreManager` are interfaces. Without ad unit IDs `DisabledAdsManager` is used and the
UI shows no ad buttons. Entitlements are cached in the save, so purchases work offline, and are replaced after every
successful sync with Google Play, so refunds take effect.

## Tests

| Suite | Covers |
| --- | --- |
| `engine` | Rules, undo, solver against brute force, shuffle, scoring, all 100 shipped levels |
| `app/data`, `app/monetization` | Economy, streaks, persistence on a real file, ad policy, signatures |
| `GameViewModelTest` | Winning, resuming, boosters, dead ends, tutorial, failures |
| `BoardLayoutTest` | Every level on six screen shapes |
| `AppFlowTest` | The whole app through its real navigation; also writes `app/build/screenshots/*.png` |
| `MainActivityTest` | Production wiring and activity recreation |

UI tests run on the JVM with Robolectric; no device is needed.
