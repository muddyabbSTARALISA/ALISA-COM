package com.alisa.companion.client;

import com.alisa.companion.entity.AlisaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

/**
 * Renders Alice's selected hotbar item on the Right Arm bone.
 *
 * The base BlockAndItemGeoLayer handles the bone pivot and restores the model
 * render buffer after the item pass. Only the item-specific hand transform is
 * customized here.
 */
public final class AlisaHeldItemLayer extends BlockAndItemGeoLayer<AlisaEntity> {
    public AlisaHeldItemLayer(GeoRenderer<AlisaEntity> renderer) {
        super(renderer,
            (bone, alisa) -> switch (bone.getName()) {
                case "Right Arm" -> alisa.getSelectedHotbarItem();
                case "Left Arm" -> alisa.getOffhandItem();
                default -> ItemStack.EMPTY;
            },
            (bone, alisa) -> null
        );
    }

    @Override
    protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, AlisaEntity alisa) {
        return "Left Arm".equals(bone.getName())
            ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
            : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    /**
     * Customize only the item pose. Do not replace renderForBone: GeckoLib's
     * implementation owns the per-bone pose and render-buffer handoff.
     */
    @Override
    protected void renderStackForBone(PoseStack poseStack, GeoBone bone, ItemStack stack,
                                      AlisaEntity alisa, MultiBufferSource bufferSource,
                                      float partialTick, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        try {
            poseStack.translate(0.0D, 0.36D, 0.0D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(0.42F, 0.42F, 0.42F);

            super.renderStackForBone(poseStack, bone, stack, alisa, bufferSource,
                partialTick, packedLight, OverlayTexture.NO_OVERLAY);
        } finally {
            poseStack.popPose();
        }
    }
}
