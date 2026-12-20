package com.tunisiandelight.menu;

import com.tunisiandelight.blockentity.KanounBlockEntity;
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
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

public class KanounMenu extends AbstractContainerMenu {
    // Slot positions (top-left of the 16x16 item area) — must match textures/gui/container/kanoun.png
    public static final int GRILL_X = 53;
    public static final int GRILL_Y = 20;
    public static final int FUEL_X = 80;
    public static final int FUEL_Y = 58;

    private static final int KANOUN_SLOTS = KanounBlockEntity.SLOT_COUNT;
    private static final int INV_START = KANOUN_SLOTS;
    private static final int HOTBAR_START = INV_START + 27;
    private static final int INV_END = HOTBAR_START + 9;

    private final KanounBlockEntity kanoun;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    /** Client constructor (opened via NetworkHooks with the block position). */
    public KanounMenu(int id, Inventory playerInventory, FriendlyByteBuf buf) {
        this(id, playerInventory,
                (KanounBlockEntity) playerInventory.player.level().getBlockEntity(buf.readBlockPos()),
                new SimpleContainerData(KanounBlockEntity.DATA_COUNT));
    }

    public KanounMenu(int id, Inventory playerInventory, KanounBlockEntity kanoun, ContainerData data) {
        super(ModMenuTypes.KANOUN.get(), id);
        checkContainerDataCount(data, KanounBlockEntity.DATA_COUNT);
        this.kanoun = kanoun;
        this.data = data;
        this.access = ContainerLevelAccess.create(kanoun.getLevel(), kanoun.getBlockPos());

        IItemHandler handler = kanoun.getInventory();
        for (int i = 0; i < KanounBlockEntity.GRILL_SLOTS; i++) {
            addSlot(new SlotItemHandler(handler, i, GRILL_X + i * 18, GRILL_Y));
        }
        addSlot(new SlotItemHandler(handler, KanounBlockEntity.FUEL_SLOT, FUEL_X, FUEL_Y));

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

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < KANOUN_SLOTS) {
            if (!moveItemStackTo(stack, INV_START, INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (KanounBlockEntity.isFuel(stack)) {
            if (!moveItemStackTo(stack, KanounBlockEntity.FUEL_SLOT, KanounBlockEntity.FUEL_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (kanoun.canGrill(stack)) {
            if (!moveItemStackTo(stack, 0, KanounBlockEntity.GRILL_SLOTS, false)) {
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
        return stillValid(access, player, ModBlocks.KANOUN.get());
    }

    public boolean isLit() {
        return data.get(KanounBlockEntity.DATA_LIT) != 0;
    }

    /** Remaining coal burn, scaled to 0..pixels. */
    public int getBurnScaled(int pixels) {
        int total = data.get(KanounBlockEntity.DATA_BURN_TOTAL);
        if (total <= 0) {
            return 0;
        }
        return data.get(KanounBlockEntity.DATA_BURN_TIME) * pixels / total;
    }

    /** Cooking progress of a grill slot, scaled to 0..pixels. */
    public int getCookScaled(int slot, int pixels) {
        int progress = data.get(KanounBlockEntity.DATA_PROGRESS_START + slot);
        int total = data.get(KanounBlockEntity.DATA_TOTAL_START + slot);
        if (total <= 0 || progress <= 0) {
            return 0;
        }
        return Math.min(pixels, progress * pixels / total);
    }
}
