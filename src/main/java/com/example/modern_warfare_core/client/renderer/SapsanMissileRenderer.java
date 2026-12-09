package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.SapsanMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.SapsanMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class SapsanMissileRenderer extends AbstractAeroRenderer<SapsanMissileEntity, SapsanMissileModel<SapsanMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/sapsan_missile.png");

    public SapsanMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new SapsanMissileModel<>(context.bakeLayer(SapsanMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.78F, 0.46D, false, ObjRenderHelper.objLoc("sapsan_missile"));
    }
}
