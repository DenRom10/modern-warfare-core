package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.block.AirfieldPadBlockEntity;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class AirfieldPadRenderer implements BlockEntityRenderer<AirfieldPadBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("airfield_pad");

    public AirfieldPadRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(AirfieldPadBlockEntity be, float partialTicks, PoseStack ps, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh == null) return;

        VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
        VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);
        float age = (be.getLevel() != null ? be.getLevel().getGameTime() : 0L) + partialTicks;
        float pulse = 0.55F + 0.45F * Mth.sin(age * 0.14F);

        ps.pushPose();
        ps.translate(0.5D, 0.0D, 0.5D);
        ObjRenderHelper.renderGroup(mesh, "base", ps, solid, packedLight, packedOverlay);
        ObjRenderHelper.renderEmissive(mesh, "nav_lights", ps, emissive, packedOverlay, 1.0F, 0.72F, 0.18F, pulse);
        ps.popPose();
    }
}
