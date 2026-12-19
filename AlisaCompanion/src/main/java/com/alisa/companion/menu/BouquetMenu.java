package com.alisa.companion.menu;

import com.alisa.companion.registry.ModItems;
import com.alisa.companion.registry.ModMenuTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class BouquetMenu extends AbstractContainerMenu {
    public static final TagKey<Item> FLOWERS =
        TagKey.create(Registries.ITEM, new ResourceLocation("alisacompanion", "flowers"));
    public static final TagKey<Item> CARPETS =
        TagKey.create(Registries.ITEM, new ResourceLocation("alisacompanion", "carpets"));

    private boolean updatingResult;
    private final SimpleContainer craftContainer = new SimpleContainer(10) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (!updatingResult) updateResult();
        }
    };

    public BouquetMenu(int containerId, Inventory inventory) {
        super(ModMenuTypes.BOUQUET.get(), containerId);

        int[][] flowerPositions = {
            {59, 20}, {106, 20}, {153, 20},
            {59, 66},             {153, 66},
            {59, 112}, {106, 112}, {153, 112}
        };

        for (int i = 0; i < 8; i++) {
            int x = flowerPositions[i][0];
            int y = flowerPositions[i][1];
            addSlot(new Slot(craftContainer, i, x, y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.is(FLOWERS);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public int getMaxStackSize(ItemStack stack) {
                    return 1;
                }
            });
        }

        // Carpet in the center. Flower drops onto this area are routed
        // to the next empty flower position by BouquetScreen.
        addSlot(new Slot(craftContainer, 8, 106, 57) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(CARPETS);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }
        });

        addSlot(new Slot(craftContainer, 9, 193, 57) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                super.onTake(player, stack);
                for (int i = 0; i < 8; i++) craftContainer.removeItem(i, 1);
                craftContainer.removeItem(8, 1);
                updateResult();
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9,
                    34 + column * 18, 140 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 34 + column * 18, 198));
        }
    }

    public BouquetMenu(int containerId, Inventory inventory, FriendlyByteBuf buffer) {
        this(containerId, inventory);
    }

    private void updateResult() {
        if (updatingResult) return;

        boolean complete = !craftContainer.getItem(8).isEmpty()
            && craftContainer.getItem(8).is(CARPETS);
        for (int i = 0; i < 8 && complete; i++) {
            ItemStack flower = craftContainer.getItem(i);
            complete = !flower.isEmpty() && flower.is(FLOWERS);
        }

        updatingResult = true;
        craftContainer.setItem(9, complete
            ? new ItemStack(ModItems.FLOWER_BOUQUET.get())
            : ItemStack.EMPTY);
        updatingResult = false;
    }

    public int getFirstEmptyFlowerSlot() {
        for (int i = 0; i < 8; i++) {
            if (craftContainer.getItem(i).isEmpty()) return i;
        }
        return -1;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) {
            for (int i = 0; i < 9; i++) {
                ItemStack ingredient = craftContainer.removeItemNoUpdate(i);
                if (!ingredient.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(ingredient);
                }
            }
            // The result is only a preview until the player takes it.
            craftContainer.removeItemNoUpdate(9);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
