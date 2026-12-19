package com.alisa.companion.menu;

import com.alisa.companion.item.BouquetData;
import com.alisa.companion.registry.ModItems;
import com.alisa.companion.registry.ModMenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class BouquetMinigameMenu extends AbstractContainerMenu {
    private final List<ItemStack> originalFlowers = new ArrayList<>();
    private final DataSlot placedMask = DataSlot.standalone();
    private final DataSlot phase = DataSlot.standalone();
    private boolean completed;
    private boolean returnedIngredients;

    public BouquetMinigameMenu(int containerId, Inventory inventory, List<ItemStack> flowers) {
        super(ModMenuTypes.BOUQUET_MINIGAME.get(), containerId);
        for (int i = 0; i < 8; i++) {
            ItemStack flower = i < flowers.size() ? flowers.get(i).copy() : ItemStack.EMPTY;
            if (!flower.isEmpty()) {
                flower.setCount(1);
                originalFlowers.add(flower);
            }
        }
        addDataSlot(placedMask);
        addDataSlot(phase);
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

    public ItemStack getFlower(int index) {
        return index >= 0 && index < originalFlowers.size()
            ? originalFlowers.get(index) : ItemStack.EMPTY;
    }

    public boolean isFlowerPlaced(int index) {
        return index >= 0 && index < 8 && (placedMask.get() & (1 << index)) != 0;
    }

    public int getPlacedFlowers() {
        return Integer.bitCount(placedMask.get());
    }

    public boolean isThreadPhase() {
        return phase.get() == 1;
    }

    public void placeFlower(int index, Player player) {
        if (player.level().isClientSide || player.containerMenu != this
            || phase.get() != 0 || index < 0 || index >= originalFlowers.size()
            || isFlowerPlaced(index)) return;

        placedMask.set(placedMask.get() | (1 << index));
        if (getPlacedFlowers() >= 8) phase.set(1);
        broadcastChanges();
    }

    public void finishWithThread(Player player) {
        if (completed || phase.get() != 1 || getPlacedFlowers() < 8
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
