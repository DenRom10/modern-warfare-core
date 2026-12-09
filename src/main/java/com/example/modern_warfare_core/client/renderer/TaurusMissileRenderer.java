package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.TaurusMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.TaurusMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class TaurusMissileRenderer extends AbstractAeroRenderer<TaurusMissileEntity, TaurusMissileModel<TaurusMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/taurus_missile.png");

    public TaurusMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new TaurusMissileModel<>(context.bakeLayer(TaurusMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.42F, 0.3D, true, ObjRenderHelper.objLoc("taurus_missile"));
    }
}
