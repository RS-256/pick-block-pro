package io.github.sjouwer.pickblockpro.config.tools;

import me.shedaniel.autoconfig.annotation.ConfigEntry.Gui.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

public class Shears extends Tool {
    @Tooltip
    String item = BuiltInRegistries.ITEM.getKey(Items.SHEARS).toString();
    int unbreaking = 3;
    int efficiency = 5;
    boolean mending = true;
}
