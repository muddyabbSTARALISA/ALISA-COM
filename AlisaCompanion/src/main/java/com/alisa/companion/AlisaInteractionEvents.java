package com.alisa.companion;

import com.alisa.companion.entity.AlisaEntity;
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
