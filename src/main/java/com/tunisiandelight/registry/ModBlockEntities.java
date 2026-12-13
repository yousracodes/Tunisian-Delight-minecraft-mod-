package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.blockentity.KeskesBlockEntity;
import com.tunisiandelight.blockentity.KeskesPotBlockEntity;
import com.tunisiandelight.blockentity.PlatedFoodBlockEntity;
import com.tunisiandelight.blockentity.TabounaOvenBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, TunisianDelight.MOD_ID);

    public static final RegistryObject<BlockEntityType<TabounaOvenBlockEntity>> TABOUNA_OVEN =
            BLOCK_ENTITIES.register("tabouna_oven",
                    () -> BlockEntityType.Builder.of(TabounaOvenBlockEntity::new, ModBlocks.TABOUNA_OVEN.get()).build(null));

    public static final RegistryObject<BlockEntityType<KeskesPotBlockEntity>> KESKES_POT =
            BLOCK_ENTITIES.register("keskes_pot",
                    () -> BlockEntityType.Builder.of(KeskesPotBlockEntity::new, ModBlocks.KESKES_POT.get()).build(null));

    public static final RegistryObject<BlockEntityType<KeskesBlockEntity>> KESKES =
            BLOCK_ENTITIES.register("keskes",
                    () -> BlockEntityType.Builder.of(KeskesBlockEntity::new, ModBlocks.KESKES.get()).build(null));

    public static final RegistryObject<BlockEntityType<PlatedFoodBlockEntity>> PLATED_FOOD =
            BLOCK_ENTITIES.register("plated_food",
                    () -> BlockEntityType.Builder.of(PlatedFoodBlockEntity::new, ModBlocks.PLATED_FOOD.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
