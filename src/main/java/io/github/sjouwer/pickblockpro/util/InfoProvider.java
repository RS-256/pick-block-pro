package io.github.sjouwer.pickblockpro.util;

import io.github.sjouwer.pickblockpro.PickBlockPro;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class InfoProvider {
    private static final Minecraft client = Minecraft.getInstance();

    private InfoProvider() {
    }

    public static void sendMessage(Component component) {
        if (client.player == null) {
            PickBlockPro.LOGGER.info(component.getString());
            return;
        }

        client.player.displayClientMessage(component, false);
    }

    public static void sendWarning(MutableComponent warningComponent) {
        if (client.player == null) {
            PickBlockPro.LOGGER.warn(warningComponent.getString());
            return;
        }

        warningComponent.withStyle(ChatFormatting.GOLD);
        client.player.displayClientMessage(warningComponent, false);
    }

    public static void sendError(MutableComponent errorComponent) {
        if (client.player == null) {
            PickBlockPro.LOGGER.error(errorComponent.getString());
            return;
        }

        errorComponent.withStyle(ChatFormatting.DARK_RED);
        client.player.displayClientMessage(errorComponent, false);
    }
}
