package com.alisa.companion.menu;

import com.alisa.companion.item.BouquetData;
import com.alisa.companion.registry.ModItems;
import com.alisa.companion.registry.ModMenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class BouquetMinigameMenu extends AbstractContainerMenu {
    private final List<ItemStack> originalFlowers = new ArrayList<>();
    private final DataSlot placedFlowers = DataSlot.standalone();
    private final DataSlot phase = DataSlot.standalone();
    private boolean handlingCenter;
    private boolean completed;
    private boolean returnedIngredients;

    private final SimpleContainer flowerContainer = new SimpleContainer(9) {
        @Override
        public void setChanged() {
            if (!handlingCenter) {
                ItemStack center = getItem(8);
                if (!center.isEmpty()) {
                    handlingCenter = true;
                    removeItemNoUpdate(8);
                    placedFlowers.set(Math.min(8, placedFlowers.get() + 1));
                    if (placedFlowers.get() >= 8) phase.set(1);
                    handlingCenter = false;
                }
            }
            super.setChanged();
        }
    };

    public BouquetMinigameMenu(int containerId, Inventory inventory, List<ItemStack> flowers) {
        super(ModMenuTypes.BOUQUET_MINIGAME.get(), containerId);
        for (int i = 0; i < 8; i++) {
            ItemStack flower = i < flowers.size() ? flowers.get(i).copy() : ItemStack.EMPTY;
            if (!flower.isEmpty()) {
                flower.setCount(1);
                originalFlowers.add(flower.copy());
            }
        }

        int[][] positions = {
            {18, 18}, {108, 8}, {202, 18}, {10, 70},
            {210, 70}, {18, 126}, {108, 138}, {202, 126}
        };
        for (int i = 0; i < 8; i++) {
            addSlot(new Slot(flowerContainer, i, positions[i][0], positions[i][1]) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.is(com.alisa.companion.item.BouquetPaperItem.FLOWERS); }
                @Override public int getMaxStackSize() { return 1; }
                @Override public int getMaxStackSize(ItemStack stack) { return 1; }
            });
        }
        addSlot(new Slot(flowerContainer, 8, 112, 78) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(com.alisa.companion.item.BouquetPaperItem.FLOWERS); }
            @Override public boolean mayPickup(Player player) { return false; }
            @Override public int getMaxStackSize() { return 1; }
            @Override public int getMaxStackSize(ItemStack stack) { return 1; }
        });

        addDataSlot(placedFlowers);
        addDataSlot(phase);

        for (int i = 0; i < originalFlowers.size() && i < 8; i++) {
            flowerContainer.setItem(i, originalFlowers.get(i).copy());
        }
    }

    public BouquetMinigameMenu(int containerId, Inventory inventory, FriendlyByteBuf buffer) {
        this(containerId, inventory, readFlowers(buffer));
    }

    private static List<ItemStack> readFlowers(FriendlyByteBuf buffer) {
        List<ItemStack> flowers = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ItemStack stack = buffer.readItem();
            if (!stack.isEmpty()) flowers.add(stack);
        }
        return flowers;
    }

    public int getPlacedFlowers() { return placedFlowers.get(); }
    public boolean isThreadPhase() { return phase.get() == 1; }

    public void finishWithThread(Player player) {
        if (completed || phase.get() != 1 || placedFlowers.get() < 8
            || player.containerMenu != this || player.level().isClientSide) return;
        completed = true;
        player.getInventory().placeItemBackInInventory(BouquetData.createFinished(originalFlowers));
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
            "Букет готов! Ты завязал его нитью."), true);
        player.closeContainer();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide && !completed && !returnedIngredients) {
            returnedIngredients = true;
            player.getInventory().placeItemBackInInventory(BouquetData.createUnfinished(originalFlowers));
            player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.BEAUTIFUL_PAPER.get()));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
