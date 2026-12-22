# Game design

## Rules

- Take fruit from the top of a basket. Matching visible fruit on top travels together.
- Place it in an empty basket or on the same fruit, as far as there is room.
- A basket holding a full set of one fruit is finished and stays closed.
- The level is won when all fruit is in finished baskets.

Every move is saved immediately. Undo is free, unlimited and refunds the move.

## Mechanics

| Mechanic | First level | Rule |
| --- | --- | --- |
| Mystery fruit | 11 | Lower fruit is hidden until it reaches the top |
| Small basket | 21 | Holds less than a set, so it must end up empty |
| Locked basket | 34 | Opens after the shown number of finished baskets |
| Labelled basket | 45 | Accepts one kind of fruit |
| Take-out crate | 67 | Fruit can leave but not enter |

Each is explained by a dialog the first time it appears. Levels 1 and 2 are a guided tutorial.

## Worlds

| World | Levels | Theme |
| --- | --- | --- |
| Sunny Orchard | 1–33 | Basics |
| Coconut Lagoon | 34–66 | Locks and labels |
| Moonlight Market | 67–100 | Everything combined, some stacks of five |

Levels unlock one after another. A world opens when the previous one is finished.

## Scoring

`par` is the length of a strong solution (for many levels the proven optimum).

| Stars | Moves allowed |
| --- | --- |
| 3 | par + 25 % (at least par + 2) |
| 2 | par + 75 % (at least par + 5) |
| 1 | any |

Points: `500 + 20 × par + 1000 × par / moves` (the last part is capped at 1000).

## Economy

| Source | Coins |
| --- | --- |
| First win | 10 + 5 per star |
| Replay | 3 + 5 per newly earned star |
| Daily gift, days 1 / 3 / 5 / 7 | 30 / 50 / 80 / 150 (boosters on the other days and on day 7) |
| Achievements (14) | 20 to 500 |

| Booster | Start stock | Price | Effect |
| --- | --- | --- | --- |
| Hint | 3 | 30 | Shows the next move of a solution. Free if the board is a dead end |
| Shuffle | 2 | 50 | Rearranges loose fruit; the result is always solvable |
| Extra basket | 2 | 80 | One more empty basket, at most two per level, kept on restart |

New players start with 100 coins. Missing a day restarts the seven-day gift cycle. Setting the clock back gives nothing.

Basket styles unlock at 0, 20, 60, 120 and 200 stars.

## Monetization

- **Rewarded ads** (optional): one booster when out of stock, or double coins after a win.
- **Interstitials**: from level 6, after at least 3 wins, at least 150 seconds apart, only when leaving the result screen.
- **Remove ads** (one-time purchase): no interstitials. Rewarded ads stay available.
- **Premium** (one-time purchase): no interstitials, all basket styles, double daily gifts.
- Consent and ads are not touched until the first level has been won.

All limits live in `InterstitialPolicy`, `Economy` and `DailyRewards`.
