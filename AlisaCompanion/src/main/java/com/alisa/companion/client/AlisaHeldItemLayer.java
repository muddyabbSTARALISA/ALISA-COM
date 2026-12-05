package com.alisa.companion.client;

import com.alisa.companion.entity.AlisaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Renders Alice's selected hotbar item at the already-posed Right Arm bone.
 *
 * Uses GeckoLib's item-rendering implementation so Minecraft receives the living
 * entity context. The per-bone pose is intentionally not transformed a second time:
 * GeoRenderer has already applied the bone's pivot and animation before this callback.
 */
public final class AlisaHeldItemLayer extends BlockAndItemGeoLayer<AlisaEntity> {
    public AlisaHeldItemLayer(GeoRenderer<AlisaEntity> renderer) {
        super(renderer,
            (bone, alisa) -> "Right Arm".equals(bone.getName())
                ? alisa.getSelectedHotbarItem()
                : ItemStack.EMPTY,
            (bone, alisa) -> null
        );
    }

    @Override
    protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, AlisaEntity alisa) {
        return ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    @Override
    public void renderForBone(PoseStack poseStack, AlisaEntity alisa, GeoBone bone,
                              RenderType renderType, MultiBufferSource bufferSource,
                              VertexConsumer buffer, float partialTick,
                              int packedLight, int packedOverlay) {
        if (!"Right Arm".equals(bone.getName())) {
            return;
        }

        ItemStack stack = getStackForBone(bone, alisa);
        if (stack == null || stack.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        try {
            // Keep the hand placement already tuned for Alice's current model.
            poseStack.translate(0.0D, 0.36D, 0.0D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(0.42F, 0.42F, 0.42F);

            // GeckoLib's implementation uses ItemRenderer's LivingEntity overload,
            // preserving the correct entity context and display transform.
            super.renderStackForBone(poseStack, bone, stack, alisa, bufferSource,
                partialTick, packedLight, OverlayTexture.NO_OVERLAY);
        } finally {
            poseStack.popPose();
        }
    }
}
