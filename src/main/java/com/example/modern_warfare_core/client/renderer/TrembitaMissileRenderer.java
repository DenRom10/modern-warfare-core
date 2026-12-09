package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.TrembitaMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.TrembitaMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class TrembitaMissileRenderer extends AbstractAeroRenderer<TrembitaMissileEntity, TrembitaMissileModel<TrembitaMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/trembita_missile.png");

    public TrembitaMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new TrembitaMissileModel<>(context.bakeLayer(TrembitaMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.18F, 0.24D, true, ObjRenderHelper.objLoc("trembita_missile"));
    }
}
