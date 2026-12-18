package com.seanfulton.MythKeeper.campaign.entity;

/**
 * The 5th Edition creature sizes, with the squares (5 ft) one takes up along each side. A fixed list
 * until sheet templates can bring their own.
 */
public enum CreatureSize {
    TINY(0.5),
    SMALL(1),
    MEDIUM(1),
    LARGE(2),
    HUGE(3),
    /** "20 by 20 feet or larger": 4 to {@link #MAX_SQUARES}. */
    GARGANTUAN(4);

    public static final int MAX_SQUARES = 6;

    private final double squares;

    CreatureSize(double squares) {
        this.squares = squares;
    }

    /** The usual number of squares along each side. */
    public double squares() {
        return squares;
    }

    public boolean allows(double squares) {
        return this == GARGANTUAN
                ? squares >= this.squares && squares <= MAX_SQUARES && squares == Math.rint(squares)
                : squares == this.squares;
    }
}
