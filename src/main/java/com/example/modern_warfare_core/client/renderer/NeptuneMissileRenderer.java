package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.NeptuneMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.NeptuneMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class NeptuneMissileRenderer extends AbstractAeroRenderer<NeptuneMissileEntity, NeptuneMissileModel<NeptuneMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/neptune_missile.png");

    public NeptuneMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new NeptuneMissileModel<>(context.bakeLayer(NeptuneMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.38F, 0.28D, true, ObjRenderHelper.objLoc("neptune_missile"));
    }
}
