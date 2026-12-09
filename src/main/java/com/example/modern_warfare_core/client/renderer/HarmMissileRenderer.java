package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.HarmMissileModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class HarmMissileRenderer extends AbstractAeroRenderer<HarmMissileEntity, HarmMissileModel<HarmMissileEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/harm_missile.png");

    public HarmMissileRenderer(EntityRendererProvider.Context context) {
        super(context, new HarmMissileModel<>(context.bakeLayer(HarmMissileModel.LAYER_LOCATION)),
                TEXTURE, 1.25F, 0.22D, true, ObjRenderHelper.objLoc("harm_missile"));
    }
}
