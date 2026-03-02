# Monetary Accounting Fix (Floating Point -> Fixed Point)

## Goal
Remove floating-point drift risk from win/monetary accumulation by moving accounting boundaries to fixed-point minor units.

## Problem
Monetary totals were accumulated as `double` in simulation-critical paths:
- `src/engine/GameEngine.java`
- `src/sim/Simulator.java`

This can introduce non-deterministic rounding artifacts over large run counts (for example 10M+ spins), especially when many fractional payouts are repeatedly added.

## Root Cause
- Per-spin and per-round wins were represented and summed as `double`.
- Aggregate totals (`mainGameWin`, `bonusGameWin`, `overallGameWin`) and threshold checks were driven by floating-point values.
- Reporting depended on values that could carry floating-point accumulation error.

## Implemented Fix

### 1) Added fixed-point money conversion utility
File: `src/engine/MoneyMath.java` (initial implementation)

- Introduced minor-unit scale constant:
  - `MINOR_UNITS_PER_MAJOR = 1_000`
- Added conversions:
  - `toMinorUnits(double)` using `Math.round(...)`
  - `toMajorUnits(long)` for reporting/stats output

Why 1,000:
- Current paytable values use up to 3 decimal places (for example `3.038`), so milli-units preserve existing precision.

### 2) Converted GameEngine accounting fields/results to long minor units
File: `src/engine/GameEngine.java`

- `playMainGameSpin(...)`
  - Evaluator output is converted once at boundary to `mainGameWinMinor` (`long`).
- `playBonusGameRound(...)`
  - Spin wins are converted to `spinWinMinor` and accumulated into `bonusGameWinMinor` (`long`).
  - Winning-spin detection uses `spinWinMinor > 0L`.
- Result DTO updates:
  - `MainGameSpinResult.mainGameWin` -> `mainGameWinMinor` (`long`)
  - `BonusGameRoundResult.bonusGameWin` -> `bonusGameWinMinor` (`long`)

### 3) Converted Simulator aggregate accounting to fixed-point
File: `src/sim/Simulator.java`

- Totals now accumulate in long minor units:
  - `mainGameWinMinor`, `bonusGameWinMinor`, `overallGameWinMinor`
- `double` is now used only where needed for:
  - bucket classification
  - Welford variance/mean statistics
  - console formatting
- Threshold checks are minor-unit based:
  - `>= MoneyMath.toMinorUnits(15.0)`

## Files Changed
- Initial fix:
  - `src/engine/MoneyMath.java` (new)
  - `src/engine/GameEngine.java`
  - `src/sim/Simulator.java`
- Follow-up simplification (tiny helpers merged into consumers):
  - `src/engine/GameEngine.java` (now contains local money conversion + bonus/wild counting helpers)
  - `src/sim/Simulator.java` (now contains local money conversion helpers)
  - Removed: `src/engine/MoneyMath.java`, `src/engine/BonusSymbolCounter.java`, `src/engine/WildSymbolCounter.java`

## Validation Performed
- Static diagnostics: no errors in changed Java files.
- Build + smoke run:
  - `javac -d out $(find src -name "*.java")`
  - `java -cp out SlotSimulationApp 50000 12345 | grep -E "RTP\s+:|RTP %|Bonus Round Triggers|Total Win|Total Bet"`
- Simulation executed successfully and printed expected result sections.

## Notes
- This change targets accounting boundaries only; evaluator/paytable logic remains unchanged.
- If paytable precision increases beyond 3 decimals in the future, update `MINOR_UNITS_PER_MAJOR` consistently in both current consumers (`GameEngine` and `Simulator`) or re-extract a shared utility.
