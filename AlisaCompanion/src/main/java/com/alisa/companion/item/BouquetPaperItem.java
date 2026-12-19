package com.alisa.companion.item;

import com.alisa.companion.menu.BouquetMinigameMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraftforge.network.NetworkHooks;
import java.util.ArrayList;
import java.util.List;

public class BouquetPaperItem extends Item {
    public static final TagKey<Item> FLOWERS =
        TagKey.create(Registries.ITEM, new ResourceLocation("alisacompanion", "flowers"));
    private final boolean unfinished;

    public BouquetPaperItem(boolean unfinished) {
        super(new Item.Properties().stacksTo(1));
        this.unfinished = unfinished;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        Level level = context.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;

        ItemStack held = context.getItemInHand();
        if (unfinished && resumeIfComplete(player, context.getHand(), held)) {
            return InteractionResult.CONSUME;
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(FLOWERS)) {
            return addFlower(player, context.getHand(), held,
                new ItemStack(offhand.getItem()), null);
        }

        BlockState state = level.getBlockState(context.getClickedPos());
        Item flowerItem = state.getBlock().asItem();
        ItemStack groundFlower = new ItemStack(flowerItem);
        if (groundFlower.isEmpty() || !groundFlower.is(FLOWERS)) return InteractionResult.PASS;

        InteractionResult result = addFlower(player, context.getHand(), held, groundFlower,
            context.getClickedPos());
        return result;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (level.isClientSide) {
            boolean canResume = unfinished && BouquetData.readFlowers(held).size() >= 8;
            return canResume || player.getOffhandItem().is(FLOWERS)
                ? InteractionResultHolder.sidedSuccess(held, true)
                : InteractionResultHolder.pass(held);
        }
        if (unfinished && resumeIfComplete(player, hand, held)) {
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), false);
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.is(FLOWERS)) return InteractionResultHolder.pass(held);

        InteractionResult result = addFlower(player, hand, held,
            new ItemStack(offhand.getItem()), null);
        return result.consumesAction()
            ? InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), false)
            : InteractionResultHolder.pass(held);
    }

    private boolean resumeIfComplete(Player player, InteractionHand hand, ItemStack held) {
        List<ItemStack> flowers = BouquetData.readFlowers(held);
        if (flowers.size() < 8) return false;

        boolean paperFound = false;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(com.alisa.companion.registry.ModItems.BEAUTIFUL_PAPER.get())) {
                stack.shrink(1);
                paperFound = true;
                break;
            }
        }
        if (!paperFound && player.getMainHandItem() != held
            && player.getMainHandItem().is(com.alisa.companion.registry.ModItems.BEAUTIFUL_PAPER.get())) {
            player.getMainHandItem().shrink(1);
            paperFound = true;
        }
        if (!paperFound && player.getOffhandItem() != held && player.getOffhandItem().is(
            com.alisa.companion.registry.ModItems.BEAUTIFUL_PAPER.get())) {
            player.getOffhandItem().shrink(1);
            paperFound = true;
        }
        if (!paperFound) {
            player.displayClientMessage(Component.literal(
                "Чтобы продолжить сборку, нужна красивая бумага."), true);
            return true;
        }

        player.setItemInHand(hand, ItemStack.EMPTY);
        openMinigame(player, flowers);
        return true;
    }

    private InteractionResult addFlower(Player player, InteractionHand hand, ItemStack held,
                                        ItemStack flower, net.minecraft.core.BlockPos groundPos) {
        List<ItemStack> flowers = unfinished ? BouquetData.readFlowers(held) : new ArrayList<>();
        if (flowers.size() >= 8) {
            player.displayClientMessage(Component.literal("В букете уже восемь цветков."), true);
            return InteractionResult.CONSUME;
        }

        ItemStack oneFlower = flower.copy();
        oneFlower.setCount(1);
        flowers.add(oneFlower);

        if (!player.getAbilities().instabuild && groundPos == null) {
            player.getOffhandItem().shrink(1);
        }

        ItemStack working = BouquetData.createUnfinished(flowers);
        if (!unfinished) {
            ItemStack paperRemainder = held.copy();
            paperRemainder.shrink(1);
            player.setItemInHand(hand, working);
            if (!paperRemainder.isEmpty()) player.getInventory().placeItemBackInInventory(paperRemainder);
        } else {
            player.setItemInHand(hand, working);
        }

        if (groundPos != null) {
            player.level().destroyBlock(groundPos, false);
        }

        player.displayClientMessage(Component.literal("В букет добавлен цветок: "
            + flowers.size() + "/8."), true);

        if (flowers.size() == 8) {
            player.setItemInHand(hand, ItemStack.EMPTY);
            openMinigame(player, flowers);
        }
        return InteractionResult.CONSUME;
    }

    private static void openMinigame(Player player, List<ItemStack> flowers) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack flower : flowers) copy.add(flower.copy());
        NetworkHooks.openScreen(serverPlayer, new SimpleMenuProvider(
            (id, inventory, owner) -> new BouquetMinigameMenu(id, inventory, copy),
            Component.literal("Сборка букета")), buffer -> {
                for (int i = 0; i < 8; i++) {
                    buffer.writeItem(i < copy.size() ? copy.get(i) : ItemStack.EMPTY);
                }
            });
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (unfinished) {
            BouquetData.addCompositionTooltip(stack, tooltip);
            tooltip.add(Component.literal("ПКМ по цветку — добавить его в букет"));
        } else {
            tooltip.add(Component.literal("ПКМ по цветку, чтобы начать собирать букет"));
            tooltip.add(Component.literal("В другой руке можно держать цветы"));
        }
    }
}
