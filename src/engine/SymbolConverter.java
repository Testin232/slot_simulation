package engine;

import java.util.ArrayList;
import java.util.Random;

import model.GameProfile;
import model.GameProfile.Symbol;

class SymbolConverter {

    static final class ConverterLandingCounts {
        final int converterTriggeredCount;
        final int converterPartialCount;

        ConverterLandingCounts(int converterTriggeredCount, int converterPartialCount) {
            this.converterTriggeredCount = converterTriggeredCount;
            this.converterPartialCount = converterPartialCount;
        }
    }

    SymbolConverter() {}

    Symbol[][] applyConverter(GameProfile gameProfile, Symbol[][] grid, boolean isBonusGameSpin, Random rng) {
        final int converterReel = 4; // reel index 5
        if (grid.length <= converterReel) return grid;

        Symbol[] converterColumn = grid[converterReel];
        int triggerStart = -1;
        for (int i = 0; i < converterColumn.length - 1; i++) {
            if (converterColumn[i] == Symbol.CONVERTER && converterColumn[i + 1] == Symbol.CONVERTER) {
                // Use the first adjacent pair and apply only one converter effect per grid.
                triggerStart = i;
                break;
            }
        }
        if (triggerStart < 0) return grid;

        Symbol[][] copy = new Symbol[grid.length][];
        for (int r = 0; r < grid.length; r++) {
            copy[r] = grid[r].clone();
        }

        // Resolve converter into the highest-paying normal symbol for the active profile.
        Symbol highest = gameProfile.getHighestPayingNormalSymbol(isBonusGameSpin);

        // Random pick from present normal symbols on the grid.
        int[] pickedPositions = pickRandomPresentNormalPositions(gameProfile, grid, rng);
        if (pickedPositions != null) {
            for (int packed : pickedPositions) {
                // Packed as (reel << 8) | row.
                int reelIndex = packed >> 8;
                int rowIndex = packed & 0xFF;
                copy[reelIndex][rowIndex] = highest;
            }
        }

        // convert the converter cells themselves in the copy
        copy[converterReel][triggerStart] = highest;
        copy[converterReel][triggerStart + 1] = highest;
        return copy; // only one converter effect applied per grid
    }

    private int[] pickRandomPresentNormalPositions(GameProfile model, Symbol[][] grid, Random rng) {
        ArrayList<Symbol> candidates = new ArrayList<>();
        boolean[] seen = new boolean[Symbol.values().length];
        for (int r = 0; r < grid.length; r++) {
            for (int row = 0; row < grid[r].length; row++) {
                Symbol s = grid[r][row];
                if (model.isNormalSymbol(s)) {
                    int symbolIndex = s.ordinal();
                    if (!seen[symbolIndex]) {
                        seen[symbolIndex] = true;
                        candidates.add(s);
                    }
                }
            }
        }

        if (candidates.isEmpty()) return null;
        Symbol chosen = candidates.get(rng.nextInt(candidates.size()));

        ArrayList<Integer> positions = new ArrayList<>();
        for (int r = 0; r < grid.length; r++) {
            for (int row = 0; row < grid[r].length; row++) {
                Symbol s = grid[r][row];
                if (s == chosen) {
                    positions.add((r << 8) | row);
                }
            }
        }
        int[] positionsArray = new int[positions.size()];
        for (int i = 0; i < positions.size(); i++) positionsArray[i] = positions.get(i);
        return positionsArray;
    }

    /**
     * Count converter occurrences (triggered 2-high and partial single-cell) on reel 5 of the supplied
     * symbol grid.
     */
    ConverterLandingCounts countConverterLandings(Symbol[][] grid) {
        final int converterReel = 4;
        int converterTriggeredCount = 0, converterPartialCount = 0;
        if (grid.length <= converterReel) return new ConverterLandingCounts(converterTriggeredCount, converterPartialCount);
        Symbol[] converterColumn = grid[converterReel];
        boolean[] used = new boolean[converterColumn.length];
        for (int r = 0; r < converterColumn.length - 1; r++) {
            if (converterColumn[r] == Symbol.CONVERTER && converterColumn[r + 1] == Symbol.CONVERTER && !used[r] && !used[r + 1]) {
                converterTriggeredCount++;
                used[r] = true;
                used[r + 1] = true;
            }
        }
        for (int r = 0; r < converterColumn.length; r++) {
            if (converterColumn[r] == Symbol.CONVERTER && !used[r]) {
                converterPartialCount++;
            }
        }
        return new ConverterLandingCounts(converterTriggeredCount, converterPartialCount);
    }
}
