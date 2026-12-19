package com.alisa.companion;

import com.alisa.companion.menu.BouquetMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

@Mod.EventBusSubscriber(modid = AlisaCompanion.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BouquetCraftingEvents {
    private BouquetCraftingEvents() { }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        tryOpen(event.getEntity(), event.getItemStack(), event.getLevel(), event);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        tryOpen(event.getEntity(), event.getItemStack(), event.getLevel(), event);
    }

    private static void tryOpen(Player player, ItemStack held, Level level,
                                PlayerInteractEvent event) {
        if (!player.isShiftKeyDown() || held.getCount() <= 8
            || !held.is(BouquetMenu.FLOWERS)) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (level.isClientSide) return;

        boolean hasCarpet = player.getInventory().items.stream()
            .anyMatch(stack -> !stack.isEmpty() && stack.is(BouquetMenu.CARPETS))
            || player.getOffhandItem().is(BouquetMenu.CARPETS);

        if (!hasCarpet) {
            player.displayClientMessage(Component.literal(
                "Для сборки букета нужен ковёр любого цвета в инвентаре."), true);
            return;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer,
                new SimpleMenuProvider((containerId, inventory, menuPlayer) ->
                    new BouquetMenu(containerId, inventory),
                    Component.literal("Сборка букета")));
        }
    }
}
