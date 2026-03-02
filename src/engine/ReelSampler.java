package engine;

import java.util.Arrays;
import java.util.Random;

import model.GameProfile;
import model.GameProfile.Symbol;

/**
 * Reel sampler: builds probability selectors and samples symbols per reel/row.
 */
final class ReelSampler {

    private static final int PAID_SPIN_PROFILE = 0;
    private static final int FREE_SPIN_PROFILE = 1;
    private static final int PROFILE_COUNT = 2;
    private static final int REEL_COUNT = 5;

    private static final int[] ROWS = {3, 4, 5, 4, 3};

    private final SymbolDistribution[][] specialDistributions;
    private final SymbolDistribution[][] specialWithoutBonusDistributions;
    private final SymbolDistribution[][] normalDistributions;
    private final GameProfile gameProfile;

    ReelSampler(GameProfile gameProfile) {
        this.gameProfile = gameProfile;
        specialDistributions = new SymbolDistribution[PROFILE_COUNT][REEL_COUNT];
        specialWithoutBonusDistributions = new SymbolDistribution[PROFILE_COUNT][REEL_COUNT];
        normalDistributions = new SymbolDistribution[PROFILE_COUNT][REEL_COUNT];
        for (int r = 0; r < REEL_COUNT; r++) {
            buildReel(PAID_SPIN_PROFILE, r, false);
            buildReel(FREE_SPIN_PROFILE, r, true);
        }
    }

    private static boolean isSpecial(Symbol symbol) {
        return symbol == Symbol.BONUS || symbol == Symbol.CONVERTER || symbol == Symbol.WILD;
    }

    private static boolean isSpecialNoBonus(Symbol symbol) {
        return symbol == Symbol.CONVERTER || symbol == Symbol.WILD;
    }

    private void buildReel(int profileIdx, int reel, boolean isBonusGameSpin) {
        Symbol[] all = Symbol.values();
        int count = all.length;
        double[] symbolProbabilities = new double[count];
        for (int i = 0; i < count; i++) {
            Symbol s = all[i];
            double p;
            if (s == Symbol.WILD) p = gameProfile.getWildProb(reel, isBonusGameSpin);
            else if (s == Symbol.CONVERTER) p = gameProfile.getConverterProb(reel, isBonusGameSpin);
            else if (s == Symbol.BONUS) p = gameProfile.getBonusProb(reel, isBonusGameSpin);
            else p = gameProfile.getNormalProb(reel, s, isBonusGameSpin);
            symbolProbabilities[i] = p;
        }

        double total = 0.0;
        for (double p : symbolProbabilities) total += p;
        if (!Double.isFinite(total) || total <= 0.0) {
            throw new IllegalArgumentException("Total reel probability must be > 0 on reel " + reel + " (total=" + total + ")");
        }

        int specialCount = 0;
        int specialNoBonusCount = 0;
        int normalCount = 0;
        for (int i = 0; i < count; i++) {
            Symbol sym = all[i];
            double p = symbolProbabilities[i];
            if (p <= 0.0) continue;
            if (isSpecial(sym)) {
                specialCount++;
                if (isSpecialNoBonus(sym)) specialNoBonusCount++;
            } else {
                normalCount++;
            }
        }
        // Distribution objects track totals; no separate total arrays are needed.

        // Build distributions while preserving absolute-weight cumulative sums.
        Symbol[] specialValues = new Symbol[specialCount];
        double[] specialWeights = new double[specialCount];
        // also prepare arrays excluding BONUS (only CONVERTER and WILD)
        Symbol[] specialNoBonusValues = new Symbol[specialNoBonusCount];
        double[] specialNoBonusWeights = new double[specialNoBonusCount];
        Symbol[] normalValues = new Symbol[normalCount];
        double[] normalWeights = new double[normalCount];
        int si = 0, ni = 0;
        int snb = 0;
        for (int i = 0; i < count; i++) {
            Symbol sym = all[i];
            double p = symbolProbabilities[i];
            if (p <= 0.0) continue;
            if (isSpecial(sym)) {
                specialValues[si] = sym;
                specialWeights[si] = p;
                si++;
                if (isSpecialNoBonus(sym)) {
                    specialNoBonusValues[snb] = sym;
                    specialNoBonusWeights[snb] = p;
                    snb++;
                }
            } else {
                normalValues[ni] = sym;
                normalWeights[ni] = p;
                ni++;
            }
        }

        specialDistributions[profileIdx][reel] = new SymbolDistribution(specialValues, specialWeights);
        normalDistributions[profileIdx][reel] = new SymbolDistribution(normalValues, normalWeights);
        specialWithoutBonusDistributions[profileIdx][reel] = new SymbolDistribution(specialNoBonusValues, specialNoBonusWeights);
    }

    /**
     * Generate a full grid with preselected BONUS cells using per-cell Bernoulli sampling,
     * then cap selections to at most `maxBonus` by randomly dropping extras.
     */
    Symbol[][] spinGrid(Random rng, boolean isBonusGameSpin, int maxBonus) {
        boolean[] selected = precomputeBonusMask(rng, isBonusGameSpin, maxBonus);

        return spinGridWithPreselectedBonusMask(rng, isBonusGameSpin, selected);
    }

    /**
     * Precompute BONUS mask for one spin:
     * - per-cell Bernoulli sampling with reel bonus probabilities
     * - capped to at most maxBonus selected cells
      *   (when trigger threshold == maxBonus, capping preserves trigger probability)
     */
    boolean[] precomputeBonusMask(Random rng, boolean isBonusGameSpin, int maxBonus) {
        int total = totalCellCount();

        // Sample BONUS per cell independently (Bernoulli trial with per-cell probability),
        // then cap the total selected to at most maxBonus by randomly dropping extras.
        boolean[] selected = new boolean[total];
        int selectedCount = 0;
        int cellIndex = 0;
        for (int reel = 0; reel < ROWS.length; reel++) {
            double bonusProbability = gameProfile.getBonusProb(reel, isBonusGameSpin);
            for (int row = 0; row < ROWS[reel]; row++) {
                if (bonusProbability > 0.0 && rng.nextDouble() < bonusProbability) {
                    selected[cellIndex] = true;
                    selectedCount++;
                } else {
                    selected[cellIndex] = false;
                }
                cellIndex++;
            }
        }

        // If Bernoulli sampling selects more than maxBonus cells, randomly drop extras.
        if (selectedCount > maxBonus) {
            int needToDrop = selectedCount - maxBonus;
            // Collect indices of selected cells.
            java.util.ArrayList<Integer> selIndices = new java.util.ArrayList<>();
            for (int i = 0; i < total; i++) if (selected[i]) selIndices.add(i);
            for (int d = 0; d < needToDrop; d++) {
                int removeAt = rng.nextInt(selIndices.size());
                int idxToRemove = selIndices.remove(removeAt);
                selected[idxToRemove] = false;
            }
        }

        return selected;
    }

    /** Generate a grid using a caller-provided preselected BONUS mask. */
    Symbol[][] spinGridWithPreselectedBonusMask(Random rng, boolean isBonusGameSpin, boolean[] selected) {
        int total = totalCellCount();
        if (selected == null || selected.length != total) {
            throw new IllegalArgumentException("Invalid preselected bonus mask length: expected " + total + " got " + (selected == null ? 0 : selected.length));
        }

        Symbol[][] grid = new Symbol[ROWS.length][];
        int idx = 0;
        for (int r = 0; r < ROWS.length; r++) {
            grid[r] = new Symbol[ROWS[r]];
            for (int row = 0; row < ROWS[r]; row++) {
                if (selected[idx]) grid[r][row] = Symbol.BONUS;
                else grid[r][row] = pickSymbolExcludingBonus(r, rng, isBonusGameSpin);
                idx++;
            }
        }
        return grid;
    }

    private static int totalCellCount() {
        int total = 0;
        for (int r = 0; r < ROWS.length; r++) total += ROWS[r];
        return total;
    }

    /** Sample a symbol but guarantee it is not BONUS (other specials allowed). */
    private Symbol pickSymbolExcludingBonus(int reel, Random rng, boolean isBonusGameSpin) {
        int profileIdx = isBonusGameSpin ? FREE_SPIN_PROFILE : PAID_SPIN_PROFILE;
        SymbolDistribution specialNoBonusDist = specialWithoutBonusDistributions[profileIdx][reel];
        SymbolDistribution normalDist = normalDistributions[profileIdx][reel];
        return sampleFromPools(reel, rng, specialNoBonusDist, normalDist);
    }

    /** Consolidated sampling helper for two pools (specials, normals). */
    private Symbol sampleFromPools(int reel, Random rng,
                                   SymbolDistribution poolA, SymbolDistribution poolB) {
        double poolAtotal = poolA.isEmpty() ? 0.0 : poolA.total();
        double poolBtotal = poolB.isEmpty() ? 0.0 : poolB.total();
        double total = poolAtotal + poolBtotal;
        double phaseRoll = rng.nextDouble() * total;
        if (!poolA.isEmpty() && phaseRoll < poolAtotal) return poolA.sampleWithValue(phaseRoll);
        if (!poolB.isEmpty() && phaseRoll < total) return poolB.sampleWithValue(phaseRoll - poolAtotal);
        // Should not happen if distributions were built/validated correctly; fail-fast to surface config error.
        if (!poolB.isEmpty()) return poolB.sample(rng);
        throw new IllegalStateException("phaseRoll fell outside expected probabilities on reel " + reel + " phase=" + phaseRoll + " pTotal=" + total);
    }

    /**
     * Concrete probability distribution for model.GameProfile.Symbol inlined to avoid
     * a separate file and reduce indirection.
     */
    private static final class SymbolDistribution {

        private final model.GameProfile.Symbol[] values;
        private final double[] cumulative;
        private final double total;

        SymbolDistribution(model.GameProfile.Symbol[] values, double[] weights) {
            if (values == null || weights == null || values.length != weights.length) {
                throw new IllegalArgumentException("values and weights must be same-length non-null arrays");
            }
            int n = values.length;
            int positive = 0;
            for (int i = 0; i < n; i++) {
                double w = weights[i];
                if (Double.isFinite(w) && w > 0.0) positive++;
            }
            if (positive == 0) {
                this.values = new model.GameProfile.Symbol[0];
                this.cumulative = new double[0];
                this.total = 0.0;
                return;
            }
            this.values = new model.GameProfile.Symbol[positive];
            this.cumulative = new double[positive];
            double c = 0.0;
            int idx = 0;
            for (int i = 0; i < n; i++) {
                double w = weights[i];
                if (!Double.isFinite(w) || w <= 0.0) continue;
                this.values[idx] = values[i];
                c += w;
                this.cumulative[idx] = c;
                idx++;
            }
            this.total = c;
        }

        boolean isEmpty() { return cumulative.length == 0; }

        double total() { return total; }

        model.GameProfile.Symbol sample(Random rng) {
            if (isEmpty()) throw new IllegalStateException("empty distribution");
            double r = rng.nextDouble() * total;
            return sampleWithValue(r);
        }

        model.GameProfile.Symbol sampleWithValue(double v) {
            if (isEmpty()) throw new IllegalStateException("empty distribution");
            int idx = Arrays.binarySearch(cumulative, v);
            if (idx < 0) idx = -idx - 1;
            if (idx >= values.length) idx = values.length - 1;
            return values[idx];
        }
    }
}
