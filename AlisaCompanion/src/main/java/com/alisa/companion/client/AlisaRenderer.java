package com.alisa.companion.client;

import com.alisa.companion.entity.AlisaEntity;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class AlisaRenderer extends GeoEntityRenderer<AlisaEntity> {
    public AlisaRenderer(EntityRendererProvider.Context context) {
        super(context, new AlisaGeoModel());
        this.shadowRadius = 0.32F;
        this.addRenderLayer(new AlisaHeldItemLayer(this));
    }
}
