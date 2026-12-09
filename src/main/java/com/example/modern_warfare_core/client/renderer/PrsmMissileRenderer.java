package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.PrsmMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.PrsmMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class PrsmMissileRenderer extends AbstractAeroRenderer<PrsmMissileEntity, PrsmMissileModel<PrsmMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/prsm_missile.png");

    public PrsmMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new PrsmMissileModel<>(context.bakeLayer(PrsmMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.56F, 0.36D, false, ObjRenderHelper.objLoc("prsm_missile"));
    }
}
