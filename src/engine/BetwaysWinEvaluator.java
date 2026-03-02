package engine;

import model.GameProfile;
import model.GameProfile.Symbol;

class BetwaysWinEvaluator {

    BetwaysWinEvaluator() {}

    /**
     * Evaluate betways wins for normal symbols (S1..S10) on the supplied grid.
        * Uses local wild-aware per-reel counts and
        * `model.getPayoutForRunLength(symbol, run, isBonusGameSpin)` for paytable lookup.
        * Converter effects are already applied to the input grid.
      */
    public double evaluateBetwaysWins(GameProfile model, Symbol[][] grid, boolean isBonusGameSpin) {
        double total = 0.0;
        Symbol[] normalSymbols = {
            Symbol.S1, Symbol.S2, Symbol.S3, Symbol.S4, Symbol.S5,
            Symbol.S6, Symbol.S7, Symbol.S8, Symbol.S9, Symbol.S10
        };

        for (Symbol sym : normalSymbols) {
            int[] count = countPerReelIncludingWilds(grid, sym);

            int run = 0;
            for (int r = 0; r < count.length; r++) {
                // Betways run must be consecutive from reel 1; stop at first empty reel.
                if (count[r] > 0) run = r + 1;
                else break;
            }

            if (run >= 3) {
                long ways = 1;
                for (int r = 0; r < run; r++) ways *= count[r];
                total += ways * model.getPayoutForRunLength(sym, run, isBonusGameSpin);
            }
        }

        return total;
    }

    private int[] countPerReelIncludingWilds(Symbol[][] grid, Symbol target) {
        int reels = grid.length;
        int[] counts = new int[reels];
        for (int r = 0; r < reels; r++) {
            int count = 0;
            for (int row = 0; row < grid[r].length; row++) {
                Symbol symbol = grid[r][row];
                if (symbol == target || symbol == Symbol.WILD) count++;
            }
            counts[r] = count;
        }
        return counts;
    }
}
