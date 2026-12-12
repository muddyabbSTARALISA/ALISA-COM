package com.alisa.companion.menu;

import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.registry.ModMenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class AlisaInventoryMenu extends AbstractContainerMenu {
    private final Container alisaInventory;
    private final AlisaEntity alisa;
    private final Player player;
    private final CraftingContainer craftSlots = new net.minecraft.world.inventory.TransientCraftingContainer(this, 2, 2);
    private final ResultContainer resultSlots = new ResultContainer();
    private final DataSlot selectedHotbarSlot = DataSlot.standalone();

    public AlisaInventoryMenu(int id, Inventory playerInventory, FriendlyByteBuf buffer) {
        this(id, playerInventory, findAlisa(playerInventory, buffer.readVarInt()));
    }

    private static AlisaEntity findAlisa(Inventory inventory, int entityId) {
        if (inventory.player.level().getEntity(entityId) instanceof AlisaEntity alisa) return alisa;
        return null;
    }

    public AlisaInventoryMenu(int id, Inventory playerInventory, AlisaEntity alisa) {
        super(ModMenuTypes.ALISA_INVENTORY.get(), id);
        this.alisa = alisa;
        this.player = playerInventory.player;
        this.alisaInventory = alisa == null ? new SimpleContainer(41) : alisa.getCompanionInventory();
        this.alisaInventory.startOpen(playerInventory.player);
        this.addDataSlot(selectedHotbarSlot);
        if (alisa != null) selectedHotbarSlot.set(alisa.getSelectedHotbarSlot());

        // Алиса: 27 основных ячеек и 9 ячеек быстрого доступа (4 ряда).
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(alisaInventory, column + row * 9,
                    27 + column * 18, 84 + row * 18));
            }
        }

        // Четыре слота брони и отдельный слот второй руки.
        for (int slot = 0; slot < 4; slot++) {
            final int equipmentIndex = slot;
            this.addSlot(new Slot(alisaInventory, 36 + slot, 7, 8 + slot * 18) {
                @Override public boolean mayPlace(ItemStack stack) {
                    if (!(stack.getItem() instanceof ArmorItem armor)) return false;
                    return switch (equipmentIndex) {
                        case 0 -> armor.getType() == ArmorItem.Type.HELMET;
                        case 1 -> armor.getType() == ArmorItem.Type.CHESTPLATE;
                        case 2 -> armor.getType() == ArmorItem.Type.LEGGINGS;
                        case 3 -> armor.getType() == ArmorItem.Type.BOOTS;
                        default -> false;
                    };
                }
            });
        }
        this.addSlot(new Slot(alisaInventory, 40, 126, 63));

        // Крафт 2x2 и результат.
        this.addSlot(new ResultSlot(playerInventory.player, craftSlots, resultSlots, 0, 203, 28));
        for (int row = 0; row < 2; row++) {
            for (int column = 0; column < 2; column++) {
                this.addSlot(new Slot(craftSlots, column + row * 2,
                    147 + column * 18, 19 + row * 18));
            }
        }

        // Инвентарь игрока: 27 основных ячеек и 9 ячеек быстрого доступа.
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                    27 + column * 18, 174 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column,
                27 + column * 18, 228));
        }
    }

    public AlisaEntity getAlisa() { return alisa; }
    public int getSelectedHotbarSlot() { return selectedHotbarSlot.get(); }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == craftSlots) {
            CraftingGridAccess.update(this, player.level(), player, craftSlots, resultSlots);
        }
    }

    private static final class CraftingGridAccess extends CraftingMenu {
        private CraftingGridAccess(Inventory inventory) {
            super(0, inventory);
        }

        private static void update(AbstractContainerMenu menu, Level level, Player player,
                                   CraftingContainer craftSlots, ResultContainer resultSlots) {
            slotChangedCraftingGrid(menu, level, player, craftSlots, resultSlots);
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        super.clicked(slotId, button, clickType, player);
        if (slotId >= 0 && slotId < 36 && slotId >= 27
            && alisa != null && clickType == ClickType.PICKUP) {
            alisa.setSelectedHotbarSlot(slotId - 27);
            selectedHotbarSlot.set(slotId - 27);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide) return true;
        return alisa != null && alisa.isAlive() && alisa.isOwnedBy(player)
            && player.distanceToSqr(alisa) <= 64.0D;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        alisaInventory.stopOpen(player);
        if (!player.level().isClientSide) {
            clearContainer(player, craftSlots);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot source = slots.get(index);
        if (source == null || !source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;

        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        boolean moved = false;

        // Результат крафта и сетка крафта отправляются в инвентарь игрока.
        if (index == 41) {
            moved = moveItemStackTo(stack, 46, 82, true);
        } else if (index >= 42 && index <= 45) {
            moved = moveItemStackTo(stack, 46, 82, true);
        } else if (index <= 40) {
            moved = moveItemStackTo(stack, 46, 82, true);
        } else {
            // Сначала подходящий слот брони.
            if (stack.getItem() instanceof ArmorItem armor) {
                int armorSlot = switch (armor.getType()) {
                    case HELMET -> 36;
                    case CHESTPLATE -> 37;
                    case LEGGINGS -> 38;
                    case BOOTS -> 39;
                };
                if (!slots.get(armorSlot).hasItem() && slots.get(armorSlot).mayPlace(stack)) {
                    moved = moveItemStackTo(stack, armorSlot, armorSlot + 1, false);
                }
            }
            if (!moved) moved = moveItemStackTo(stack, 27, 36, false);
            if (!moved) moved = moveItemStackTo(stack, 0, 27, false);
        }

        if (!moved) return ItemStack.EMPTY;
        if (index == 41) source.onTake(player, stack);
        if (stack.isEmpty()) source.set(ItemStack.EMPTY);
        else source.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        if (index != 41) source.onTake(player, stack);
        return original;
    }
}

