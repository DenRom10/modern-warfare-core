package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.ArtilleryShellModel;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.ArtilleryShellEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class ArtilleryShellRenderer extends AbstractAeroRenderer<ArtilleryShellEntity, ArtilleryShellModel<ArtilleryShellEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/artillery_shell.png");

    public ArtilleryShellRenderer(EntityRendererProvider.Context context) {
        super(context, new ArtilleryShellModel<>(context.bakeLayer(ArtilleryShellModel.LAYER_LOCATION)),
                TEXTURE, 1.15F, 0.12D, false, ObjRenderHelper.objLoc("artillery_shell"));
    }
}
