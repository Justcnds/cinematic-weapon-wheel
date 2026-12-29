package io.github.justcnds.cinematicwheel.client.mixin;
//? if >= 1.21.11 && < 26.1 {
/*import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.justcnds.cinematicwheel.client.render.TerrainFadeUniformHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class TerrainFadeGlobalsDrawMixin {
    @Unique private final Vector4f cw$fadePos = new Vector4f();
    @Unique private final Vector4f cw$fadeParams = new Vector4f();
    // Actual current camera is set up only after the normal Globals update.
    // Before the exact LevelRenderer call, overwrite only the aligned tail.
        @Inject(method="renderLevel",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",shift=At.Shift.BEFORE),require=1)
    private void cw$update1218TerrainGlobals(CallbackInfo ci) {
        Camera cam=((GameRenderer)(Object)this).getMainCamera();
        TerrainFadeUniformHelper.compute(cam==null?null:cam.position(),cw$fadePos,cw$fadeParams);
        var buffer=RenderSystem.getGlobalSettingsUniform();
        if (buffer==null || buffer.isClosed() || buffer.size()!=96) throw new IllegalStateException("Actual 1.21.11 extended Globals UBO unavailable");
        try(MemoryStack stack=MemoryStack.stackPush()) {
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(64,32),
                    Std140Builder.onStack(stack,32).putVec4(cw$fadePos).putVec4(cw$fadeParams).get());
        }
    }
}
*///?} elif >= 1.21.8 && <= 1.21.10 {
/*import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.justcnds.cinematicwheel.client.render.TerrainFadeUniformHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class TerrainFadeGlobalsDrawMixin {
    @Unique private final Vector4f cw$fadePos = new Vector4f();
    @Unique private final Vector4f cw$fadeParams = new Vector4f();
    // Actual current camera is set up only after the normal Globals update.
    // Before the exact LevelRenderer call, overwrite only the aligned tail.
    //? if >= 1.21.10 {
    @Inject(method="renderLevel",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",shift=At.Shift.BEFORE),require=1)
    //?} else {
    @Inject(method="renderLevel",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",shift=At.Shift.BEFORE),require=1)
    //?}
    private void cw$update1218TerrainGlobals(CallbackInfo ci) {
        Camera cam=((GameRenderer)(Object)this).getMainCamera();
        TerrainFadeUniformHelper.compute(cam==null?null:cam.getPosition(),cw$fadePos,cw$fadeParams);
        var buffer=RenderSystem.getGlobalSettingsUniform();
        if (buffer==null || buffer.isClosed() || buffer.size()!=64) throw new IllegalStateException("Actual 1.21.8 extended Globals UBO unavailable");
        try(MemoryStack stack=MemoryStack.stackPush()) {
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(32,32),
                    Std140Builder.onStack(stack,32).putVec4(cw$fadePos).putVec4(cw$fadeParams).get());
        }
    }
}
*///?}
