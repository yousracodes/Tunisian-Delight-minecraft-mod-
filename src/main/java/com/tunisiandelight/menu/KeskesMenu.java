package com.tunisiandelight.menu;

import com.tunisiandelight.blockentity.KeskesBlockEntity;
import com.tunisiandelight.registry.ModBlocks;
import com.tunisiandelight.registry.ModMenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * Keskes screen: the upper basket (grain) on the right, the lower pot's six stew slots
 * on the left, and under them the liquid slot that pours water or tomato sauce into the pot.
 */
public class KeskesMenu extends AbstractContainerMenu {
    // Slot positions (top-left of the 16x16 item area) — must match textures/gui/container/keskes.png
    public static final int INGREDIENT_X = 30;
    public static final int INGREDIENT_Y = 16;
    public static final int LIQUID_X = 30;
    public static final int LIQUID_Y = 54;
    public static final int BASKET_X = 98;
    public static final int BASKET_Y = 25;
    public static final int MEAL_X = 146;
    public static final int MEAL_Y = 25;
    public static final int BOWL_X = 124;
    public static final int BOWL_Y = 54;
    public static final int OUTPUT_X = 146;
    public static final int OUTPUT_Y = 54;

    public static final int BUTTON_LID = 0;

    private static final int KESKES_SLOTS = KeskesBlockEntity.SLOT_COUNT;
    private static final int INV_START = KESKES_SLOTS;
    private static final int HOTBAR_START = INV_START + 27;
    private static final int INV_END = HOTBAR_START + 9;

    private final KeskesBlockEntity keskes;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    /** Client constructor (opened via NetworkHooks with the block position). */
    public KeskesMenu(int id, Inventory playerInventory, FriendlyByteBuf buf) {
        this(id, playerInventory,
                (KeskesBlockEntity) playerInventory.player.level().getBlockEntity(buf.readBlockPos()),
                new SimpleContainerData(KeskesBlockEntity.DATA_COUNT));
    }

    public KeskesMenu(int id, Inventory playerInventory, KeskesBlockEntity keskes, ContainerData data) {
        super(ModMenuTypes.KESKES.get(), id);
        checkContainerDataCount(data, KeskesBlockEntity.DATA_COUNT);
        this.keskes = keskes;
        this.data = data;
        this.access = ContainerLevelAccess.create(keskes.getLevel(), keskes.getBlockPos());

        IItemHandler handler = keskes.getInventory();
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new SlotItemHandler(handler, col + row * 3,
                        INGREDIENT_X + col * 18, INGREDIENT_Y + row * 18));
            }
        }
        addSlot(new SlotItemHandler(handler, KeskesBlockEntity.BASKET_SLOT, BASKET_X, BASKET_Y));
        addSlot(new SlotItemHandler(handler, KeskesBlockEntity.LIQUID_SLOT, LIQUID_X, LIQUID_Y));
        addSlot(new SlotItemHandler(handler, KeskesBlockEntity.BOWL_SLOT, BOWL_X, BOWL_Y));
        addSlot(new SlotItemHandler(handler, KeskesBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        // The finished meal waits here until bowls are put in the bowl slot (like the Cooking Pot)
        addSlot(new SlotItemHandler(handler, KeskesBlockEntity.MEAL_SLOT, MEAL_X, MEAL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        addDataSlots(data);
    }

    public KeskesBlockEntity getKeskes() {
        return keskes;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_LID) {
            keskes.toggleLid(player);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < KESKES_SLOTS) {
            if (!moveItemStackTo(stack, INV_START, INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(Items.BOWL)) {
            if (!moveItemStackTo(stack, KeskesBlockEntity.BOWL_SLOT, KeskesBlockEntity.BOWL_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (KeskesBlockEntity.isLiquidInput(stack)) {
            if (!moveItemStackTo(stack, KeskesBlockEntity.LIQUID_SLOT, KeskesBlockEntity.LIQUID_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (KeskesBlockEntity.isGrain(stack)) {
            if (!moveItemStackTo(stack, KeskesBlockEntity.BASKET_SLOT, KeskesBlockEntity.BASKET_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (KeskesBlockEntity.isStewIngredient(stack)) {
            if (!moveItemStackTo(stack, 0, KeskesBlockEntity.INGREDIENT_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < HOTBAR_START) {
            if (!moveItemStackTo(stack, HOTBAR_START, INV_END, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, INV_START, HOTBAR_START, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.KESKES.get());
    }

    public int getWaterLevel() {
        return data.get(KeskesBlockEntity.DATA_WATER);
    }

    public boolean hasSauce() {
        return data.get(KeskesBlockEntity.DATA_SAUCE) != 0;
    }

    public boolean isReceivingSteam() {
        return data.get(KeskesBlockEntity.DATA_STEAM) != 0;
    }

    public int getReadyServings() {
        return data.get(KeskesBlockEntity.DATA_SERVINGS);
    }

    public boolean isLidClosed() {
        return data.get(KeskesBlockEntity.DATA_LID) != 0;
    }

    /** Steaming progress scaled to 0..pixels. */
    public int getProgressScaled(int pixels) {
        int progress = data.get(KeskesBlockEntity.DATA_PROGRESS);
        return Math.min(pixels, progress * pixels / KeskesBlockEntity.STEAM_TIME_TICKS);
    }
}
