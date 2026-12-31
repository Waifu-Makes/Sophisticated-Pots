package com.sophisticatedpots;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Server settings, sent to clients on joining. The file is world/serverconfig/sophisticatedpots-server.toml;
 * a copy in defaultconfigs/ is used for new worlds.
 */
final class PotConfig {
    static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.IntValue[] COLUMNS = new ForgeConfigSpec.IntValue[PotTier.MAX + 1];
    static final ForgeConfigSpec.IntValue[] ROWS = new ForgeConfigSpec.IntValue[PotTier.MAX + 1];
    static final ForgeConfigSpec.IntValue[] UPGRADE_SLOTS = new ForgeConfigSpec.IntValue[PotTier.MAX + 1];
    static final ForgeConfigSpec.IntValue[] EXTRA_PAIRS = new ForgeConfigSpec.IntValue[PotTier.MAX + 1];
    static final ForgeConfigSpec.IntValue ELITE_LANES;
    static final ForgeConfigSpec.IntValue ULTRA_LANES;
    static final ForgeConfigSpec.IntValue CREATIVE_LANES;
    static final ForgeConfigSpec.IntValue TRANSFER_INTERVAL;
    static final ForgeConfigSpec.IntValue STACKS_PER_TRANSFER;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("Storage, upgrade slots and extra soil and seed pairs of each pot tier.").push("tiers");
        int[][] defaults = {{5, 4, 1, 0}, {6, 5, 2, 1}, {7, 6, 3, 2}, {9, 6, 4, 3}, {12, 6, 5, 3}};
        for (int tier = 1; tier <= PotTier.MAX; tier++) {
            int[] d = defaults[tier - 1];
            builder.push(PotTier.NAMES[tier]);
            COLUMNS[tier] = builder.defineInRange("columns", d[0], 4, 12);
            ROWS[tier] = builder.defineInRange("rows", d[1], 2, 6);
            UPGRADE_SLOTS[tier] = builder.defineInRange("upgradeSlots", d[2], 1, 5);
            EXTRA_PAIRS[tier] = builder.defineInRange("extraPlants", d[3], 0, PotTier.MAX_EXTRA_PAIRS);
            builder.pop();
        }
        builder.pop();
        builder.comment("How many items the multi-lane furnace upgrades cook at once.").push("furnaceLanes");
        ELITE_LANES = builder.defineInRange("elite", 2, 1, 5);
        ULTRA_LANES = builder.defineInRange("ultra", 3, 1, 5);
        CREATIVE_LANES = builder.defineInRange("creative", 5, 1, 5);
        builder.pop();
        builder.comment("Pushing and pulling by hopper pots on their Input, Fuel and Output sides.").push("transfer");
        TRANSFER_INTERVAL = builder.comment("Ticks between transfers.").defineInRange("interval", 20, 1, 200);
        STACKS_PER_TRANSFER = builder.comment("Most stacks moved through one side each time.")
                .defineInRange("stacks", 72, 1, 72);
        builder.pop();
        SPEC = builder.build();
    }

    private PotConfig() {}
}
