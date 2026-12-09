package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.SwitchbladeModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.SwitchbladeDroneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class SwitchbladeRenderer extends AbstractAeroRenderer<SwitchbladeDroneEntity, SwitchbladeModel<SwitchbladeDroneEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/switchblade_drone.png");

    public SwitchbladeRenderer(EntityRendererProvider.Context context) {
        super(context, new SwitchbladeModel<>(context.bakeLayer(SwitchbladeModel.LAYER_LOCATION)),
                TEXTURE, 0.96F, 0.2D, true, ObjRenderHelper.objLoc("switchblade"));
    }
}
