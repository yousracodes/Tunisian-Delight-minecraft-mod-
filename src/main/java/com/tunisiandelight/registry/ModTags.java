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

    // Cross-mod compatible ingredient tags
    public static final TagKey<Item> MLOUKHIA = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "crops/mloukhia"));

    public static final TagKey<Item> PEPPER = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "crops/pepper"));

    public static final TagKey<Item> GREEN_PEPPER = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "crops/green_pepper"));

    public static final TagKey<Item> RED_PEPPER = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "crops/red_pepper"));

    public static final TagKey<Item> SORGHUM = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "crops/sorghum"));

    public static final TagKey<Item> CHICKPEA = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "crops/chickpea"));

    public static final TagKey<Item> OLIVE = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "fruits/olive"));

    public static final TagKey<Item> ZGOUGOU = ItemTags.create(
            new ResourceLocation(TunisianDelight.MOD_ID, "zgougou"));
}
