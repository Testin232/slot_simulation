package engine;

import java.util.Random;

import model.GameProfile;
import model.GameProfile.Symbol;

/**
 * Core game engine.
 * - Main game API: one paid spin.
 * - Bonus game API: one triggered bonus round (10 free spins).
 */
public class GameEngine {
    private final GameProfile gameProfile;
    private final ReelSampler reelSampler;
    private final BetwaysWinEvaluator betwaysEvaluator;
    private final SymbolConverter symbolConverter;
    private static final long MINOR_UNITS_PER_MAJOR = 1_000L;
    // ReelSampler handles grid generation and optional preselected bonus masks.

    private GameEngine(GameProfile gameProfile) {
        this.gameProfile = gameProfile;
        this.reelSampler = new ReelSampler(gameProfile);
        this.betwaysEvaluator = new BetwaysWinEvaluator();
        this.symbolConverter = new SymbolConverter();
    }

    public static GameEngine createForSimulation() {
        return new GameEngine(new GameProfile());
    }

    /**
     * Execute one paid main-game spin.
     * A paid spin may trigger a bonus round, but bonus spins are not executed here.
     */
    public MainGameSpinResult playMainGameSpin(Random rng) {
        return playMainGameSpin(rng, null);
    }

    /**
     * Execute one paid main-game spin using a precomputed bonus mask when supplied.
     * A paid spin may trigger a bonus round, but bonus spins are not executed here.
     */
    public MainGameSpinResult playMainGameSpin(Random rng, boolean[] bonusMask) {
        Symbol[][] mainGameGrid = (bonusMask == null)
            ? spinGrid(rng, false)
            : spinGridWithPreselectedBonusMask(rng, false, bonusMask);
        // Count converter landings on the original (pre-conversion) main-game grid.
        SymbolConverter.ConverterLandingCounts mainGameConverterCounts = this.symbolConverter.countConverterLandings(mainGameGrid);
        int mainGameConverterTriggeredCount = mainGameConverterCounts.converterTriggeredCount;
        int mainGameConverterPartialCount = mainGameConverterCounts.converterPartialCount;
        // Apply converter effects on a copied grid before payout evaluation.
        Symbol[][] convertedMainGameGrid = this.symbolConverter.applyConverter(gameProfile, mainGameGrid, false, rng);
        long mainGameWinMinor = toMinorUnits(
            this.betwaysEvaluator.evaluateBetwaysWins(gameProfile, convertedMainGameGrid, false)
        );
        int bonusSymbolsToTriggerRound = gameProfile.bonusSymbolsToTriggerRound();

        int mainGameBonusSymbolCount = countBonusSymbolsUpTo(mainGameGrid, bonusSymbolsToTriggerRound);
        int mainGameWildCount = countWildsInReelRange(mainGameGrid, 1, 3);

        // Bonus triggering depends only on BONUS symbols, not converter events.
        boolean mainGameBonusRoundTriggered = mainGameBonusSymbolCount >= bonusSymbolsToTriggerRound;

        return new MainGameSpinResult(
            mainGameWinMinor,
            mainGameBonusRoundTriggered,
            mainGameBonusSymbolCount,
            mainGameWildCount,
            mainGameConverterTriggeredCount,
            mainGameConverterPartialCount
        );
    }

    /**
     * Execute one triggered bonus round (10 free spins with the current game profile).
     */
    public BonusGameRoundResult playBonusGameRound(Random rng) {
        int bonusRoundSpinCount = gameProfile.freeSpinsAwardedPerTrigger();
        long bonusGameWinMinor = 0L;
        int bonusGameWildCount = 0;
        int bonusGameConverterTriggeredCount = 0;
        int bonusGameConverterPartialCount = 0;
        int bonusGameWinningSpinCount = 0;

        for (int i = 0; i < bonusRoundSpinCount; i++) {
            Symbol[][] bonusGameGrid = spinGrid(rng, true);
            SymbolConverter.ConverterLandingCounts counts = this.symbolConverter.countConverterLandings(bonusGameGrid);
            bonusGameConverterTriggeredCount += counts.converterTriggeredCount;
            bonusGameConverterPartialCount += counts.converterPartialCount;
            Symbol[][] convertedBonusGameGrid = this.symbolConverter.applyConverter(gameProfile, bonusGameGrid, true, rng);
            long spinWinMinor = toMinorUnits(
                this.betwaysEvaluator.evaluateBetwaysWins(gameProfile, convertedBonusGameGrid, true)
            );
            bonusGameWinMinor += spinWinMinor;
            if (spinWinMinor > 0L) {
                bonusGameWinningSpinCount++;
            }
            bonusGameWildCount += countWildsInReelRange(bonusGameGrid, 1, 3);
        }

        return new BonusGameRoundResult(
            bonusGameWinMinor,
            bonusGameWinningSpinCount,
            bonusRoundSpinCount,
            bonusGameWildCount,
            bonusGameConverterTriggeredCount,
            bonusGameConverterPartialCount
        );
    }

    /* ---------------------
     * Grid generation / helpers
     * --------------------- */

    private Symbol[][] spinGrid(Random rng, boolean isBonusGameSpin) {
        int maxBonus = gameProfile.bonusSymbolsToTriggerRound();
        return reelSampler.spinGrid(rng, isBonusGameSpin, maxBonus);
    }

    /** Precompute bonus mask for a paid main-game spin. */
    public boolean[] precomputeMainGameBonusMask(Random rng) {
        int maxBonus = gameProfile.bonusSymbolsToTriggerRound();
        return reelSampler.precomputeBonusMask(rng, false, maxBonus);
    }

    private Symbol[][] spinGridWithPreselectedBonusMask(Random rng, boolean isBonusGameSpin, boolean[] bonusMask) {
        return reelSampler.spinGridWithPreselectedBonusMask(rng, isBonusGameSpin, bonusMask);
    }

    private static long toMinorUnits(double majorUnits) {
        return Math.round(majorUnits * MINOR_UNITS_PER_MAJOR);
    }

    private static int countBonusSymbolsUpTo(Symbol[][] grid, int maxBonusSymbols) {
        int bonusSymbolCount = 0;
        for (int r = 0; r < grid.length; r++) {
            for (Symbol s : grid[r]) {
                if (s == Symbol.BONUS && bonusSymbolCount < maxBonusSymbols) {
                    // Cap count at the trigger threshold to align with mask-capped bonus generation.
                    bonusSymbolCount++;
                }
            }
        }
        return bonusSymbolCount;
    }

    private static int countWildsInReelRange(Symbol[][] grid, int startReelInclusive, int endReelInclusive) {
        if (grid == null) return 0;
        int total = 0;
        int start = Math.max(0, startReelInclusive);
        int end = Math.min(grid.length - 1, endReelInclusive);
        for (int r = start; r <= end; r++) {
            for (int row = 0; row < grid[r].length; row++) {
                if (grid[r][row] == Symbol.WILD) total++;
            }
        }
        return total;
    }

    /** Immutable result of one paid main-game spin. */
    public static class MainGameSpinResult {
        public final long mainGameWinMinor;
        public final boolean mainGameBonusRoundTriggered;
        public final int mainGameBonusSymbolCount;
        public final int mainGameWildCount;
        public final int mainGameConverterTriggeredCount;
        public final int mainGameConverterPartialCount;

        public MainGameSpinResult(
            long mainGameWinMinor,
            boolean mainGameBonusRoundTriggered,
            int mainGameBonusSymbolCount,
            int mainGameWildCount,
            int mainGameConverterTriggeredCount,
            int mainGameConverterPartialCount) {
            this.mainGameWinMinor = mainGameWinMinor;
            this.mainGameBonusRoundTriggered = mainGameBonusRoundTriggered;
            this.mainGameBonusSymbolCount = mainGameBonusSymbolCount;
            this.mainGameWildCount = mainGameWildCount;
            this.mainGameConverterTriggeredCount = mainGameConverterTriggeredCount;
            this.mainGameConverterPartialCount = mainGameConverterPartialCount;
        }
    }

    /** Immutable aggregate result of one bonus round (10 free spins). */
    public static class BonusGameRoundResult {
        public final long bonusGameWinMinor;
        public final int bonusGameWinningSpinCount;
        public final int bonusRoundSpinCount;
        public final int bonusGameWildCount;
        public final int bonusGameConverterTriggeredCount;
        public final int bonusGameConverterPartialCount;

        public BonusGameRoundResult(
            long bonusGameWinMinor,
            int bonusGameWinningSpinCount,
            int bonusRoundSpinCount,
            int bonusGameWildCount,
            int bonusGameConverterTriggeredCount,
            int bonusGameConverterPartialCount) {
            this.bonusGameWinMinor = bonusGameWinMinor;
            this.bonusGameWinningSpinCount = bonusGameWinningSpinCount;
            this.bonusRoundSpinCount = bonusRoundSpinCount;
            this.bonusGameWildCount = bonusGameWildCount;
            this.bonusGameConverterTriggeredCount = bonusGameConverterTriggeredCount;
            this.bonusGameConverterPartialCount = bonusGameConverterPartialCount;
        }
    }
}