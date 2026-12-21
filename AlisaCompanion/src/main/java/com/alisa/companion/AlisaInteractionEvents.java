package com.alisa.companion;

import com.alisa.companion.entity.AlisaEntity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Friendly left-click interaction for the owned companion.
 * Alice is invulnerable already; canceling the attack also prevents attack side effects.
 */
@Mod.EventBusSubscriber(modid = AlisaCompanion.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AlisaInteractionEvents {
    private AlisaInteractionEvents() { }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()) return;
        var data = player.getPersistentData();
        if (!data.hasUUID("AlisaWaypointSelection")) return;

        var entity = player.serverLevel().getEntity(data.getUUID("AlisaWaypointSelection"));
        if (!(entity instanceof AlisaEntity alisa) || !alisa.isOwnedBy(player)) {
            data.remove("AlisaWaypointSelection");
            return;
        }
        if (!alisa.hasTestWaypoint()) return;

        alisa.cancelTestWaypoint();
        data.remove("AlisaWaypointSelection");
        event.setCanceled(true);
        player.displayClientMessage(
            Component.literal("Точка Алисы отменена."), true);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getTarget() instanceof AlisaEntity alisa)) return;
        if (!alisa.isOwnedBy(event.getEntity())) return;

        event.setCanceled(true);
        if (!event.getEntity().level().isClientSide) {
            alisa.triggerAnim("movement", "boop");
            event.getEntity().displayClientMessage(
                Component.literal("Аля: «Эй! Ты меня заметил!»"), true);
        }
    }
}
