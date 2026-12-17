package com.alisa.companion.client;

import com.alisa.companion.AlisaCompanion;
import com.alisa.companion.entity.AlisaEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.data.EntityModelData;
import net.minecraft.util.Mth;

public class AlisaGeoModel extends GeoModel<AlisaEntity> {
    @Override
    public ResourceLocation getModelResource(AlisaEntity animatable) {
        return AlisaCompanion.id("geo/alisa_new.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(AlisaEntity animatable) {
        return AlisaCompanion.id("textures/entity/alisa_new.png");
    }

    @Override
    public ResourceLocation getAnimationResource(AlisaEntity animatable) {
        return AlisaCompanion.id("animations/alisa.animation.json");
    }

    @Override
    public void setCustomAnimations(AlisaEntity animatable, long instanceId,
                                    AnimationState<AlisaEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        GeoBone head = this.getAnimationProcessor().getBone("Head");
        EntityModelData look = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
        if (head != null && look != null) {
            head.setRotX(look.headPitch() * Mth.DEG_TO_RAD);
            head.setRotY(look.netHeadYaw() * Mth.DEG_TO_RAD);
        }
    }
}
