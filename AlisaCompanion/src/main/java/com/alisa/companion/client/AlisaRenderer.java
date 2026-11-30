package com.alisa.companion.client;

import com.alisa.companion.AlisaCompanion;
import com.alisa.companion.entity.AlisaEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class AlisaRenderer extends MobRenderer<AlisaEntity, AlisaModel> {
    private static final ResourceLocation TEXTURE =
        new ResourceLocation(AlisaCompanion.MOD_ID, "textures/entity/alisa.png");

    public AlisaRenderer(EntityRendererProvider.Context context) {
        this(context, new AlisaModel(context));
    }

    private AlisaRenderer(EntityRendererProvider.Context context, AlisaModel animationRig) {
        super(context, animationRig, 0.32F);
        // Original Blockbench meshes and cubes replace the hand-built geometry when
        // the exported asset loads. AlisaModel still supplies the movement animation rig.
        this.addLayer(new AlisaMeshLayer(this, animationRig));
    }

    private static final class AlisaMeshLayer extends RenderLayer<AlisaEntity, AlisaModel> {
        private final AlisaMeshModel meshModel;

        private AlisaMeshLayer(RenderLayerParent<AlisaEntity, AlisaModel> parent, AlisaModel animationRig) {
            super(parent);
            this.meshModel = new AlisaMeshModel(animationRig);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           AlisaEntity entity, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            meshModel.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            ResourceLocation texture = new ResourceLocation(AlisaCompanion.MOD_ID, "textures/entity/alisa.png");
            meshModel.renderToBuffer(poseStack, buffer.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(texture)),
                packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(AlisaEntity entity) {
        return TEXTURE;
    }
}
