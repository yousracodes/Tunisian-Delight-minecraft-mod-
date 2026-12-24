package com.tunisiandelight.event;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.common.BasicItemListing;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TunisianDelight.MOD_ID)
public class CropEvents {

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() == VillagerProfession.FARMER) {
            // Novice farmer sells Tunisian seeds and buys harvested crops
            event.getTrades().get(1).add(new BasicItemListing(
                    1, new ItemStack(ModItems.MLOUKHIA_SEEDS.get(), 2), 12, 2, 0.05F));
            event.getTrades().get(1).add(new BasicItemListing(
                    1, new ItemStack(ModItems.PEPPER_SEEDS.get(), 2), 12, 2, 0.05F));
            event.getTrades().get(1).add(new BasicItemListing(
                    1, new ItemStack(ModItems.SORGHUM_SEEDS.get(), 2), 12, 2, 0.05F));
            event.getTrades().get(1).add(new BasicItemListing(
                    1, new ItemStack(ModItems.CHICKPEA.get(), 3), 12, 2, 0.05F));

            // Apprentice farmer buys harvested crops for emeralds
            event.getTrades().get(2).add((trader, rand) -> new MerchantOffer(
                    new ItemStack(ModItems.GREEN_PEPPER.get(), 18),
                    new ItemStack(Items.EMERALD, 1), 16, 5, 0.05F));
            event.getTrades().get(2).add((trader, rand) -> new MerchantOffer(
                    new ItemStack(ModItems.RED_PEPPER.get(), 16),
                    new ItemStack(Items.EMERALD, 1), 16, 5, 0.05F));
            event.getTrades().get(2).add((trader, rand) -> new MerchantOffer(
                    new ItemStack(ModItems.CHICKPEA.get(), 20),
                    new ItemStack(Items.EMERALD, 1), 16, 5, 0.05F));
            event.getTrades().get(2).add((trader, rand) -> new MerchantOffer(
                    new ItemStack(ModItems.OLIVE.get(), 16),
                    new ItemStack(Items.EMERALD, 1), 16, 5, 0.05F));
        }
    }

    @SubscribeEvent
    public static void onWandererTrades(WandererTradesEvent event) {
        event.getGenericTrades().add(new BasicItemListing(
                5, new ItemStack(ModItems.OLIVE_SAPLING.get(), 1), 8, 1, 0.05F));
        event.getGenericTrades().add(new BasicItemListing(
                2, new ItemStack(ModItems.ZGOUGOU_CONE.get(), 2), 8, 1, 0.05F));
        event.getGenericTrades().add(new BasicItemListing(
                1, new ItemStack(ModItems.DATE.get(), 4), 12, 1, 0.05F));
        event.getGenericTrades().add(new BasicItemListing(
                5, new ItemStack(ModItems.DATE_PALM_SAPLING.get(), 1), 8, 1, 0.05F));
        event.getGenericTrades().add(new BasicItemListing(
                1, new ItemStack(ModItems.MLOUKHIA_SEEDS.get(), 2), 12, 1, 0.05F));
        event.getGenericTrades().add(new BasicItemListing(
                1, new ItemStack(ModItems.PEPPER_SEEDS.get(), 2), 12, 1, 0.05F));
        event.getGenericTrades().add(new BasicItemListing(
                1, new ItemStack(ModItems.SORGHUM_SEEDS.get(), 2), 12, 1, 0.05F));
        event.getGenericTrades().add(new BasicItemListing(
                1, new ItemStack(ModItems.CHICKPEA.get(), 3), 12, 1, 0.05F));
    }
}
