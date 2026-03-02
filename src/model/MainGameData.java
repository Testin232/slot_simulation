package model;

final class MainGameData {
    ////////////////////////////////////////////////////////////////////////////////////////////////////////    
    // NORMAL SYMBOLS
    ////////////////////////////////////////////////////////////////////////////////////////////////////////

    ///______PROBABILITY_________________________________________________________________________________
    static final double[] WEIGHT_VECTOR_1 = { 5.9,  1.5,  1.5,  1.5,  1.5,  1.5,  1.0,  1.0,  1.0,  1.0 };
    static final double[] WEIGHT_VECTOR_2 = { 5.9,  2.0,  1.5,  1.5,  1.5,  1.5,  1.0,  1.0,  1.0,  1.0 };
    
    // Probability of normal symbols (S1-S10) on each reel
    static final double[][] NORMAL_SYMBOL_WEIGHTS = {
        WEIGHT_VECTOR_1,  // reel 1
        WEIGHT_VECTOR_1,  // reel 2
        WEIGHT_VECTOR_1,  // reel 3 (center)
        WEIGHT_VECTOR_2,  // reel 4
        WEIGHT_VECTOR_2   // reel 5
    };

    ///______PAYOUT_______________________________________________________________________________________
    // strict monotonic progression required: 3 < 4 < 5.
    static final double PAY_BASE = 1.2548;
    static final double PAY_3 = PAY_BASE;
    static final double PAY_4 = PAY_BASE + 1;
    static final double PAY_5 = PAY_BASE + 2;
    static final double PAY_LOW = 0.5;

    // Base payout per 0,1,2,3,4,5 chains of each symbol
    static final double[][] NORMAL_PAY;
    static {
        NORMAL_PAY = new double[][]{
            {0.0, 0.0, 0.0, 0.0, 0.0, 0.0},
            {0.0, 0.0, 0.0, PAY_3*PAY_LOW,  PAY_4*PAY_LOW,  PAY_5*PAY_LOW},
            {0.0, 0.0, 0.0, PAY_3*PAY_LOW,  PAY_4*PAY_LOW,  PAY_5*PAY_LOW},
            {0.0, 0.0, 0.0, PAY_3*PAY_LOW,  PAY_4*PAY_LOW,  PAY_5*PAY_LOW},
            {0.0, 0.0, 0.0, PAY_3*PAY_LOW,  PAY_4*PAY_LOW,  PAY_5*PAY_LOW},
            {0.0, 0.0, 0.0, PAY_3,          PAY_4,          PAY_5},
            {0.0, 0.0, 0.0, PAY_3,          PAY_4,          PAY_5},
            {0.0, 0.0, 0.0, PAY_3,          PAY_4,          PAY_5},
            {0.0, 0.0, 0.0, PAY_3,          PAY_4,          PAY_5},
            {0.0, 0.0, 0.0, PAY_3,          PAY_4,          PAY_5}
        };
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////////////    
    // SPECIAL SYMBOLS
    ////////////////////////////////////////////////////////////////////////////////////////////////////////

    ///______PROBABILITY & GAME CONFIG - Bonus Symbol______________________________________________________
    static final double BONUS_PROB_PER_CELL = 0.028904514; // theoretical value: 0.028904514
    static final double[] BONUS_PROB_BY_REEL = {0.0, BONUS_PROB_PER_CELL, BONUS_PROB_PER_CELL, BONUS_PROB_PER_CELL, 0.0};  // Only reels 2-4 have bonus symbols

    static final int BONUS_TRIGGER_COUNT = 3;     // how many bonus symbols trigger the bonus game
    static final int FREE_SPINS_AWARDED = 10;     // free spins awarded when bonus game triggers

    ///______PROBABILITY - Wild Symbol____________________________________________________________________
    static final double WILD_PROB_PER_CELL = 0.030708;
    static final double[] WILD_PROB_BY_REEL =  {0.0, WILD_PROB_PER_CELL, WILD_PROB_PER_CELL, WILD_PROB_PER_CELL, 0.0};  // Only reels 2-4 have wilds

    ///______PROBABILITY - Converter Symbol_______________________________________________________________
    static final double CONVERTER_PROB_PER_CELL = 0.072019; // converter fully lands 1 every ~100 spins 
    static final double[] CONVERTER_PROB_BY_REEL =  {0.0, 0.0, 0.0, 0.0, CONVERTER_PROB_PER_CELL};  // reel-5 only



    private MainGameData() {
    }
}