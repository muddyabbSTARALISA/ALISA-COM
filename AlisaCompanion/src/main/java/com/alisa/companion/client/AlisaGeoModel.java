package com.alisa.companion.client;

import com.alisa.companion.AlisaCompanion;
import com.alisa.companion.entity.AlisaEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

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
}
