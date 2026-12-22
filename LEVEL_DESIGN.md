# Level design

Levels are plain data in `app/src/main/assets/levels/levels.json`, one level per line:

```text
{"id":34,"world":2,"setSize":4,"par":19,"containers":[{"cap":4,"items":[2,1,3,6]}, ... ,{"cap":4},{"cap":4,"lock":1},{"cap":2}]}
```

| Field | Meaning |
| --- | --- |
| `setSize` | Equal items per finished basket (at most 7) |
| `par` | Moves of a strong solution; stars derive from it |
| `cap` | Capacity of the container |
| `items` | Item types from bottom to top (index into `GameDefinition.items`) |
| `hidden` | How many items from the bottom start hidden |
| `lock` | Finished containers needed to open it |
| `only` | The single type it accepts |
| `out` | `true`: items can only be taken out |

## Difficulty curve

`engine/src/levelgen/.../LevelPlan.kt` describes every level: number of sets, free space, mechanics and a `challenge` value.

- Each block of ten rises, peaks at its tenth level and is followed by a breather.
- A mechanic is introduced alone before it is combined with others.
- Average par per 20 levels rises throughout (this is tested).

## Regenerating

```bash
./gradlew :engine:generateLevels
```

For each level the generator deals boards from a seed derived from the level id, keeps ten solvable ones, sorts them by
par and picks one according to `challenge`. The output is identical on every run until the plan or generator changes.

Regenerating changes levels for existing players. Their stars stay, but an unfinished board that no longer matches is dropped.

## Editing by hand

Edit the JSON, then run the checks. They verify the structure, solve every level, replay the solution through the real
move controller and confirm that three stars are reachable.

```bash
./gradlew :engine:test
```

Each type must appear in a multiple of `setSize`, the top item must be visible, and no container may start finished.
