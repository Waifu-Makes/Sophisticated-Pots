package com.sophisticatedpots;

import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeSlotChangeResult;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeCountLimitConfig;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeGroup;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeItemBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeConfig;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.IAutoCookingUpgradeItem;
import net.p3pp3rf1y.sophisticatedstorage.SophisticatedStorage;

import java.util.Set;

/** An auto cooking upgrade with several lanes. It only fits botany pots. */
class MultiCookingItem extends UpgradeItemBase<MultiCookingWrapper> implements IAutoCookingUpgradeItem {
    private static final UpgradeType<MultiCookingWrapper> TYPE = new UpgradeType<>(MultiCookingWrapper::new);
    private static final IUpgradeCountLimitConfig ONE_EACH = new IUpgradeCountLimitConfig() {
        @Override
        public int getMaxUpgradesPerStorage(String storageType, ResourceLocation name) {
            return 1;
        }

        @Override
        public int getMaxUpgradesInGroupPerStorage(String storageType, UpgradeGroup group) {
            return Integer.MAX_VALUE;
        }
    };

    final CookingKind kind;
    final int lanes;

    MultiCookingItem(CookingKind kind, int lanes) {
        super(SophisticatedStorage.CREATIVE_TAB, ONE_EACH);
        this.kind = kind;
        this.lanes = lanes;
    }

    @Override
    public UpgradeType<MultiCookingWrapper> getType() {
        return TYPE;
    }

    @Override
    public AutoCookingUpgradeConfig getAutoCookingUpgradeConfig() {
        return kind.config();
    }

    @Override
    public UpgradeSlotChangeResult canAddUpgradeTo(IStorageWrapper storageWrapper, ItemStack stack,
                                                   boolean firstLevelStorage, boolean isClientSide) {
        if (!(storageWrapper instanceof PotStorage)) {
            return new UpgradeSlotChangeResult.Fail(new TextComponent("This upgrade only fits botany pots"),
                    Set.of(), Set.of(), Set.of());
        }
        return super.canAddUpgradeTo(storageWrapper, stack, firstLevelStorage, isClientSide);
    }
}
