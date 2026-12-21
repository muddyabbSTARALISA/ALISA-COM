package com.alisa.companion.entity;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
/** Unified server-owned storage: main 0-26, hotbar 27-35, armor 36-39, offhand 40. */
public final class AlisaInventory implements Container {
 public static final int SIZE=41, OFFHAND_SLOT=40;
 private final NonNullList<ItemStack> items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
 private Runnable changeListener=()->{};
 public void setChangeListener(Runnable listener){changeListener=listener==null?()->{}:listener;}
 public ItemStack addItem(ItemStack offered) {
  if (offered.isEmpty()) return ItemStack.EMPTY;
  ItemStack remaining=offered.copy();
  for (int i=0;i<SIZE&&!remaining.isEmpty();i++) {
   ItemStack present=items.get(i);
   if (!present.isEmpty()&&ItemStack.isSameItemSameTags(present,remaining)) {
    int limit=Math.min(getMaxStackSize(),present.getMaxStackSize());
    int moved=Math.min(remaining.getCount(),Math.max(0,limit-present.getCount()));
    if(moved>0){present.grow(moved);remaining.shrink(moved);setChanged();}
   }
  }
  for (int i=0;i<SIZE&&!remaining.isEmpty();i++) {
   if(items.get(i).isEmpty()) {
    int moved=Math.min(remaining.getCount(),Math.min(getMaxStackSize(),remaining.getMaxStackSize()));
    ItemStack placed=remaining.copy();placed.setCount(moved);items.set(i,placed);remaining.shrink(moved);setChanged();
   }
  }
  return remaining;
 }
 @Override public int getContainerSize(){return SIZE;}
 @Override public boolean isEmpty(){for(ItemStack s:items)if(!s.isEmpty())return false;return true;}
 @Override public ItemStack getItem(int slot){return slot>=0&&slot<SIZE?items.get(slot):ItemStack.EMPTY;}
 @Override public ItemStack removeItem(int slot,int amount){if(slot<0||slot>=SIZE||amount<=0)return ItemStack.EMPTY;ItemStack r=net.minecraft.world.ContainerHelper.removeItem(items,slot,amount);if(!r.isEmpty())setChanged();return r;}
 @Override public ItemStack removeItemNoUpdate(int slot){if(slot<0||slot>=SIZE)return ItemStack.EMPTY;ItemStack r=net.minecraft.world.ContainerHelper.takeItem(items,slot);if(!r.isEmpty())setChanged();return r;}
 @Override public void setItem(int slot,ItemStack stack){if(slot<0||slot>=SIZE)return;items.set(slot,stack==null?ItemStack.EMPTY:stack);if(!items.get(slot).isEmpty()&&items.get(slot).getCount()>getMaxStackSize())items.get(slot).setCount(getMaxStackSize());setChanged();}
 @Override public void setChanged(){changeListener.run();}
 @Override public boolean stillValid(Player player){return true;}
 @Override public void startOpen(Player player){}
 @Override public void stopOpen(Player player){}
 @Override public boolean canPlaceItem(int slot,ItemStack stack){return slot>=0&&slot<SIZE&&!stack.isEmpty();}
 @Override public void clearContent(){items.clear();setChanged();}
 public ListTag createTag(){ListTag list=new ListTag();for(int i=0;i<SIZE;i++){ItemStack s=items.get(i);if(!s.isEmpty()){CompoundTag t=new CompoundTag();t.putInt("Slot",i);s.save(t);list.add(t);}}return list;}
 public void fromTag(ListTag list){items.clear();for(int i=0;i<list.size();i++){CompoundTag t=list.getCompound(i);int slot=t.getInt("Slot");if(slot>=0&&slot<SIZE)items.set(slot,ItemStack.of(t));}setChanged();}
}