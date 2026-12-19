package com.alisa.companion.item;

import com.alisa.companion.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class BouquetData {
    public static final String FLOWERS_KEY = "Flowers";
    private BouquetData() { }

    public static List<ItemStack> readFlowers(ItemStack stack) {
        List<ItemStack> result = new ArrayList<>();
        if (!stack.hasTag()) return result;
        ListTag list = stack.getTag().getList(FLOWERS_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && result.size() < 8; i++) {
            ItemStack flower = ItemStack.of(list.getCompound(i));
            if (!flower.isEmpty()) {
                flower.setCount(1);
                result.add(flower);
            }
        }
        return result;
    }

    private static CompoundTag writeFlowers(List<ItemStack> flowers) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (int i = 0; i < flowers.size() && i < 8; i++) {
            ItemStack flower = flowers.get(i);
            if (flower.isEmpty()) continue;
            ItemStack one = flower.copy();
            one.setCount(1);
            list.add(one.save(new CompoundTag()));
        }
        tag.put(FLOWERS_KEY, list);
        return tag;
    }

    public static ItemStack createUnfinished(List<ItemStack> flowers) {
        ItemStack result = new ItemStack(ModItems.UNFINISHED_BOUQUET.get());
        result.setTag(writeFlowers(flowers));
        return result;
    }

    public static ItemStack createFinished(List<ItemStack> flowers) {
        ItemStack result = new ItemStack(ModItems.FLOWER_BOUQUET.get());
        result.setTag(writeFlowers(flowers));
        return result;
    }

    public static void addCompositionTooltip(ItemStack stack, List<net.minecraft.network.chat.Component> tooltip) {
        List<ItemStack> flowers = readFlowers(stack);
        tooltip.add(net.minecraft.network.chat.Component.literal("Цветков: " + flowers.size() + "/8"));
        if (!flowers.isEmpty()) {
            tooltip.add(net.minecraft.network.chat.Component.literal("Состав:"));
            for (ItemStack flower : flowers) {
                tooltip.add(net.minecraft.network.chat.Component.literal(" • ")
                    .append(flower.getHoverName()));
            }
        }
    }
}
