package com.alisa.companion.client;

import com.alisa.companion.AlisaCompanion;
import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AlisaCompanion.MOD_ID, value = Dist.CLIENT)
public final class AlisaInputEvents {
    private static int heldTicks;
    private static boolean menuOpened;
    private static int targetId = -1;
    private static boolean displayatorHandled;

    private AlisaInputEvents() { }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        if (mc.player.getMainHandItem().is(ModItems.DISPLAYATOR.get())) {
            event.setCanceled(true);
            event.setSwingHand(false);
            reset();
            return;
        }
        if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
            && hit.getEntity() instanceof AlisaEntity alisa && alisa.isOwnedBy(mc.player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
            // InteractionKeyMappingTriggered may fire repeatedly while the button is held.
            // Keep the original timer for the same target instead of restarting it each time.
            if (targetId != alisa.getId()) {
                targetId = alisa.getId();
                heldTicks = 0;
                menuOpened = false;
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) {
            reset();
            displayatorHandled = false;
            return;
        }
        boolean down = org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), 1)
            == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        if (mc.player.getMainHandItem().is(ModItems.DISPLAYATOR.get())) {
            if (down && !displayatorHandled) {
                if (mc.player.isShiftKeyDown()) {
                    AlisaVisionDebug.toggleVision(mc.player);
                } else {
                    AlisaVisionDebug.togglePath(mc.player);
                }
                displayatorHandled = true;
            } else if (!down) {
                displayatorHandled = false;
            }
            reset();
            return;
        }
        displayatorHandled = false;
        if (targetId < 0) return;
        if (down) {
            heldTicks++;
            if (heldTicks >= 12 && !menuOpened && !mc.player.getMainHandItem().is(ModItems.WAYPOINT_POINTER.get())) {
                var entity = mc.level.getEntity(targetId);
                if (entity instanceof AlisaEntity alisa) {
                    mc.setScreen(new AlisaMenuScreen(alisa));
                    menuOpened = true;
                }
            }
        } else {
            if (!menuOpened && heldTicks < 12 && mc.gameMode != null) {
                var entity = mc.level.getEntity(targetId);
                if (entity instanceof AlisaEntity alisa) {
                    mc.gameMode.interact(mc.player, alisa, net.minecraft.world.InteractionHand.MAIN_HAND);
                }
            }
            reset();
        }
    }

    private static void reset() {
        heldTicks = 0;
        menuOpened = false;
        targetId = -1;
    }
}
