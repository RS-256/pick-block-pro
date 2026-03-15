package io.github.sjouwer.pickblockpro.config.tools;

import me.shedaniel.autoconfig.annotation.ConfigEntry.Gui.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

public class Brush extends Tool {
    @Tooltip
    String item = BuiltInRegistries.ITEM.getKey(Items.BRUSH).toString();
    int unbreaking = 3;
    boolean mending = true;
}
