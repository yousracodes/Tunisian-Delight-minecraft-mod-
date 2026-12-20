package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.PlatedDish;
import com.tunisiandelight.block.PlatedFoodBlock;
import com.tunisiandelight.blockentity.PlatedFoodBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, TunisianDelight.MOD_ID);

    // Block items (Stations)
    public static final RegistryObject<Item> TABOUNA_OVEN = ITEMS.register("tabouna_oven",
            () -> new BlockItem(ModBlocks.TABOUNA_OVEN.get(), new Item.Properties()));

    public static final RegistryObject<Item> KESKES = ITEMS.register("keskes",
            () -> new BlockItem(ModBlocks.KESKES.get(), new Item.Properties()));

    public static final RegistryObject<Item> KANOUN = ITEMS.register("kanoun",
            () -> new BlockItem(ModBlocks.KANOUN.get(), new Item.Properties()));

    // Kitchen tools
    public static final RegistryObject<Item> WOODEN_SPOON = ITEMS.register("wooden_spoon",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> BREAD_PADDLE = ITEMS.register("bread_paddle",
            () -> new Item(new Item.Properties().stacksTo(1)));

    // Ingredients & Raw intermediates
    public static final RegistryObject<Item> OLIVE_OIL = ITEMS.register("olive_oil",
            () -> new BlockItem(ModBlocks.OLIVE_OIL.get(),
                    new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));

    public static final RegistryObject<Item> RAW_COUSCOUS = ITEMS.register("raw_couscous",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> MALSOUKA = ITEMS.register("malsouka",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_MAKROUDH = ITEMS.register("raw_makroudh",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_YOYO = ITEMS.register("raw_yoyo",
            () -> new Item(new Item.Properties()));

    // Placeable 4-Serving Feast: Tunisian Tajine (right-click any surface to place!)
    public static final RegistryObject<Item> TUNISIAN_TAJINE = ITEMS.register("tunisian_tajine",
            () -> new BlockItem(ModBlocks.TUNISIAN_TAJINE.get(), new Item.Properties().stacksTo(1)));

    // Bread & Street Food (Shift + Right-click any surface to serve on a 3D Tunisian ceramic plate!)
    public static final RegistryObject<Item> KHOBZ_TABOUNA = ITEMS.register("khobz_tabouna",
            () -> plateableFood(6, 0.65F, false, false));

    public static final RegistryObject<Item> MLAWI = ITEMS.register("mlawi",
            () -> plateableFood(6, 0.6F, false, false));

    public static final RegistryObject<Item> EGG_BRIK = ITEMS.register("egg_brik",
            () -> plateableFood(8, 0.7F, false, false));

    public static final RegistryObject<Item> TUNISIAN_TAJINE_SLICE = ITEMS.register("tunisian_tajine_slice",
            () -> plateableFood(4, 0.6F, false, false));

    // Couscous & Bowl Dishes (Shift + Right-click to place 3D plated dish; eating returns a bowl)
    public static final RegistryObject<Item> LAMB_COUSCOUS = ITEMS.register("lamb_couscous",
            () -> plateableFood(13, 0.8F, true, false));

    public static final RegistryObject<Item> CHICKEN_COUSCOUS = ITEMS.register("chicken_couscous",
            () -> plateableFood(12, 0.75F, true, false));

    public static final RegistryObject<Item> FISH_COUSCOUS = ITEMS.register("fish_couscous",
            () -> plateableFood(12, 0.75F, true, false));

    public static final RegistryObject<Item> VEGETABLE_COUSCOUS = ITEMS.register("vegetable_couscous",
            () -> plateableFood(10, 0.7F, true, false));

    public static final RegistryObject<Item> MLOUKHIA = ITEMS.register("mloukhia",
            () -> plateableFood(12, 0.8F, true, false));

    public static final RegistryObject<Item> OMMEK_HOURIA = ITEMS.register("ommek_houria",
            () -> plateableFood(6, 0.65F, true, false));

    public static final RegistryObject<Item> SLATA_MECHOUIA = ITEMS.register("slata_mechouia",
            () -> plateableFood(7, 0.65F, true, false));

    // Sweets (Shift + Right-click to serve on a plate)
    public static final RegistryObject<Item> MAKROUDH = ITEMS.register("makroudh",
            () -> plateableFood(5, 0.45F, false, true));

    public static final RegistryObject<Item> YOYO = ITEMS.register("yoyo",
            () -> plateableFood(4, 0.4F, false, true));

    private static Item plateableFood(int nutrition, float saturation, boolean returnsBowl, boolean fast) {
        FoodProperties.Builder foodBuilder = new FoodProperties.Builder()
                .nutrition(nutrition)
                .saturationMod(saturation);
        if (fast) {
            foodBuilder.fast();
        }
        Item.Properties props = new Item.Properties().food(foodBuilder.build());
        if (returnsBowl) {
            props.stacksTo(16).craftRemainder(Items.BOWL);
        }

        return new Item(props) {
            @Override
            public InteractionResult useOn(UseOnContext context) {
                Player player = context.getPlayer();
                PlatedDish dish = PlatedDish.fromItem(this).orElse(null);
                if (player != null && player.isShiftKeyDown() && dish != null) {
                    Level level = context.getLevel();
                    BlockPos placePos = context.getClickedPos().relative(context.getClickedFace());
                    if (context.getClickedFace() == Direction.UP
                            && level.getBlockState(placePos).canBeReplaced()
                            && level.getBlockState(placePos.below()).isFaceSturdy(level, placePos.below(), Direction.UP)) {
                        if (!level.isClientSide) {
                            BlockState plateState = ModBlocks.PLATED_FOOD.get().defaultBlockState()
                                    .setValue(PlatedFoodBlock.FACING, player.getDirection().getOpposite())
                                    .setValue(PlatedFoodBlock.DISH, dish);
                            level.setBlock(placePos, plateState, Block.UPDATE_ALL);
                            if (level.getBlockEntity(placePos) instanceof PlatedFoodBlockEntity plated) {
                                plated.setFoodItem(context.getItemInHand());
                            }
                            if (!player.getAbilities().instabuild) {
                                context.getItemInHand().shrink(1);
                            }
                            level.playSound(null, placePos, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.85F, 1.15F);
                        }
                        return InteractionResult.sidedSuccess(level.isClientSide);
                    }
                }
                return super.useOn(context);
            }

            @Override
            public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
                ItemStack result = super.finishUsingItem(stack, level, entity);
                if (returnsBowl && entity instanceof Player player && !player.getAbilities().instabuild) {
                    if (result.isEmpty()) {
                        return new ItemStack(Items.BOWL);
                    }
                    player.getInventory().add(new ItemStack(Items.BOWL));
                }
                return result;
            }
        };
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
