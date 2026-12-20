package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public class ModTags {
    public static final TagKey<Item> COOKING_OIL = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "cooking_oil"));

    /** What can go in the kanoun's coal slot (coal and charcoal by default). */
    public static final TagKey<Item> KANOUN_FUEL = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "kanoun_fuel"));
}
