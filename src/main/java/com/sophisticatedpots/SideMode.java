package com.sophisticatedpots;

/** What one side of a hopper pot does with items. */
enum SideMode {
    NONE("Passive", 0xFF6F6F6F),
    INPUT("Input", 0xFF3B7BD9),
    FUEL("Fuel", 0xFFD9822B),
    OUTPUT("Output", 0xFF3FA34D);

    final String label;
    final int colour;

    SideMode(String label, int colour) {
        this.label = label;
        this.colour = colour;
    }

    static SideMode of(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : NONE;
    }

    SideMode next(boolean backwards) {
        return values()[(ordinal() + (backwards ? values().length - 1 : 1)) % values().length];
    }
}
