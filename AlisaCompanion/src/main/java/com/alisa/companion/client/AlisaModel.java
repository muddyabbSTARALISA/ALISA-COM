package com.alisa.companion.client;

import com.alisa.companion.entity.AlisaEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Алиса использует стандартную геометрию игрока Minecraft.
 * По умолчанию включён slim-вариант рук; внешний вид целиком задаётся skin PNG 64x64.
 */
public class AlisaModel extends PlayerModel<AlisaEntity> {
    public AlisaModel(EntityRendererProvider.Context context) {
        super(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
    }

    @Override
    public void setupAnim(AlisaEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

        if (entity.isOrderedToSit()) {
            this.leftLeg.xRot = -1.38F;
            this.rightLeg.xRot = -1.38F;
            this.leftLeg.yRot = 0.08F;
            this.rightLeg.yRot = -0.08F;
            this.leftArm.xRot = -0.22F;
            this.rightArm.xRot = -0.22F;
            this.body.xRot = -0.08F;
        }
    }
}
