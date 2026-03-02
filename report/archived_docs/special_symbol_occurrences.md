# Special Symbol Occurrence

This report summarizes practical tuning tables for:
- Wild occurrences on the 13 eligible cells (reels 2–4)
- Bonus symbol occurrences and trigger cadence on the 13 eligible cells (reels 2–4)
- Converter full and partial occurrences on reel 5 (3 cells)

## 1) Wild occurrence definitions (13 eligible cells)

Let $p = \texttt{WILD\_PROB\_PER\_CELL}$.

- Spins with at least one wild:
   $$P(\text{any wild in spin}) = 1 - (1-p)^{13}$$
- Expected number of wild cells per spin:
   $$E[\text{wild cells per spin}] = 13p$$

Use cases:
- **Any wild in spin**: better for player-facing cadence (“how often I see wilds”).
- **Expected wild cells**: better for RTP/volatility accounting.

## 2) Wild lookup table

| Target (1 every X spins) | `WILD_PROB_PER_CELL` for **any wild in spin** | `WILD_PROB_PER_CELL` for **expected wild cells** |
|---:|---:|---:|
| 2 | 0.051922 | 0.038462 |
| 3 | 0.030708 | 0.025641 |
| 5 | 0.017018 | 0.015385 |
| 10 | 0.008072 | 0.007692 |
| 20 | 0.003938 | 0.003846 |
| 30 | 0.002604 | 0.002564 |
| 50 | 0.001553 | 0.001538 |
| 75 | 0.001032 | 0.001026 |
| 100 | 0.000773 | 0.000769 |
| 150 | 0.000514 | 0.000513 |
| 200 | 0.000386 | 0.000385 |
| 300 | 0.000257 | 0.000256 |
| 500 | 0.000154 | 0.000154 |
| 700 | 0.000110 | 0.000110 |
| 1000 | 0.000077 | 0.000077 |

## 3) Bonus occurrence definitions (13 eligible cells, capped trigger logic)

Let $p = \texttt{BONUS\_PROB\_PER\_CELL}$, $n=13$ eligible cells, and trigger cap/threshold $T=3$.

In code, bonus cells are sampled per cell (Bernoulli), then capped to at most 3 selected cells.
If $B \sim \mathrm{Binomial}(n,p)$ is the pre-cap count, the effective count is:
$$K = \min(B, 3)$$

- **Bonus trigger probability** (3+ bonus symbols):
    $$P(\text{trigger}) = P(K \ge 3) = P(B \ge 3)$$
    $$= 1 - \sum_{k=0}^{2} \binom{13}{k}p^k(1-p)^{13-k}$$
    $$= 1 - (1-p)^{13} - 13p(1-p)^{12} - 78p^2(1-p)^{11}$$

- **Any bonus symbol seen in spin**:
    $$P(\text{any bonus}) = 1 - (1-p)^{13}$$

- **Expected bonus symbols placed after cap**:
    $$E[K] = \sum_{k=0}^{2} k\binom{13}{k}p^k(1-p)^{13-k} + 3\,P(B\ge3)$$

Important note:
- Because cap $=3$ and trigger threshold $=3$, capping does **not** change trigger probability.
- Capping only affects expected symbol count when $B>3$.

### 3.1) Assignment target equation (bonus entry = 1/180)

Assignment target:
$$P(\text{trigger}) = P(B\ge 3) = \frac{1}{180}$$

Solve for $p$ in:
$$1 - (1-p)^{13} - 13p(1-p)^{12} - 78p^2(1-p)^{11} = \frac{1}{180}$$

Equivalent root form:
$$f(p)=1 - (1-p)^{13} - 13p(1-p)^{12} - 78p^2(1-p)^{11} - \frac{1}{180}=0$$

Numerical solution (unique practical root in $[0,1]$):
$$p \approx 0.028904514$$

Reproducibility note: this root is obtained numerically from $f(p)=0$ using a standard 1D solver such as **bisection** on $[0,1]$ (robust) or **Newton-Raphson** with a reasonable initial guess (faster).

So the tuning constant is:
- `BONUS_PROB_PER_CELL = 0.028904514`

## 4) Bonus calibration snapshot (current tuning)

Using current value `BONUS_PROB_PER_CELL = 0.028904514`:

- **Bonus trigger cadence**:
   $$P(\text{trigger}) \approx 0.005568 = 0.5568\% \approx 1/179.6\ \text{spins}$$
- **Any bonus seen in paid spin**:
   $$P(\text{any bonus}) = 1-(1-p)^{13} \approx 31.7\% \approx 1/3.15\ \text{spins}$$
- **Uncapped expected bonus cells** (reference):
   $$E[B] = 13p \approx 0.3758\ \text{bonus cells/spin}$$

## 5) Converter occurrence definitions (reel 5 has 3 cells)

Let $p = \texttt{CONVERTER\_PROB\_PER\_CELL}$.

With the current landing logic on 3 cells:
- **Full trigger** (a 2-high adjacent converter) probability:
   $$P(\text{full}) = 2p^2 - p^3$$
- **Partial seen in spin** (at least one partial converter occurrence) probability:
   $$P(\text{partial seen}) = 3p - 5p^2 + 3p^3$$
- **Expected partial occurrences per spin** (matches occurrence-style counting):
   $$E[\text{partial occurrences}] = 3p - 4p^2 + 2p^3$$

## 6) Converter full-trigger lookup table

| Target (1 every X spins) | `CONVERTER_PROB_PER_CELL` |
|---:|---:|
| 50 | 0.102670 |
| 75 | 0.083407 |
| 100 | 0.072019 |
| 150 | 0.058600 |
| 200 | 0.050645 |
| 300 | 0.041252 |
| 500 | 0.031878 |
| 700 | 0.026908 |
| 1000 | 0.022487 |
| 1500 | 0.018342 |
| 2000 | 0.015875 |
| 5000 | 0.010025 |
| 10000 | 0.007084 |

## 7) Converter full and partial occurrence table

| Full Target (1/X) | `CONVERTER_PROB_PER_CELL` | Full Trigger (1 in X) | Partial Seen (1 in X spins) | Expected Partial Occurrences (1 in X spins) |
|---:|---:|---:|---:|---:|
| 50 | 0.102670 | 50.0 | 3.9 | 3.7 |
| 75 | 0.083407 | 75.0 | 4.6 | 4.5 |
| 100 | 0.072019 | 100.0 | 5.2 | 5.1 |
| 150 | 0.058600 | 150.0 | 6.3 | 6.2 |
| 200 | 0.050645 | 200.0 | 7.2 | 7.0 |
| 300 | 0.041252 | 300.0 | 8.7 | 8.5 |
| 500 | 0.031878 | 500.0 | 11.0 | 10.9 |
| 700 | 0.026908 | 700.0 | 13.0 | 12.8 |
| 1000 | 0.022487 | 1000.0 | 15.4 | 15.3 |
| 1500 | 0.018342 | 1500.0 | 18.7 | 18.6 |
| 2000 | 0.015875 | 1999.9 | 21.6 | 21.4 |
| 5000 | 0.010025 | 5000.2 | 33.8 | 33.7 |
| 10000 | 0.007084 | 9998.9 | 47.6 | 47.5 |

## 8) Practical interpretation

- At higher `CONVERTER_PROB_PER_CELL`, partial events appear very frequently even if full triggers remain much rarer.
- If UX goal is “notice converter often, full trigger occasionally,” tune from the **full target** table and verify partial cadence with section 7.
- If telemetry tracks occurrence counts, use **Expected Partial Occurrences**; if telemetry tracks spin flags, use **Partial Seen**.

Bonus-specific interpretation:
- Bonus trigger cadence should be tuned primarily via $P(B\ge3)$, not via expected bonus-cell count.
- With low per-cell $p$, capping has little impact on expectations but still guarantees at most 3 selected bonus cells per paid spin.