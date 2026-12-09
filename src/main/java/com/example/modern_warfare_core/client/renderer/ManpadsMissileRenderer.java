package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.ManpadsMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.ManpadsMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class ManpadsMissileRenderer extends AbstractAeroRenderer<ManpadsMissileEntity, ManpadsMissileModel<ManpadsMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/manpads_missile.png");

    public ManpadsMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new ManpadsMissileModel<>(context.bakeLayer(ManpadsMissileModel.LAYER_LOCATION)),
                TEXTURE, 0.95F, 0.16D, true, ObjRenderHelper.objLoc("manpads_missile"));
    }
}
