# Bonus Entry Independence Fix (Option 2 + Mask RNG Isolation)

## Goal
Reduce unintended dependency between converter-path RNG consumption and observed bonus entry fraction.

## Root Cause
- Main spin sampling and converter behavior shared the same RNG stream.
- Converter-triggered paths consume additional random values (`rng.nextInt(...)`), shifting subsequent sampling state.
- Even with bonus counted from the pre-conversion grid, shared RNG progression can still couple feature frequencies statistically.

## Implemented Fix

### 1) Option 2: Precompute bonus mask per paid spin
Files: `src/engine/ReelSampler.java`, `src/engine/GameEngine.java`

- Added mask precomputation API in ReelSampler:
  - `precomputeBonusMask(Random rng, boolean isBonusGameSpin, int maxBonus)`
- Added grid construction API from a caller-supplied mask:
  - `spinGridWithPreselectedBonusMask(Random rng, boolean isBonusGameSpin, boolean[] selected)`
- Added main-game engine APIs:
  - `precomputeMainGameBonusMask(Random rng)`
  - `playMainGameSpin(Random rng, boolean[] preselectedBonusMask)`

Effect:
- Bonus placement decisions are frozen before any converter logic runs on that paid spin.

### 2) RNG stream isolation for mask generation
File: `src/sim/Simulator.java`

- Introduced a dedicated RNG stream for mask preselection:
  - `bonusMaskRng = new Random(seed ^ 0x9E3779B97F4A7C15L)`
- For each paid spin:
  - precompute bonus mask with `bonusMaskRng`
  - execute spin/converter flow with the main `rng`

Effect:
- Converter-side extra RNG draws no longer perturb bonus-mask decisions on future paid spins.

## Files Changed
- `src/engine/ReelSampler.java`
- `src/engine/GameEngine.java`
- `src/sim/Simulator.java`

## Validation Performed
- Compilation succeeded:
  - `javac -d out <all java sources>`
- Smoke simulation succeeded:
  - `java -cp out SlotSimulationApp 200000 2024`

## Notes
- This is the practical structural decoupling chosen for the current codebase.
- Converter target selection remains random in `SymbolConverter`; this is acceptable under the Option 2 architecture because bonus-entry selection is precomputed and isolated.
