# Report - Code Assignment


## 1. Code Assignment rewritten for clarity
[assignment_rewritten.md](assignment_rewritten.md)



## 2. Java code
You find the code in: `D:\nlc5\src`

Visualization of code file dependencies:
<img src="../../code_visualization/visualization.svg" alt="Code visualization" style="max-width:100%;">

### How to run it:
**Running it with Powershell:**
```bash
.\scripts\run-sim.ps1 -Spins 10000000 -Seed 12345 -PassThru
```

**Requirements to run:**
- No external dependencies. 
- Any recent JDK (11 or later) will do

### 2.1 What the code does
The project simulates a 5-reel slot with:
- a paid **main game**,
- a triggered **bonus game** (10 free spins),
- special-symbol mechanics for **bonus triggering**, **wild substitution**, and **reel-5 converter effects**,
- and full statistical output (RTP, hit rates, variance, win buckets, trigger rates, converter visibility).

At runtime:
- `SlotSimulationApp` parses inputs (`paidSpinCount`, `seed`) and starts `Simulator`.
- `Simulator` runs the experiment loop and prints report metrics.
- `GameEngine` executes game rules per paid spin and per bonus round.

### 2.2 How the implementation works
**Data / configuration layer**
- `model/MainGameData` and `model/BonusGameData` define symbol weights, special-symbol probabilities, and paytables.
- `model/GameProfile` exposes accessor methods for probabilities and payouts and normalizes per-reel base weights against special-symbol probabilities.

**Sampling layer**
- `engine/ReelSampler` builds reel distributions and generates symbol grids with layout `3-4-5-4-3`.
- Main-game bonus symbols are sampled per cell (Bernoulli), then capped to the configured trigger limit before final symbol assignment.

**Mechanics & payout layer**
- `engine/SymbolConverter` checks reel 5 for a 2-high converter trigger.
- On trigger, it converts the triggering cells plus all positions of one randomly chosen present normal symbol into the highest-paying normal symbol.
- `engine/BetwaysWinEvaluator` computes left-to-right Betways wins (3+ reels), counting wilds as substitutes.

**Simulation & metrics layer**
- `sim/Simulator` runs `N` paid spins, triggers bonus rounds when eligible, and aggregates:
  - main RTP + bonus RTP + overall RTP,
  - hit frequencies, medians, variances,
  - win-distribution buckets,
  - converter seen/triggered/partial counters.
- Variance and averages are tracked online with a Welford accumulator for numerical stability.

### 2.3 End-to-end round flow
1. Precompute bonus mask for one paid spin (`ReelSampler`).
2. Spin main grid (`GameEngine`), count converter landings, apply converter effect on a copied grid.
3. Evaluate main-game payout (`BetwaysWinEvaluator`).
4. If bonus symbols reach trigger threshold, run 10 free spins (`playBonusGameRound`).
5. Aggregate all counters and update overall round statistics.
6. After all paid spins, print final report tables.


## 3. Simulation Outputs (overall game, main game, bonus game)
Each time you run a simulation, an output file is automatically created with the result.
`D:\nlc5\report\runs`

To easily compare the targets identified within the assignment, each run appends to a CSV file:
`D:\nlc5\report\simulation_run_log.csv`



## Output

```
=========================================
  Overall Result (10,000,000 Paid Spins)
=========================================
  Total Bet              : 10,000,000.00
  Total Win              : 9,600,128.77
  RTP                    : 96.0013%
  Variance.P / Round     : 49.9273
  Variance.S / Round     : 49.9273
  P(Win >= 15x)          : 0.7504%

  Win Distribution per Round : (Paid Spins + Triggered Bonus Rounds)
  Bucket             Count  Share
    0x           7,640,001  75.9770%
   <0.5x                 0  0.0000%
   <1x             449,527  4.4704%
   <5x           1,693,786  16.8441%
   <10x            167,971  1.6704%
   <15x             28,933  0.2877%
   <25x             15,301  0.1522%
   <50x             28,386  0.2823%
   <100x            23,983  0.2385%
   <250x             6,854  0.0682%
   <1000x              924  0.0092%
   1000x+               11  0.0001%

=========================================
  Main Game Result
=========================================
(1 Round = 1 Paid Spin)

  RTP                      : 66.0007%
  Hit Frequency (per Round): 23.6001%
  Avg Win / Round          : 0.660007
  Median Win / Round       : 0.000000
  Variance.P / Round       : 25.7883
  Variance.S / Round       : 25.7883

  Bonus Round Trigger Rate : 0.5568% (1 in 179.6 spins)
  Avg Wilds / Round        : 0.3990

  Converter Seen           : 2,008,710 (20.0871% of paid spins)
  - Triggered Occurrences  : 100,657 (1.0066% per paid spin)
  - Partial Occurrences    : 1,959,591 (19.5959% per paid spin)

=========================================
  Bonus Game Result
=========================================
(1 Round = 10 Free Spins)

  RTP                     : 30.0006%
  Hit Frequency (per Spin): 59.7218%
  Avg Win / Round         : 53.883324
  Median Win / Round      : 46.527000
  Variance.P / Round      : 1568.4218
  Variance.S / Round      : 1568.4500

  Avg Wilds / Spin        : 2.4219

  Converter Seen          : 49,827 (89.4930% of bonus rounds)
  - Triggered Rounds      : 5,350 (9.6090% of bonus rounds)
  - Partial Occurrences   : 109,348
  - Partial Rate          : 19.6397% per bonus spin (1.9640 per bonus round)
=========================================
```


## Game Experience:

**Classification**
- **Balanced**, on the **upper-vol edge** (leaning high-vol).

- Dead-spin share is high: `0x = 75.9770%`.
- Base hit rate remains mid-range: `23.6001%`.
- Tail is present but not dominant: `P(win>=15x)=0.7504%`, with rare `1000x+` outcomes.
- Bonus cadence/hit rate (`1/179.6`, `59.7218%` bonus hit per spin) adds regular recovery moments.

### Fit vs typical NLC profile
- **RTP fit:** strong (`96.0013%`).
- **Cadence fit:** within an NLC-like bonus window (`~1/180`).
- **Volatility fit:** somewhat softer than flagship high-vol NLC titles.

**Verdict**
- This reads as a **softer NLC-style game**: same general direction, but less extreme in emotional swings.
- If the goal is a more "core NLC" feel, push volatility up (e.g., lower base hit rate toward ~15-20% and increase tail reliance).


### Risk & Reliability Notes
- **RTP confidence (95% CI):** with $n=10{,}000{,}000$ and variance per round $\sigma^2=49.9273$, standard error is $\sqrt{\sigma^2/n}=0.002234$ (bet units). That gives $96.0013\% \pm 0.4379$ percentage points, i.e. approximately **[95.5634%, 96.4392%]**.
- **Bonus dependence:** bonus contributes $\frac{30.0006}{96.0013}=31.2496\%$ of total RTP, so about one-third of long-run return comes from bonus behavior.
- **Tail rarity:** `1000x+` occurred 11 times in 10,000,000 paid spins, i.e. **0.00011%** or roughly **1 in 909,091 spins**.
- **Denominator caveat:** win buckets are reported over **paid spins + triggered bonus rounds**, while main-game hit frequency is over **paid spins only**; these should not be compared directly without adjustment.


### Engineering Hardening Notes
- **Median memory efficiency:** bonus-round median sampling in `Simulator` uses a dynamic buffer that grows with actual triggered rounds (instead of preallocating by paid spins).
- **Numerical stability:** variance/mean remain tracked with a Welford accumulator, which is robust for long 10M-spin runs.