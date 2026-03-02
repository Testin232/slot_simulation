package model;

public class GameProfile {

    public enum Symbol {
        S1, S2, S3, S4, S5, S6, S7, S8, S9, S10,
        CONVERTER,
        BONUS,
        WILD
    }

    private static final int NORMAL_SYMBOL_COUNT = 10;
    private static final double[] ZERO_BONUS_PROB_BY_REEL = new double[MainGameData.BONUS_PROB_BY_REEL.length];

    private static final class ProfileData {
        final double[][] baseProbs;
        final double[] bonusProb;
        final double[] converterProb;
        final double[] wildProb;
        final double[][] pay;

        ProfileData(double[][] baseProbs, double[] bonusProb, double[] converterProb, double[] wildProb, double[][] pay) {
            this.baseProbs = baseProbs;
            this.bonusProb = bonusProb;
            this.converterProb = converterProb;
            this.wildProb = wildProb;
            this.pay = pay;
        }
    }

    /* ---------------------
     * Model helpers / accessors
      * - profileForSpinType selection
          * - probability accessors used by ReelSampler
     * --------------------- */

    private static final ProfileData MAIN_DATA = createMainGameDataSet();
    private static final ProfileData BONUS_DATA = createBonusGameDataSet();

    private static ProfileData profileForSpinType(boolean isBonusGameSpin) {
        // Switch between main and bonus probability/paytable profiles.
        return isBonusGameSpin ? BONUS_DATA : MAIN_DATA;
    }

    public boolean isNormalSymbol(Symbol symbol) {
        return symbol.ordinal() < NORMAL_SYMBOL_COUNT;
    }

    public double getNormalProb(int reel, Symbol symbol, boolean isBonusGameSpin) {
        return isNormalSymbol(symbol)
            ? profileForSpinType(isBonusGameSpin).baseProbs[reel][symbol.ordinal()]
            : 0.0;
    }

    public double getBonusProb(int reel, boolean isBonusGameSpin) {
        if (isBonusGameSpin) {
            return 0.0;
        }
        return MAIN_DATA.bonusProb[reel];
    }

    public double getConverterProb(int reel, boolean isBonusGameSpin) {
        return profileForSpinType(isBonusGameSpin).converterProb[reel];
    }

    public double getWildProb(int reel, boolean isBonusGameSpin) {
        return profileForSpinType(isBonusGameSpin).wildProb[reel];
    }

    public double getPayoutForRunLength(Symbol symbol, int runLength, boolean isBonusGameSpin) {
        if (!isNormalSymbol(symbol)) {
            return 0.0;
        }

        double[] symbolPay = profileForSpinType(isBonusGameSpin).pay[symbol.ordinal()];
        if (runLength < 0 || runLength >= symbolPay.length) {
            return 0.0;
        }
        return symbolPay[runLength];
    }

    public int bonusSymbolsToTriggerRound() {
        return MainGameData.BONUS_TRIGGER_COUNT;
    }

    public int freeSpinsAwardedPerTrigger() {
        return MainGameData.FREE_SPINS_AWARDED;
    }

    private static ProfileData createMainGameDataSet() {
        return buildNormalizedProfileData(
            MainGameData.NORMAL_SYMBOL_WEIGHTS,
            MainGameData.BONUS_PROB_BY_REEL,
            MainGameData.CONVERTER_PROB_BY_REEL,
            MainGameData.WILD_PROB_BY_REEL,
            MainGameData.NORMAL_PAY
        );
    }

    private static ProfileData createBonusGameDataSet() {
        return buildNormalizedProfileData(
            BonusGameData.NORMAL_SYMBOL_WEIGHTS,
            ZERO_BONUS_PROB_BY_REEL,
            BonusGameData.CONVERTER_PROB_BY_REEL,
            BonusGameData.WILD_PROB_BY_REEL,
            BonusGameData.NORMAL_PAY
        );
    }

    private static ProfileData buildNormalizedProfileData(double[][] base, double[] bonus, double[] converter, double[] wild, double[][] pay) {
        int reels = base.length;
        int symbols = base[0].length;
        double[][] nbase = new double[reels][symbols];
        double[] nbonus = new double[bonus.length];
        double[] nconverter = new double[converter.length];
        double[] nwild = new double[wild.length];

        final double EPS = 1e-9;

        for (int r = 0; r < reels; r++) {
            double baseSum = 0.0;
            for (int s = 0; s < symbols; s++) baseSum += base[r][s];
            // Validate base weights.
            for (int s = 0; s < symbols; s++) {
                validateNonNegativeFinite("base weight on reel " + r + " symbol " + s, base[r][s]);
            }
            double b = valueOrZero(bonus, r);
            double c = valueOrZero(converter, r);
            double w = valueOrZero(wild, r);
            validateNonNegativeFinite("bonus prob on reel " + r, b);
            validateNonNegativeFinite("converter prob on reel " + r, c);
            validateNonNegativeFinite("wild prob on reel " + r, w);
            double specialSum = b + c + w;

            if (specialSum >= 1.0 - EPS) {
                throw new IllegalArgumentException("Special probabilities (bonus+converter+wild) sum to >= 1.0 (or within eps) on reel " + r + " sum=" + specialSum);
            }

            double available = 1.0 - specialSum;

            if (baseSum > 0.0 && available > 0.0) {
                // Re-scale normal-symbol weights to fill the remaining probability mass.
                double scale = available / baseSum;
                for (int s = 0; s < symbols; s++) nbase[r][s] = base[r][s] * scale;
            } else {
                for (int s = 0; s < symbols; s++) nbase[r][s] = 0.0;
            }

            if (r < nbonus.length) nbonus[r] = b;
            if (r < nconverter.length) nconverter[r] = c;
            if (r < nwild.length) nwild[r] = w;
        }

        return new ProfileData(nbase, nbonus, nconverter, nwild, pay);
    }

    private static double valueOrZero(double[] values, int index) {
        return index < values.length ? values[index] : 0.0;
    }

    private static void validateNonNegativeFinite(String label, double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException("Invalid " + label + ": " + value);
        }
    }

    /** Compute highest-paying base symbol (by 5-in-a-row payout) for the active profile. */
    public Symbol getHighestPayingNormalSymbol(boolean isBonusGameSpin) {
        ProfileData active = profileForSpinType(isBonusGameSpin);
        Symbol best = Symbol.S1;
        double bestVal = -1.0;
        for (int i = 0; i < NORMAL_SYMBOL_COUNT; i++) {
            double v5 = active.pay[i].length > 5 ? active.pay[i][5] : 0.0; // 5-in-a-row payout
            if (v5 > bestVal) { bestVal = v5; best = Symbol.values()[i]; }
        }
        return best;
    }
}
