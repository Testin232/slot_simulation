# Assignment (Rewritten)

## 1. Overall Slot Game

### 1.1 Layout & Symbols
- Grid: 5 reels, layout 3-4-5-4-3
- 10 regular symbols
- 3 special symbols
- 1 bet = 1

### 1.2 Win System (Betways)
- Wins start only from reel 1, with 3, 4, or 5 consecutive symbol combinations.
- Each symbol has a win amount per way that increases from 3 to 4 to 5 in a row.
- You can win multiple ways on the same spin for the same symbol, and also win on different symbols in the same spin.

### 1.3 Bonus Game
- Uses more Wild symbols than in the main game to reach the target RTP.
- 3 bonus symbols in the same spin trigger 1 bonus round → 10 Free Spins.

## 2. Targets

- Overall RTP: ~96% over 10M spins
  - Main game: ~66%
  - Bonus game: ~30%
- Win Hit frequency in the main game: 22–25% (**Terese asssumed all winnings above 0 counted even if net-loosing.**)
- Bonus round triggering: ~1/180 (probability of getting 3 bonus symbols)

## 3. Symbols

### 3.1 Normal Symbols
- Named S1-S10
- For ease of iteration, normal symbol probabilities are defined as weights, then normalized to fill the remaining reel probability mass.
- You need to define:
  - Probability weight table - probability per symbol and reel
  - Ways payout weight table - per symbol and longest consecutive chain starting from reel 1

### 3.2 Bonus Symbol
- Only occurs on reels 2, 3, 4 in the main game -> probability vector {0, x, x, x, 0}
- No bonus symbols in the bonus game (**Terese asssumed this**)
- Max 3 bonus symbols per spin
- Preselect bonus cells first, then fill remaining cells excluding BONUS.

### 3.3 Wild Symbol
- Only occurs on reels 2, 3, 4 -> probability vector {0, x, x, x, 0}
- Substitutes for all normal symbols
- A Wild symbol can represent any normal symbol and can simultaneously contribute to wins for multiple symbols.
- Wild substitution is handled during win evaluation.

### 3.4 Converter Symbol
- Only occurs on reel 5 -> probability vector {0, 0, 0, 0, x}
- 2 symbols high
- May be absent, partially shown, or fully shown.
- When fully shown (converter triggered), then this happens:
  - It transforms to the highest-paying symbol.
  - A symbol currently present on the board is chosen randomly, and then all its occurrences across the reels transform to the highest-paying symbol.
- Treat “converter transformation” as a board-mutation step that happens before win evaluation.

## 4. Simulation Outputs (10M paid spins)

### 4.1 Overall Game Output
- `Total Bet` — total amount wagered (sum of bets)
- `Total Win` — total amount won across all rounds
- `RTP` — return-to-player percentage (total win / total bet)
- `Variance.P / Round` — population variance per round (1/N)
- `Variance.S / Round` — sample variance per round (1/(N-1))
- `P(win >= 15x)` — probability a round returns >= 15× the bet

- `Win Distribution / Round` — win buckets showing counts and share per round (paid spins + triggered bonus rounds)
  - `0x`
  - `<0.5x` — 0 < win < 0.5×
  - `<1x` — 0.5× ≤ win < 1×
  - `<5x` — 1× ≤ win < 5×
  - `<10x` — 5× ≤ win < 10×
  - `<15x` — 10× ≤ win < 15×
  - `<25x` — 15× ≤ win < 25×
  - `<50x` — 25× ≤ win < 50×
  - `<100x` — 50× ≤ win < 100×
  - `<250x` — 100× ≤ win < 250×
  - `<1000x` — 250× ≤ win < 1000×
  - `1000x+` — 1000× ≤ win

### 4.2 Main Game Output
- `RTP` — main-game RTP percentage
- `Hit Frequency` — percent of paid spins with any main-game win
- `Avg Win / Round` — average main-game win per paid spin
- `Median Win / Round` — median main-game win per paid spin
- `Variance.P / Round` — population variance per paid spin (1/N)
- `Variance.S / Round` — sample variance per paid spin (1/(N-1))

- `Bonus Round Triggers` — trigger rate shown as `1/x spins` (fraction form)
- `Avg Wilds / Round` — average wilds observed per paid spin

- `Converter Seen` — count of paid spins with at least one converter event (triggered or partial)
  - `Converter Triggered` — count of triggered converter occurrences on paid spins (occurrence-based)
  - `Converter Partial` — count of partial converter occurrences on paid spins (occurrence-based)

### 4.3 Bonus Game Output
- `RTP %` — bonus-game RTP percentage
- `Hit Frequency / Spin` — percentage of winning free spins over total free spins
- `Avg Win / Round` — average win per triggered bonus round
- `Median Win / Round` — median win per triggered bonus round
- `Variance.P / Round` — population variance per bonus round
- `Variance.S / Round` — sample (N-1) variance per bonus round

- `Avg Wilds / Spin` — average wilds per free spin within bonus rounds

- `Converter Seen` — count of bonus rounds with at least one converter event
  - `Converter Triggered` — count of bonus rounds with at least one triggered converter event
  - `Converter Partial` — count of partial converter occurrences across all bonus free spins

## 5. Delivery

Provide:
- Plain Java source code
- Any dependencies
- How to run it
- Simulation Outputs (overall game, main game, bonus game)
