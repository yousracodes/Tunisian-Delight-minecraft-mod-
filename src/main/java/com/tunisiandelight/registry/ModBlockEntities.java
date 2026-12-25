package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.blockentity.DryingRackBlockEntity;
import com.tunisiandelight.blockentity.KanounBlockEntity;
import com.tunisiandelight.blockentity.KeskesBlockEntity;
import com.tunisiandelight.blockentity.MortarBlockEntity;
import com.tunisiandelight.blockentity.MalsoukaSkilletBlockEntity;
import com.tunisiandelight.blockentity.OiledSkilletBlockEntity;
import com.tunisiandelight.blockentity.OlivePressBlockEntity;
import com.tunisiandelight.blockentity.PlatedFoodBlockEntity;
import com.tunisiandelight.blockentity.SemolinaSieveBlockEntity;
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

    public static final RegistryObject<BlockEntityType<KeskesBlockEntity>> KESKES =
            BLOCK_ENTITIES.register("keskes",
                    () -> BlockEntityType.Builder.of(KeskesBlockEntity::new, ModBlocks.KESKES.get()).build(null));

    public static final RegistryObject<BlockEntityType<PlatedFoodBlockEntity>> PLATED_FOOD =
            BLOCK_ENTITIES.register("plated_food",
                    () -> BlockEntityType.Builder.of(PlatedFoodBlockEntity::new, ModBlocks.PLATED_FOOD.get()).build(null));

    public static final RegistryObject<BlockEntityType<OiledSkilletBlockEntity>> OILED_SKILLET =
            BLOCK_ENTITIES.register("oiled_skillet",
                    () -> BlockEntityType.Builder.of(OiledSkilletBlockEntity::new, ModBlocks.OILED_SKILLET.get()).build(null));

    public static final RegistryObject<BlockEntityType<MalsoukaSkilletBlockEntity>> MALSOUKA_SKILLET =
            BLOCK_ENTITIES.register("malsouka_skillet",
                    () -> BlockEntityType.Builder.of(MalsoukaSkilletBlockEntity::new, ModBlocks.MALSOUKA_SKILLET.get()).build(null));

    public static final RegistryObject<BlockEntityType<KanounBlockEntity>> KANOUN =
            BLOCK_ENTITIES.register("kanoun",
                    () -> BlockEntityType.Builder.of(KanounBlockEntity::new, ModBlocks.KANOUN.get()).build(null));

    public static final RegistryObject<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK =
            BLOCK_ENTITIES.register("drying_rack",
                    () -> BlockEntityType.Builder.of(DryingRackBlockEntity::new, ModBlocks.DRYING_RACK.get()).build(null));

    public static final RegistryObject<BlockEntityType<MortarBlockEntity>> MORTAR =
            BLOCK_ENTITIES.register("harissa_mortar",
                    () -> BlockEntityType.Builder.of(MortarBlockEntity::new, ModBlocks.HARISSA_MORTAR.get()).build(null));

    public static final RegistryObject<BlockEntityType<SemolinaSieveBlockEntity>> SEMOLINA_SIEVE =
            BLOCK_ENTITIES.register("semolina_sieve",
                    () -> BlockEntityType.Builder.of(SemolinaSieveBlockEntity::new, ModBlocks.SEMOLINA_SIEVE.get()).build(null));

    public static final RegistryObject<BlockEntityType<OlivePressBlockEntity>> OLIVE_PRESS =
            BLOCK_ENTITIES.register("olive_press",
                    () -> BlockEntityType.Builder.of(OlivePressBlockEntity::new, ModBlocks.OLIVE_PRESS.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
