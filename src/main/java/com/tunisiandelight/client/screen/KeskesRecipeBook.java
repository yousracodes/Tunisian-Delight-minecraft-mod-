package com.tunisiandelight.client.screen;

import com.tunisiandelight.blockentity.KeskesBlockEntity;
import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.tag.ForgeTags;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * What the Keskes screen's recipe book lists. The Keskes decides its dish in code
 * ({@link KeskesBlockEntity#resolveOutput()}), so keep this list in step with it.
 */
public final class KeskesRecipeBook {
    public enum Broth {
        WATER("water"), SAUCE("sauce"), EITHER("either");

        public final String key;

        Broth(String key) {
            this.key = key;
        }

        public ItemStack[] icons() {
            ItemStack water = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
            ItemStack sauce = new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.TOMATO_SAUCE.get());
            return switch (this) {
                case WATER -> new ItemStack[]{water};
                case SAUCE -> new ItemStack[]{sauce};
                case EITHER -> new ItemStack[]{water, sauce};
            };
        }
    }

    /** One lower-pot slot: the items that fit it (cycled in the book) and an optional hint line. */
    public record Part(ItemStack[] options, @Nullable String noteKey) {
    }

    public record Entry(ItemStack result, ItemStack[] basket, Broth broth, List<Part> parts) {
    }

    private KeskesRecipeBook() {
    }

    /** Built each time the screen opens, so tag contents follow the world's datapacks. */
    public static List<Entry> build() {
        int servings = KeskesBlockEntity.MAX_GRAIN_PORTIONS * KeskesBlockEntity.SERVINGS_PER_GRAIN;
        ItemStack[] couscous = grain(ModItems.RAW_COUSCOUS.get());
        ItemStack[] rice = withCount(tag(ForgeTags.GRAIN_RICE));
        ItemStack[] nwasser = grain(ModItems.RAW_NWASSER.get());
        ItemStack[] mhammes = grain(ModItems.RAW_MHAMMES.get());

        Part redMeat = new Part(concat(tag(ForgeTags.RAW_MUTTON), tag(ForgeTags.RAW_BEEF),
                items(Items.COOKED_MUTTON, Items.COOKED_BEEF)), null);
        Part chicken = new Part(concat(tag(ForgeTags.RAW_CHICKEN), items(Items.COOKED_CHICKEN)), null);
        Part fish = new Part(tag(ItemTags.FISHES), null);
        Part chickpea = new Part(tag(ModTags.CHICKPEA), null);
        Part vegetable = new Part(items(Items.CARROT, Items.POTATO, Items.BEETROOT,
                vectorwing.farmersdelight.common.registry.ModItems.ONION.get(),
                vectorwing.farmersdelight.common.registry.ModItems.TOMATO.get(),
                vectorwing.farmersdelight.common.registry.ModItems.CABBAGE.get(),
                vectorwing.farmersdelight.common.registry.ModItems.PUMPKIN_SLICE.get(),
                ModItems.RED_PEPPER.get()), "tooltip.tunisiandelight.keskes_book.different_vegetable");
        Part dates = new Part(tag(ModTags.DRIED_DATES), null);
        Part zgougou = new Part(tag(ModTags.ZGOUGOU), "tooltip.tunisiandelight.keskes_book.optional");
        Part tomato = new Part(concat(tag(ForgeTags.VEGETABLES_TOMATO), items(ModItems.GRILLED_TOMATO.get())),
                "tooltip.tunisiandelight.keskes_book.or_sauce");

        List<Entry> list = new ArrayList<>();
        list.add(new Entry(result(ModItems.LAMB_COUSCOUS.get(), servings), couscous, Broth.SAUCE,
                List.of(redMeat, chickpea, vegetable, vegetable)));
        list.add(new Entry(result(ModItems.CHICKEN_COUSCOUS.get(), servings), couscous, Broth.SAUCE,
                List.of(chicken, chickpea, vegetable, vegetable)));
        list.add(new Entry(result(ModItems.FISH_COUSCOUS.get(), servings), couscous, Broth.SAUCE,
                List.of(fish, vegetable, vegetable)));
        list.add(new Entry(result(ModItems.VEGETABLE_COUSCOUS.get(), servings), couscous, Broth.SAUCE,
                List.of(chickpea, vegetable, vegetable, vegetable)));
        list.add(new Entry(result(ModItems.MESFOUF.get(), servings), couscous, Broth.WATER,
                List.of(dates, zgougou)));
        list.add(new Entry(result(ModItems.CHICKEN_NWASSER.get(), servings), nwasser, Broth.SAUCE,
                List.of(chicken, chickpea)));
        list.add(new Entry(result(ModItems.MHAMMES.get(), servings), mhammes, Broth.SAUCE,
                List.of(chickpea, vegetable)));
        list.add(new Entry(result(vectorwing.farmersdelight.common.registry.ModItems.COOKED_RICE.get(), servings),
                rice, Broth.WATER, List.of()));
        list.add(new Entry(result(ModItems.ROUZ_JERBI.get(), servings), rice, Broth.EITHER,
                List.of(redMeat, tomato)));
        list.add(new Entry(result(ModItems.ROUZ_JERBI_CHICKEN.get(), servings), rice, Broth.EITHER,
                List.of(chicken, tomato)));
        return list;
    }

    private static ItemStack result(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static ItemStack[] grain(Item item) {
        return new ItemStack[]{new ItemStack(item, KeskesBlockEntity.MAX_GRAIN_PORTIONS)};
    }

    private static ItemStack[] withCount(ItemStack[] stacks) {
        return Arrays.stream(stacks).map(s -> s.copyWithCount(KeskesBlockEntity.MAX_GRAIN_PORTIONS))
                .toArray(ItemStack[]::new);
    }

    private static ItemStack[] tag(TagKey<Item> tag) {
        return Ingredient.of(tag).getItems();
    }

    private static ItemStack[] items(Item... items) {
        return Arrays.stream(items).map(ItemStack::new).toArray(ItemStack[]::new);
    }

    private static ItemStack[] concat(ItemStack[]... groups) {
        ItemStack[] all = Arrays.stream(groups).flatMap(Stream::of).toArray(ItemStack[]::new);
        return all.length == 0 ? new ItemStack[]{new ItemStack(Items.BARRIER)} : all;
    }
}
