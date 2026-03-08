# Report - Code Assignment


## 1. Code Assignment rewritten for clarity
[assignment_rewritten.md](assignment_rewritten.md)


## 2. Java code
You find the code in: `src/` (repository root) and run it with:
```powershell
.\scripts\run-sim.ps1 -Spins 10000000 -Seed 12345 -PassThru
```

**Requirements:**
- Any recent JDK (11 or later) will do
- You need to be able to run PowerShell scripts

## 3. What the code does
The project simulates a 5-reel slot with a paid main game, a triggered bonus game (10 free spins), and special-symbol mechanics (bonus triggers, wild substitution, reel-5 converter). It produces full statistical output (RTP, hit rates, variance, win buckets, trigger rates, converter counts).

- At runtime `SlotSimulationApp` starts `Simulator`, which orchestrates runs and aggregates results given a seed and a number of spins.

- `GameEngine` executes per-spin logic and returns immutable spin results. 
  - `engine/ReelSampler` builds per-reel distributions and samples capped bonus masks into grids

  - `engine/SymbolConverter` counts converter landings on the original grid and, when triggered, applies conversions on a copied grid

  - `engine/BetwaysWinEvaluator` detects left-to-right runs (3+ reels) with wild substitutions and looks up paytable values.

- `model/*` provides probabilities, weights and paytables


<img src="../code_visualization/visualization.svg" alt="Code visualization" style="max-width:100%;">

### Per-spin round flow:
1. Build per-reel distributions.
2. Precompute the bonus mask (uses the per-reel distributions).
3. Sample the main-grid symbols (produce the original grid).
4. Count converter landings on the original grid (used for stats and trigger detection). If a converter trigger is present, make a copy of the grid and apply the converter; otherwise keep the original grid for payout.
5. Evaluate Betways payouts on the grid used for payout (converted or original), counting wild substitutions during run detection, lookup paytable runs, and convert major→minor units (`MINOR_UNITS_PER_MAJOR = 1000`).
6. Check bonus trigger on the original grid; if triggered, run the bonus sequence (10 free spins). Each bonus spin follows steps 3–6 and contributes to aggregated metrics.
7. Aggregate per-round metrics (RTP, hit rates, converter counts) and append to run logs.


<img src="../code_visualization/payout_system.svg" alt="Payout system flow" style="max-width:100%;">


## 4. Simulation Outputs 
Each time you run a simulation, an output file is automatically created with the result under the repository `report/` folder.
`report/runs`

To easily compare the targets identified within the assignment, each run appends to a CSV file:
`report/simulation_run_log.csv`



### Output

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


### Current Game Experience:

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