package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.PalianytsiaMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.PalianytsiaMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class PalianytsiaMissileRenderer extends AbstractAeroRenderer<PalianytsiaMissileEntity, PalianytsiaMissileModel<PalianytsiaMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/palianytsia_missile.png");

    public PalianytsiaMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new PalianytsiaMissileModel<>(context.bakeLayer(PalianytsiaMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.32F, 0.26D, true, ObjRenderHelper.objLoc("palianytsia_missile"));
    }
}
