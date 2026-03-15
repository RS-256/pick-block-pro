package io.github.sjouwer.pickblockpro.config.tools;

import me.shedaniel.autoconfig.annotation.ConfigEntry.Gui.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

public class Crossbow extends Tool {
    @Tooltip
    String item = BuiltInRegistries.ITEM.getKey(Items.CROSSBOW).toString();
    int unbreaking = 3;
    int quick_charge = 3;
    int piercing = 4;
    boolean multishot = true;
    boolean mending = true;
}
