package io.github.sjouwer.pickblockpro.config.tools;

import me.shedaniel.autoconfig.annotation.ConfigEntry.Gui.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

public class Trident extends Tool {
    @Tooltip
    String item = BuiltInRegistries.ITEM.getKey(Items.TRIDENT).toString();
    int unbreaking = 3;
    int impaling = 5;
    int riptide = 3;
    int loyalty = 3;
    boolean channeling = true;
    boolean mending = true;
}
