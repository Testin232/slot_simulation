package sim;

import engine.GameEngine;
import engine.GameEngine.BonusGameRoundResult;
import engine.GameEngine.MainGameSpinResult;

import java.util.Arrays;
import java.util.Random;

/**
 * Runs a configurable number of paid spins and prints statistics to stdout.
 */
public class Simulator {

    private static final long MINOR_UNITS_PER_MAJOR = 1_000L;
    private static final long WIN_15X_MINOR = 15_000L;

    private static final String[] ROUND_WIN_BUCKET_LABELS = {
        "  0x    ", " <0.5x  ", " <1x    ", " <5x    ",
        " <10x   ", " <15x   ", " <25x   ", " <50x   ",
        " <100x  ", " <250x  ", " <1000x ", " 1000x+ "
    };

    private static final double[] ROUND_WIN_BUCKET_EDGES = {0, 0.5, 1, 5, 10, 15, 25, 50, 100, 250, 1000};

    private final int    paidSpinCount;
    private final Random rng;
    private final Random bonusMaskRng;
    private final GameEngine engine;

    private static final class WelfordAccumulator {
        private long n = 0;
        private double mean = 0.0;
        private double m2 = 0.0;

        void add(double x) {
            n++;
            double delta = x - mean;
            mean += delta / n;
            m2 += delta * (x - mean);
        }

        long count() { return n; }
        double avg() { return mean; }
        double variancePopulation() { return n > 0 ? m2 / n : 0.0; }
        double varianceSample() { return n > 1 ? m2 / (n - 1) : 0.0; }
    }

    public Simulator(GameEngine engine, int paidSpinCount, long seed) {
        this.engine = engine;
        this.paidSpinCount = paidSpinCount;
        this.rng = new Random(seed);
        // Separate deterministic stream for bonus-mask sampling to decouple it from other RNG consumers.
        this.bonusMaskRng = new Random(seed ^ 0x9E3779B97F4A7C15L);
    }

    public void run() {
        // Initialize accumulators.
        long overallGameBet = paidSpinCount; // bet = 1 per spin
        long mainGameWinMinor = 0L;
        long bonusGameWinMinor = 0L;

        // Track main-game and bonus-game counts.
        long   mainGameSpinsWithHitCount = 0;
        long   mainGameWildCount = 0;
        int    mainGameBonusRoundTriggeredCount = 0;
        long   mainGameConverterSeenSpinCount = 0; // paid spins with any converter (triggered or partial)
        long   mainGameConverterTriggeredCount = 0;    // triggered 2-high converter landings on paid spins
        long   mainGameConverterPartialCount = 0; // partial converter occurrences on paid spins
        long   bonusGameConverterSeenRoundCount = 0; // bonus rounds with any converter (triggered or partial)
        long   bonusGameConverterTriggeredRoundCount = 0; // bonus rounds with at least one triggered converter
        long   bonusGameSpinConverterPartialOccurrenceCount = 0; // partial converter occurrences across bonus free spins
        long   bonusGameWildCount = 0;

        WelfordAccumulator bonusGameRoundWinStats = new WelfordAccumulator();
        WelfordAccumulator mainGameSpinWinStats = new WelfordAccumulator();
        WelfordAccumulator overallGameRoundWinStats = new WelfordAccumulator();
        long totalBonusSpins = 0;
        long totalBonusWinningSpins = 0;
        long   overallRoundsAtOrAbove15xCount = 0;

        // Track win distribution buckets in bet multiples.
        long[] overallGameWinBuckets = new long[ROUND_WIN_BUCKET_LABELS.length];

        // Store main-game wins for median calculation (heap: ~80 MB for 10M doubles)
        double[] mainGameWinSamples = new double[paidSpinCount];
        double[] bonusGameRoundWinSamples = new double[64];
        int bonusGameRoundCount = 0;

        /* ---------------------
         * Main simulation loop
         * - execute one paid main-game spin
         * - aggregate main/bonus stats
         * - collect distribution buckets
         * --------------------- */
        for (int i = 0; i < paidSpinCount; i++) {
            boolean[] bonusMask = engine.precomputeMainGameBonusMask(bonusMaskRng);
            MainGameSpinResult mainSpinResult = engine.playMainGameSpin(rng, bonusMask);
            long mainGameSpinWinMinor = mainSpinResult.mainGameWinMinor;
            double mainGameSpinWin = toMajorUnits(mainGameSpinWinMinor);
            mainGameWinMinor += mainGameSpinWinMinor;
            mainGameWinSamples[i] = mainGameSpinWin;

            // Update online statistics.
            mainGameSpinWinStats.add(mainGameSpinWin);
            // Each paid spin counts as one overall round.
            overallGameRoundWinStats.add(mainGameSpinWin);

            // Update main-game counters.
            if (mainGameSpinWinMinor > 0L)  mainGameSpinsWithHitCount++;
            if (mainGameSpinWinMinor >= WIN_15X_MINOR) overallRoundsAtOrAbove15xCount++;
            mainGameWildCount += mainSpinResult.mainGameWildCount;
            // Use engine-reported pre-conversion converter counts from reel 5.
            mainGameConverterTriggeredCount += mainSpinResult.mainGameConverterTriggeredCount;
            mainGameConverterPartialCount += mainSpinResult.mainGameConverterPartialCount;
            if (mainSpinResult.mainGameConverterTriggeredCount + mainSpinResult.mainGameConverterPartialCount > 0) {
                mainGameConverterSeenSpinCount++;
            }
            if (mainSpinResult.mainGameBonusRoundTriggered) {
                BonusGameRoundResult bonusRoundResult = engine.playBonusGameRound(rng);
                long bonusRoundWinMinor = bonusRoundResult.bonusGameWinMinor;
                double bonusRoundWin = toMajorUnits(bonusRoundWinMinor);
                bonusGameWinMinor += bonusRoundWinMinor;
                if (bonusGameRoundCount == bonusGameRoundWinSamples.length) {
                    bonusGameRoundWinSamples = Arrays.copyOf(bonusGameRoundWinSamples, bonusGameRoundWinSamples.length * 2);
                }
                bonusGameRoundWinSamples[bonusGameRoundCount++] = bonusRoundWin;
                mainGameBonusRoundTriggeredCount++;
                bonusGameWildCount += bonusRoundResult.bonusGameWildCount;
                if (bonusRoundResult.bonusGameConverterTriggeredCount > 0) {
                    bonusGameConverterTriggeredRoundCount++;
                }
                if (bonusRoundResult.bonusGameConverterTriggeredCount + bonusRoundResult.bonusGameConverterPartialCount > 0) {
                    bonusGameConverterSeenRoundCount++;
                }
                bonusGameSpinConverterPartialOccurrenceCount += bonusRoundResult.bonusGameConverterPartialCount;

                // Update bonus and overall online statistics.
                bonusGameRoundWinStats.add(bonusRoundWin);
                // Update bonus-spin level counters.
                totalBonusSpins += bonusRoundResult.bonusRoundSpinCount;
                totalBonusWinningSpins += bonusRoundResult.bonusGameWinningSpinCount;
                overallGameRoundWinStats.add(bonusRoundWin);
                if (bonusRoundWinMinor >= WIN_15X_MINOR) overallRoundsAtOrAbove15xCount++;
                // Bucket the bonus-round total win as one overall round.
                overallGameWinBuckets[bucketIndex(bonusRoundWin, ROUND_WIN_BUCKET_EDGES)]++;
            }

            // Bucket the paid spin as one overall round.
            overallGameWinBuckets[bucketIndex(mainGameSpinWin, ROUND_WIN_BUCKET_EDGES)]++;
        }

        // Compute derived metrics.
        long overallGameWinMinor = mainGameWinMinor + bonusGameWinMinor;
        double overallGameWin = toMajorUnits(overallGameWinMinor);
        double overallGameRtp = (overallGameWin / overallGameBet) * 100.0;

        // overall variance: denominator is paid spins + triggered bonus rounds (same as win-bucket sections)
        double overallGameWinVariance = overallGameRoundWinStats.count() > 0 ? overallGameRoundWinStats.variancePopulation() : 0.0;
        double overallGameWinSampleVariance = overallGameRoundWinStats.count() > 1 ? overallGameRoundWinStats.varianceSample() : 0.0;
        long totalRounds = overallGameRoundWinStats.count();

        Arrays.sort(mainGameWinSamples);
        double mainGameWinAvg = mainGameSpinWinStats.count() > 0 ? mainGameSpinWinStats.avg() : 0.0;
        double mainGameWinVariance = mainGameSpinWinStats.count() > 0 ? mainGameSpinWinStats.variancePopulation() : 0.0;
        double mainGameWinSampleVariance = mainGameSpinWinStats.count() > 1 ? mainGameSpinWinStats.varianceSample() : 0.0;
        double mainGameWinMedian = medianFromSorted(mainGameWinSamples, mainGameWinSamples.length);

        double bonusGameRtp = (toMajorUnits(bonusGameWinMinor) / overallGameBet) * 100.0;
        double bonusGameHitFrequencyPerSpin = totalBonusSpins > 0 ? (totalBonusWinningSpins * 100.0 / totalBonusSpins) : 0.0;
        double bonusGameAvgWildsPerSpin = totalBonusSpins > 0 ? (bonusGameWildCount * 1.0 / totalBonusSpins) : 0.0;
        double bonusGameRoundWinAvg = bonusGameRoundWinStats.count() > 0 ? bonusGameRoundWinStats.avg() : 0.0;
        double bonusGameRoundWinVariance = bonusGameRoundWinStats.count() > 0 ? bonusGameRoundWinStats.variancePopulation() : 0.0;
        double bonusGameRoundWinSampleVariance = bonusGameRoundWinStats.count() > 1 ? bonusGameRoundWinStats.varianceSample() : 0.0;
        double bonusGameRoundWinMedian = 0.0;
        if (bonusGameRoundCount > 0) {
            Arrays.sort(bonusGameRoundWinSamples, 0, bonusGameRoundCount);
            bonusGameRoundWinMedian = medianFromSorted(bonusGameRoundWinSamples, bonusGameRoundCount);
        }

        double mainGameRtp = (toMajorUnits(mainGameWinMinor) / overallGameBet) * 100.0;

        // ---- print overall results ----
        printSectionHeader(String.format("  Overall Result (%,d Paid Spins)", paidSpinCount));
        System.out.printf("  Total Bet              : %,.2f%n", (double) overallGameBet);
        System.out.printf("  Total Win              : %,.2f%n", overallGameWin);
        System.out.printf("  RTP                    : %.4f%%%n", overallGameRtp);
        System.out.printf("  Variance.P / Round     : %.4f%n", overallGameWinVariance);
        System.out.printf("  Variance.S / Round     : %.4f%n", overallGameWinSampleVariance);
        System.out.printf("  P(Win >= 15x)          : %.4f%%%n", percentage(overallRoundsAtOrAbove15xCount, totalRounds));

        System.out.println();
        System.out.println("  Win Distribution per Round : (Paid Spins + Triggered Bonus Rounds)");
        System.out.printf("  %-14s  %8s  %s%n", "Bucket", "Count", "Share");
        for (int b = 0; b < overallGameWinBuckets.length; b++) {
            System.out.printf("  %-14s  %,8d  %.4f%%%n",
                ROUND_WIN_BUCKET_LABELS[b], overallGameWinBuckets[b], percentage(overallGameWinBuckets[b], totalRounds));
        }
        System.out.println();    

        // ---- print main game results (paid spins = main game) ----
        printSectionHeader("  Main Game Result");
        System.out.println("(1 Round = 1 Paid Spin)");
        System.out.println();
        System.out.printf("  RTP                      : %.4f%%%n", mainGameRtp);
        System.out.printf("  Hit Frequency (per Round): %.4f%%%n", percentage(mainGameSpinsWithHitCount, paidSpinCount));
        System.out.printf("  Avg Win / Round          : %.6f%n", mainGameWinAvg);
        System.out.printf("  Median Win / Round       : %.6f%n", mainGameWinMedian);
        System.out.printf("  Variance.P / Round       : %.4f%n", mainGameWinVariance);
        System.out.printf("  Variance.S / Round       : %.4f%n", mainGameWinSampleVariance);
        System.out.println();
        System.out.printf("  Bonus Round Trigger Rate : %.4f%% (1 in %.1f spins)%n",
            percentage(mainGameBonusRoundTriggeredCount, paidSpinCount),
            mainGameBonusRoundTriggeredCount > 0 ? (double) paidSpinCount / mainGameBonusRoundTriggeredCount : Double.POSITIVE_INFINITY);
        System.out.printf("  Avg Wilds / Round        : %.4f%n", (mainGameWildCount * 1.0 / paidSpinCount));
        System.out.println();    
        long mainGameConverterSeenCount = mainGameConverterSeenSpinCount;
        System.out.printf("  Converter Seen           : %,d (%.4f%% of paid spins)%n",
            mainGameConverterSeenCount, percentage(mainGameConverterSeenCount, paidSpinCount));
        System.out.printf("  - Triggered Occurrences  : %,d (%.4f%% per paid spin)%n",
            mainGameConverterTriggeredCount, percentage(mainGameConverterTriggeredCount, paidSpinCount));
        System.out.printf("  - Partial Occurrences    : %,d (%.4f%% per paid spin)%n",
            mainGameConverterPartialCount, percentage(mainGameConverterPartialCount, paidSpinCount));
        System.out.println();

        // ---- print bonus game results (free spins = bonus game) ----
        printSectionHeader("  Bonus Game Result");
        System.out.println("(1 Round = 10 Free Spins)");        
        System.out.println();    
        System.out.printf("  RTP                     : %.4f%%%n", bonusGameRtp);
        System.out.printf("  Hit Frequency (per Spin): %.4f%%%n", bonusGameHitFrequencyPerSpin);
        System.out.printf("  Avg Win / Round         : %.6f%n", bonusGameRoundWinAvg);
        System.out.printf("  Median Win / Round      : %.6f%n", bonusGameRoundWinMedian);
        System.out.printf("  Variance.P / Round      : %.4f%n", bonusGameRoundWinVariance);
        System.out.printf("  Variance.S / Round      : %.4f%n", bonusGameRoundWinSampleVariance);
        System.out.println();
        System.out.printf("  Avg Wilds / Spin        : %.4f%n", bonusGameAvgWildsPerSpin);
        System.out.println();    
        System.out.printf("  Converter Seen          : %,d%s%n", bonusGameConverterSeenRoundCount,
            mainGameBonusRoundTriggeredCount > 0 ? String.format(" (%.4f%% of bonus rounds)", percentage(bonusGameConverterSeenRoundCount, mainGameBonusRoundTriggeredCount)) : "");
        System.out.printf("  - Triggered Rounds      : %,d%s%n", bonusGameConverterTriggeredRoundCount,
            mainGameBonusRoundTriggeredCount > 0 ? String.format(" (%.4f%% of bonus rounds)", percentage(bonusGameConverterTriggeredRoundCount, mainGameBonusRoundTriggeredCount)) : "");
        System.out.printf("  - Partial Occurrences   : %,d%n", bonusGameSpinConverterPartialOccurrenceCount);
        System.out.printf("  - Partial Rate          : %s%s%n",
            totalBonusSpins > 0 ? String.format("%.4f%% per bonus spin", percentage(bonusGameSpinConverterPartialOccurrenceCount, totalBonusSpins)) : "n/a",
            mainGameBonusRoundTriggeredCount > 0 ? String.format(" (%.4f per bonus round)", (bonusGameSpinConverterPartialOccurrenceCount * 1.0 / mainGameBonusRoundTriggeredCount)) : "");

        System.out.println("=========================================");
    }

    private static double medianFromSorted(double[] sorted, int length) {
        int n = length;
        return (n % 2 == 0)
            ? (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
            : sorted[n / 2];
    }

    private static double percentage(long numerator, long denominator) {
        return denominator > 0 ? (numerator * 100.0 / denominator) : 0.0;
    }

    private static double toMajorUnits(long minorUnits) {
        return minorUnits / (double) MINOR_UNITS_PER_MAJOR;
    }

    private static void printSectionHeader(String title) {
        System.out.println("=========================================");
        System.out.println(title);
        System.out.println("=========================================");
    }

    /** Map a win value to a bucket index. */
    private static int bucketIndex(double spinWin, double[] edges) {
        if (spinWin == 0.0) return 0;
        for (int i = 1; i < edges.length; i++) {
            if (spinWin < edges[i]) return i;
        }
        return edges.length;
    }
}
