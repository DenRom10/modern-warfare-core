package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.TomahawkMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.TomahawkMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class TomahawkMissileRenderer extends AbstractAeroRenderer<TomahawkMissileEntity, TomahawkMissileModel<TomahawkMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/tomahawk_missile.png");

    public TomahawkMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new TomahawkMissileModel<>(context.bakeLayer(TomahawkMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.36F, 0.28D, true, ObjRenderHelper.objLoc("tomahawk_missile"));
    }
}
