package com.sophisticatedpots;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;

import java.text.DecimalFormat;

/** Botany Pots' own tooltip lines, from its language file. */
final class PotText {
    static Component warning(String key) {
        return line(key).withStyle(ChatFormatting.RED);
    }

    static Component item(String key) {
        return line(key).withStyle(ChatFormatting.GREEN);
    }

    static Component id(String key, ResourceLocation id) {
        return line(key, id.toString()).withStyle(ChatFormatting.GRAY);
    }

    static Component modifier(float value) {
        ChatFormatting color = value > 1 ? ChatFormatting.GREEN : value < 1 ? ChatFormatting.RED : ChatFormatting.GRAY;
        return line("soil_modifier", new TextComponent(new DecimalFormat("##.##").format(value)).withStyle(color))
                .withStyle(ChatFormatting.GRAY);
    }

    private static TranslatableComponent line(String key, Object... args) {
        return new TranslatableComponent("tooltip.botanypots." + key, args);
    }
}
