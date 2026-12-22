# Fruity Sort

A casual sorting puzzle for Android: move fruit between baskets until each basket holds a single kind.
Kotlin, Jetpack Compose, no backend. It is also the base for further sort games (see
[CLONING_GUIDE.md](CLONING_GUIDE.md)).

- 100 levels in 3 worlds, each checked by a solver
- 15 fruits, 5 basket styles, 5 special mechanics
- Tap or drag; undo, hint, shuffle, extra basket, restart
- Stars, coins, achievements, daily rewards, tutorial
- Original vector art, sound effects and music, all generated from code in this repository
- Works fully offline; AdMob and Google Play Billing are optional

## Quick start

Needs JDK 17 or newer and the Android SDK (platform 36, build tools 36.0.0).

```bash
./gradlew :app:installDebug
```

```bash
./gradlew :engine:test :app:testDebugUnitTest
```

## Layout

| Path | Content |
| --- | --- |
| `engine/` | Pure Kotlin rules, solver, scoring and level format. No Android. |
| `engine/src/levelgen/` | Offline level generator. Never packaged. |
| `app/` | The Android app |
| `app/.../game/fruity/` | Everything specific to Fruity Sort: items, art, worlds |
| `app/src/main/assets/levels/levels.json` | The shipped levels |
| `tools/generate_audio.py` | Synthesises all sounds and music |

## Documentation

| File | For |
| --- | --- |
| [GAME_DESIGN.md](GAME_DESIGN.md) | Rules, economy, monetization |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Code structure and data flow |
| [LEVEL_DESIGN.md](LEVEL_DESIGN.md) | Level format, difficulty curve, generator |
| [BUILD_GUIDE.md](BUILD_GUIDE.md) | Building, signing, credentials, release checklist |
| [CLONING_GUIDE.md](CLONING_GUIDE.md) | Making Gem, Candy, Toy and Liquid Sort |

Third-party material: the Baloo 2 font (`licenses/Baloo2-OFL.txt`, SIL OFL 1.1) and Material icon shapes (Apache 2.0).
