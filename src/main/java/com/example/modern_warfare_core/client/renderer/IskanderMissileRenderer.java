package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.IskanderMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.IskanderMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class IskanderMissileRenderer extends AbstractAeroRenderer<IskanderMissileEntity, IskanderMissileModel<IskanderMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/iskander_missile.png");

    public IskanderMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new IskanderMissileModel<>(context.bakeLayer(IskanderMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.66F, 0.42D, false, ObjRenderHelper.objLoc("iskander_missile"));
    }
}
