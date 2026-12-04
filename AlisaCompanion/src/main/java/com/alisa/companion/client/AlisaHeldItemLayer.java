package com.alisa.companion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.alisa.companion.entity.AlisaEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Renders only the item in Alice's selected hotbar slot in her right hand.
 * The animated bone transform is already present in the PoseStack.
 */
public final class AlisaHeldItemLayer extends GeoRenderLayer<AlisaEntity> {
    public AlisaHeldItemLayer(GeoRenderer<AlisaEntity> renderer) {
        super(renderer);
    }

    @Override
    public void renderForBone(PoseStack poseStack, AlisaEntity alisa, GeoBone bone,
                              net.minecraft.client.renderer.RenderType renderType,
                              MultiBufferSource bufferSource,
                              com.mojang.blaze3d.vertex.VertexConsumer buffer,
                              float partialTick, int packedLight, int packedOverlay) {
        // Alice has no separately rendered offhand item: only the selected hotbar slot counts.
        if (!"Right Arm".equals(bone.getName())) {
            return;
        }

        ItemStack stack = alisa.getSelectedHotbarItem();
        if (stack.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        try {
            // Keep the existing hand transform; it follows the animated right-arm bone.
            poseStack.translate(0.0D, 0.36D, 0.0D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(0.42F, 0.42F, 0.42F);

            Minecraft minecraft = Minecraft.getInstance();
            ItemRenderer itemRenderer = minecraft.getItemRenderer();
            Level level = alisa.level();
            itemRenderer.renderStatic(stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                packedLight, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, level, alisa.getId());
        } finally {
            poseStack.popPose();
        }
    }
}
