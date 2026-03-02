package model;

final class BonusGameData {
    ////////////////////////////////////////////////////////////////////////////////////////////////////////    
    // NORMAL SYMBOLS
    ////////////////////////////////////////////////////////////////////////////////////////////////////////

    ///______PROBABILITY_________________________________________________________________________________
    // Shared with main profile for now; split in a later phase when bonus is tuned independently.
    static final double[][] NORMAL_SYMBOL_WEIGHTS = MainGameData.NORMAL_SYMBOL_WEIGHTS;

    ///______PAYOUT_______________________________________________________________________________________
    // Shared with main profile for now; split in a later phase when bonus is tuned independently.
    static final double[][] NORMAL_PAY = MainGameData.NORMAL_PAY;


    ////////////////////////////////////////////////////////////////////////////////////////////////////////    
    // SPECIAL SYMBOLS
    ////////////////////////////////////////////////////////////////////////////////////////////////////////
    
    ///______PROBABILITY - Bonus Symbol____________________________________________________________________
    // Bonus symbol is not used in the bonus game

    ///______PROBABILITY - Wild Symbol____________________________________________________________________
    /*  wild only helps winnings when it contributes to the left-side consecutive run, so increasing it in 
    the bonus game helps reach the target RTP without needing to increase the normal symbol probabilities 
    and thus the variance of the game */
    static final double WILD_PROB_PER_CELL = 0.18632;
    static final double[] WILD_PROB_BY_REEL =  {0.0, WILD_PROB_PER_CELL, WILD_PROB_PER_CELL, WILD_PROB_PER_CELL, 0.0};  // Only reels 2-4 have wilds

    ///______PROBABILITY - Converter Symbol_______________________________________________________________   
    // Currently equal to the main game probabilities, but can be tweaked independently if desired 
    static final double[] CONVERTER_PROB_BY_REEL =  MainGameData.CONVERTER_PROB_BY_REEL;  // Converter uses main-game probabilities

    private BonusGameData() {
    }
}
