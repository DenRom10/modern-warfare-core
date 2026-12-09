package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.BayraktarModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.BayraktarDroneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class BayraktarRenderer extends AbstractAeroRenderer<BayraktarDroneEntity, BayraktarModel<BayraktarDroneEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/bayraktar_drone.png");

    public BayraktarRenderer(EntityRendererProvider.Context context) {
        super(context, new BayraktarModel<>(context.bakeLayer(BayraktarModel.LAYER_LOCATION)),
                TEXTURE, 1.45F, 0.34D, true, ObjRenderHelper.objLoc("bayraktar"));
    }
}
