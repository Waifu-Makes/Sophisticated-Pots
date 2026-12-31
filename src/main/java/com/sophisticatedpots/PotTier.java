package com.sophisticatedpots;

/** Hopper pot tiers: 0 is a plain pot, then copper, iron, gold, diamond and netherite. */
final class PotTier {
    static final String[] NAMES = {"", "copper", "iron", "gold", "diamond", "netherite"};
    static final int MAX = 5;
    /** The most soil and seed pairs any tier adds to the pot's own. */
    static final int MAX_EXTRA_PAIRS = 3;

    private PotTier() {}

    // Tier 0 is a plain pot and is not configurable.
    static int upgradeSlots(int tier) {
        return tier == 0 ? 1 : PotConfig.UPGRADE_SLOTS[tier].get();
    }

    static int columns(int tier) {
        return tier == 0 ? 4 : PotConfig.COLUMNS[tier].get();
    }

    static int rows(int tier) {
        return tier == 0 ? 3 : PotConfig.ROWS[tier].get();
    }

    static int slots(int tier) {
        return columns(tier) * rows(tier);
    }

    static int extraPairs(int tier) {
        return tier == 0 ? 0 : PotConfig.EXTRA_PAIRS[tier].get();
    }

    /** Slots across the window: Sophisticated's screens come 9 or 12 wide. */
    static int width(int tier) {
        return columns(tier) > 9 ? 12 : 9;
    }
}
