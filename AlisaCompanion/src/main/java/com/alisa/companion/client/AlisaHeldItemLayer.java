package com.alisa.companion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.alisa.companion.entity.AlisaEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.client.renderer.texture.OverlayTexture;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Renders Alice's selected hotbar item and her offhand item at the animated arm bones.
 * The bone transform is already present in the PoseStack when renderForBone is called.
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
        ItemStack stack = ItemStack.EMPTY;
        ItemDisplayContext displayContext = ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;

        if ("Right Arm".equals(bone.getName())) {
            stack = alisa.getSelectedHotbarItem();
        } else if ("Left Arm".equals(bone.getName())) {
            stack = alisa.getCompanionEquipment().getItem(4);
            displayContext = ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        }

        if (stack.isEmpty()) return;

        poseStack.pushPose();
        // Small offset from the palm; arm animations move the item with the hand.
        poseStack.translate(0.0D, 0.36D, 0.0D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.scale(0.42F, 0.42F, 0.42F);

        Minecraft minecraft = Minecraft.getInstance();
        ItemRenderer itemRenderer = minecraft.getItemRenderer();
        Level level = alisa.level();
        itemRenderer.renderStatic(stack, displayContext, packedLight, OverlayTexture.NO_OVERLAY,
            poseStack, bufferSource, level, alisa.getId());
        poseStack.popPose();
    }
}
