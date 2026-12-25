package com.tunisiandelight.block;

import com.tunisiandelight.registry.ModItems;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

import java.util.Optional;

/**
 * Which dish sits on a placed plate. Each value has its own food model
 * (models/block/plated/&lt;name&gt;.json) drawn on top of the shared plate,
 * except bowl dishes, whose model is the whole bowl.
 */
public enum PlatedDish implements StringRepresentable {
    KHOBZ_TABOUNA("khobz_tabouna", ModItems.KHOBZ_TABOUNA),
    HARISSA_BREAD("harissa_bread", ModItems.HARISSA_BREAD),
    MLAWI("mlawi", ModItems.MLAWI),
    EGG_BRIK("egg_brik", ModItems.EGG_BRIK),
    TUNISIAN_TAJINE_SLICE("tunisian_tajine_slice", ModItems.TUNISIAN_TAJINE_SLICE),
    FRICASSE("fricasse", ModItems.FRICASSE),
    LAMB_COUSCOUS("lamb_couscous", ModItems.LAMB_COUSCOUS),
    CHICKEN_COUSCOUS("chicken_couscous", ModItems.CHICKEN_COUSCOUS),
    FISH_COUSCOUS("fish_couscous", ModItems.FISH_COUSCOUS),
    VEGETABLE_COUSCOUS("vegetable_couscous", ModItems.VEGETABLE_COUSCOUS),
    MLOUKHIA("mloukhia", ModItems.MLOUKHIA, true),
    OMMEK_HOURIA("ommek_houria", ModItems.OMMEK_HOURIA),
    SLATA_MECHOUIA("slata_mechouia", ModItems.SLATA_MECHOUIA),
    POTATO_SALAD("potato_salad", ModItems.POTATO_SALAD),
    RICE_SALAD("rice_salad", ModItems.RICE_SALAD),
    BLANKIT_SALAD_PIECE("blankit_salad_piece", ModItems.BLANKIT_SALAD_PIECE),
    LABLEBI("lablebi", ModItems.LABLEBI, true),
    ROUZ_JERBI("rouz_jerbi", ModItems.ROUZ_JERBI),
    ROUZ_JERBI_CHICKEN("rouz_jerbi_chicken", ModItems.ROUZ_JERBI_CHICKEN),
    CHICKEN_NWASSER("chicken_nwasser", ModItems.CHICKEN_NWASSER),
    MESFOUF("mesfouf", ModItems.MESFOUF, true),
    MHAMMES("mhammes", ModItems.MHAMMES, true),
    KEFTA("kefta", ModItems.KEFTA),
    MAKROUDH("makroudh", ModItems.MAKROUDH),
    YOYO("yoyo", ModItems.YOYO);

    private final String name;
    private final RegistryObject<Item> item;
    private final boolean servedInBowl;

    PlatedDish(String name, RegistryObject<Item> item) {
        this(name, item, false);
    }

    PlatedDish(String name, RegistryObject<Item> item, boolean servedInBowl) {
        this.name = name;
        this.item = item;
        this.servedInBowl = servedInBowl;
    }

    /**
     * True when the dish model is its own free-standing bowl, so the shared
     * plate tray is not drawn under it (see blockstates/plated_food.json).
     */
    public boolean isServedInBowl() {
        return servedInBowl;
    }

    public static Optional<PlatedDish> fromItem(Item item) {
        for (PlatedDish dish : values()) {
            if (dish.item.get() == item) {
                return Optional.of(dish);
            }
        }
        return Optional.empty();
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
