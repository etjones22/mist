package com.mist.client.mixin;

import com.mist.client.pathing.visual.PathWorldRenderer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void mist$renderPath(ObjectAllocator allocator, RenderTickCounter tickCounter, boolean renderBlockOutline,
                                 Camera camera, Matrix4f positionMatrix, Matrix4f projectionMatrix, Matrix4f matrix4f,
                                 GpuBufferSlice gpuBufferSlice, Vector4f vector4f, boolean renderHiddenBlockSides,
                                 CallbackInfo ci) {
        PathWorldRenderer.render(positionMatrix, camera);
    }
}
