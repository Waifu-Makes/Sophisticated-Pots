package com.sophisticatedpots;

/** Hopper pot tiers: 0 is a plain pot, then copper, iron, gold, diamond and netherite. */
final class PotTier {
    static final String[] NAMES = {"", "copper", "iron", "gold", "diamond", "netherite"};
    static final int MAX = 5;
    /** The most soil and seed pairs any tier adds to the pot's own. */
    static final int MAX_EXTRA_PAIRS = 3;

    private static final int[] COLUMNS = {4, 5, 6, 7, 9, 12};
    private static final int[] ROWS = {3, 4, 5, 6, 6, 6};
    private static final int[] EXTRA_PAIRS = {0, 0, 1, 2, 3, 3};

    /** As many as a barrel of the same material. */
    private static final int[] UPGRADE_SLOTS = {1, 1, 2, 3, 4, 5};

    private PotTier() {}

    static int upgradeSlots(int tier) {
        return UPGRADE_SLOTS[tier];
    }

    static int columns(int tier) {
        return COLUMNS[tier];
    }

    static int rows(int tier) {
        return ROWS[tier];
    }

    static int slots(int tier) {
        return COLUMNS[tier] * ROWS[tier];
    }

    static int extraPairs(int tier) {
        return EXTRA_PAIRS[tier];
    }

    /** Slots across the window: Sophisticated's screens come 9 or 12 wide. */
    static int width(int tier) {
        return COLUMNS[tier] > 9 ? 12 : 9;
    }
}
