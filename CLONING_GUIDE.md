# Cloning guide

How to turn the finished Fruity Sort base into **Gem Sort**, **Candy Sort**, **Toy Sort** and **Liquid Sort**, each on its own branch.

## Principle

`main` stays the shared base. A clone changes only the parts that make it a different game. Fixes to the engine, screens or
monetization go to `main` first and are then merged into each clone:

```bash
git switch gem-sort
```

```bash
git merge main
```

The fewer shared files a clone touches, the smoother these merges stay.

## Steps for every clone (Gem Sort as the example)

### 1. Branch

```bash
git switch main && git pull && git switch -c gem-sort
```

### 2. Identity

| File | Change |
| --- | --- |
| `app/build.gradle.kts` | `applicationId = "com.sortpuzzle.studio.gem"`, version back to 1 / 1.0.0 |
| `settings.gradle.kts` | `rootProject.name = "GemSort"` |
| `res/values/strings.xml` | `app_name`, item, world and style names, and every text that says "fruit" or "basket" |
| `res/drawable/ic_launcher_*.xml`, `res/values/colors.xml` | Icon and splash colour |

Leave `namespace` and the Kotlin packages alone. They are invisible to players, and renaming them breaks merges.

### 3. The game package

Create `app/src/main/kotlin/com/sortpuzzle/studio/game/gem/` with a `GemGame` object implementing `GameDefinition`:

```kotlin
object GemGame : GameDefinition {
    override val rule = MatchingTopRule(moveGroups = false)
    override val levelsAsset = "levels/levels.json"
    override val items = listOf(ItemSpec(R.string.item_ruby, Color(0xFFE0115F)) { ruby() } /* ... 15 in total */)
    override val paintHiddenItem: DrawScope.() -> Unit = { rock() }
    override val containerStyles = listOf(ContainerStyle("chest", R.string.style_chest, 0, TreasureChest) /* ... */)
    override val worlds = listOf(WorldSpec(1, R.string.world_mine, R.string.world_mine_tagline, "chest", Color(0xFF7A55D6)) { mine() } /* ... */)
}
```

- **Items** paint into a square of any size. `FruitArt.kt` shows the pattern: draw on a 100 × 100 canvas and scale. Make them
  distinguishable by shape as well as colour.
- **Containers** implement `ContainerPainter`: `back()` below the items, `front(base)` above them.
- **Worlds** paint a full-screen backdrop. World ids must match the `world` values in the level pack.

Then select the game in `AppContainer.kt`, delete `game/fruity/` and its strings:

```kotlin
val game: GameDefinition = GemGame,
```

The home screen's picture uses item indices up to 9, so keep at least ten items or edit `placement` in `HomeScreens.kt`.

### 4. Rule

| Game | Rule |
| --- | --- |
| Gem Sort | `MatchingTopRule(moveGroups = false)`: gems move one at a time |
| Candy Sort | `MatchingTopRule()`, or a custom rule (example below) |
| Toy Sort | `MatchingTopRule()` with more labelled and small boxes in the level plan |
| Liquid Sort | `MatchingTopRule()`: equal colours pour together as far as they fit |

A custom rule is one small class. This one lets a wrapped joker candy (type 14) stack on anything:

```kotlin
class CandyRule(private val base: SortingRule = MatchingTopRule()) : SortingRule by base {
    override fun canStack(item: SortItem, target: Container) = item.type == 14 || base.canStack(item, target)
}
```

The validator, hints, shuffle and generator follow automatically. Put custom rules in `:engine` with tests. "Finished" always
means a full container of one kind; changing that means changing `GameState.isComplete`.

### 5. Levels

1. Set the same rule in `engine/src/levelgen/.../GenerateLevels.kt` (`private val validator`) and in the test helpers
   `engine/src/test/.../Boards.kt` and `app/src/test/.../Fakes.kt`. A pack made for one rule has wrong pars, or unsolvable levels, under another.
2. Adjust `LevelPlan.kt`. Change the seed factor in `generate()` so the clone gets its own boards.
3. Generate and verify:

```bash
./gradlew :engine:generateLevels :engine:test
```

Some tests describe `main`'s rule and campaign (group moves, 15 types, three worlds). Update them to the clone's design rather than deleting them.

### 6. Look and sound

- Colours: `ui/theme/Theme.kt`. Font: `res/font/`.
- Audio: change notes and tempo in `tools/generate_audio.py` and run it, or replace the files in `res/raw/` under the same names.

### 7. Monetization

Every game needs its own AdMob app, ad units and Play products. Create a `monetization.properties` per game. It is not in Git, so
keep one copy per clone (a separate `git worktree` per game makes this easy).

### 8. Store graphics

`StoreGraphicsTest` paints the Play icon and feature graphic into `app/build/screenshots/store/`. Point it at the new game, run it,
copy the results to `store/` and rewrite `store/listing.md` and `store/privacy-policy.html`.

### 9. Verify

```bash
./gradlew :engine:test :app:testDebugUnitTest :app:lintRelease :app:bundleRelease
```

Look at `app/build/screenshots/`. Tests in `AppFlowTest` look for some English texts and style ids; adapt those that you renamed.

## Notes per game

### Gem Sort — `gem-sort`
15 cut stones (each with its own outline), containers such as chest, velvet box and mine cart, worlds such as mine, palace and
crystal cave. Single moves need more steps: expect pars to rise and reduce the number of sets a little.

### Candy Sort — `candy-sort`
Closest to Fruity Sort: new art, candy jars, pastel theme. Good first clone to practise the process.

### Toy Sort — `toy-sort`
Toy boxes with labels fit the theme. Introduce labelled containers in world 1 by moving that branch of `planFor` forward.

### Liquid Sort — `liquid-sort`
Items become layers of colour, which needs one change to shared code:

- Paint each item as a full-width band and use a glass tube as container.
- In `BoardLayout` set `STEP = 1f` and `BODY_WIDTH` close to 1 so that the layers touch. Move these constants into
  `GameDefinition` on `main` first, so that all games keep sharing the file.
- `BoardAnimator.travel` moves items along an arc. For a pouring effect, tilt the source container while its items travel.
- Hidden items become murky layers. Colour alone is not accessible, so give each liquid a pattern or symbol.

## Checklist

- [ ] New `applicationId`, name and icon
- [ ] No fruit left: `grep -rniE "fruit|basket" app/src/main`
- [ ] Same rule in the app, generator and tests
- [ ] New level pack, all tests green
- [ ] Own ad units, products and privacy policy
