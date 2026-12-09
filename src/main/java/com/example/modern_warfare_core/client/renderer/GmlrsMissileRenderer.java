package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.GmlrsMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.GmlrsMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class GmlrsMissileRenderer extends AbstractAeroRenderer<GmlrsMissileEntity, GmlrsMissileModel<GmlrsMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/gmlrs_missile.png");

    public GmlrsMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new GmlrsMissileModel<>(context.bakeLayer(GmlrsMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.28F, 0.28D, false, ObjRenderHelper.objLoc("gmlrs_missile"));
    }
}
