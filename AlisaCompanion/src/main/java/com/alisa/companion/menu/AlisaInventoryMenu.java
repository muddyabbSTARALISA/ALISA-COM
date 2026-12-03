package com.alisa.companion.menu;

import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.registry.ModMenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class AlisaInventoryMenu extends AbstractContainerMenu {
    private final Container alisaInventory;
    private final Container alisaEquipment;
    private final AlisaEntity alisa;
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
        this.alisaInventory = alisa == null ? new SimpleContainer(36) : alisa.getCompanionInventory();
        this.alisaEquipment = alisa == null ? new SimpleContainer(5) : alisa.getCompanionEquipment();
        this.alisaInventory.startOpen(playerInventory.player);
        this.alisaEquipment.startOpen(playerInventory.player);
        this.addDataSlot(selectedHotbarSlot);
        if (alisa != null) selectedHotbarSlot.set(alisa.getSelectedHotbarSlot());

        // 27 ячеек основного инвентаря Алисы.
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(alisaInventory, column + row * 9,
                    91 + column * 18, 31 + row * 18));
            }
        }
        // 9 ячеек хотбара Алисы.
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(alisaInventory, 27 + column,
                91 + column * 18, 91));
        }

        // Экипировка Алисы: шлем, нагрудник, поножи, ботинки и вторая рука.
        for (int slot=0; slot<5; slot++) {
            final int equipmentIndex=slot;
            this.addSlot(new Slot(alisaEquipment,slot,31,31+slot*18) {
                @Override public boolean mayPlace(ItemStack stack) {
                    if(equipmentIndex==4)return true;
                    if(!(stack.getItem() instanceof net.minecraft.world.item.ArmorItem armor))return false;
                    return switch(equipmentIndex) {
                        case 0 -> armor.getType()==net.minecraft.world.item.ArmorItem.Type.HELMET;
                        case 1 -> armor.getType()==net.minecraft.world.item.ArmorItem.Type.CHESTPLATE;
                        case 2 -> armor.getType()==net.minecraft.world.item.ArmorItem.Type.LEGGINGS;
                        case 3 -> armor.getType()==net.minecraft.world.item.ArmorItem.Type.BOOTS;
                        default -> false;
                    };
                }
            });
        }

        // Инвентарь игрока: основной инвентарь и хотбар.
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                    91 + column * 18, 139 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column,
                91 + column * 18, 197));
        }
    }

    public AlisaEntity getAlisa() { return alisa; }

    public int getSelectedHotbarSlot() { return selectedHotbarSlot.get(); }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        super.clicked(slotId, button, clickType, player);
        if (slotId >= 27 && slotId < 36 && alisa != null
            && clickType == ClickType.PICKUP) {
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
        alisaEquipment.stopOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;

        Slot source = this.slots.get(index);
        if (source == null || !source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;

        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        ItemStack[] hotbarBefore = new ItemStack[9];
        if (index >= 41) {
            for (int i = 0; i < 9; i++) hotbarBefore[i] = alisaInventory.getItem(27 + i).copy();
        }
        boolean moved = false;

        // Инвентарь Алисы и экипировка -> инвентарь игрока.
        if (index < 41) {
            // Сначала хотбар игрока, затем основной инвентарь.
            moved = this.moveItemStackTo(stack, 68, 77, true);
            if (!moved) moved = this.moveItemStackTo(stack, 41, 68, true);
        } else {
            // При Shift-клике броня сначала пытается попасть в подходящий слот экипировки.
            if (stack.getItem() instanceof net.minecraft.world.item.ArmorItem armor) {
                int equipmentSlot = switch (armor.getType()) {
                    case HELMET -> 36;
                    case CHESTPLATE -> 37;
                    case LEGGINGS -> 38;
                    case BOOTS -> 39;
                };
                if (!this.slots.get(equipmentSlot).hasItem()
                    && this.slots.get(equipmentSlot).mayPlace(stack)) {
                    moved = this.moveItemStackTo(stack, equipmentSlot, equipmentSlot + 1, false);
                }
            }

            // Остальные предметы идут сначала в хотбар Алисы, затем в основной инвентарь.
            if (!moved) moved = this.moveItemStackTo(stack, 27, 36, false);
            if (!moved) moved = this.moveItemStackTo(stack, 0, 27, false);
        }

        if (!moved) return ItemStack.EMPTY;

        // If a player item entered Alice's hotbar, make that destination slot active.
        // A shift-click that removes an item from Alice's hotbar must not select the now-empty slot.
        if (index >= 41 && alisa != null) {
            for (int i = 0; i < 9; i++) {
                if (!ItemStack.matches(hotbarBefore[i], alisaInventory.getItem(27 + i))) {
                    alisa.setSelectedHotbarSlot(i);
                    selectedHotbarSlot.set(i);
                    break;
                }
            }
        }

        if (stack.isEmpty()) source.set(ItemStack.EMPTY);
        else source.setChanged();

        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        source.onTake(player, stack);
        return original;
    }
}
