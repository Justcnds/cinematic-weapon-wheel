package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 1.21.8 {
//? if >= 1.21.11 && < 26.1 {
/*import com.mojang.blaze3d.buffers.Std140Builder;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.nio.ByteBuffer;

@Mixin(GlobalSettingsUniform.class)
public abstract class GlobalSettingsUniformMixin {
    @Unique private static final Vector4f CW_IDLE_POS = new Vector4f();
    @Unique private static final Vector4f CW_IDLE_PARAMS = new Vector4f(1.0f, 1.4f, 5.5f, 0.0f);
    // Actual 1.21.11 vanilla Std140SizeCalculator.get returns 56, not rounded.
    // vec4 starts at aligned offset 64; second at 80; complete buffer 96.
    @Unique private static int cw$extendedSize(int size) {
        if (size != 56) throw new IllegalStateException("Unexpected exact 1.21.11 vanilla Globals size " + size);
        return ((size + 15) & ~15) + 32;
    }
    @ModifyArg(method="<init>",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/"+"systems/GpuDevice;createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/blaze3d/buffers/GpuBuffer;"),index=2,require=1)
    private long cw$extend1218GlobalAllocation(long original) {return cw$extendedSize(Math.toIntExact(original));}
    @ModifyArg(method="update",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/buffers/Std140Builder;onStack(Lorg/lwjgl/system/MemoryStack;I)Lcom/mojang/blaze3d/buffers/Std140Builder;"),index=1,require=1)
    private int cw$extend1218GlobalStack(int original) {return cw$extendedSize(original);}
    @Redirect(method="update",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/buffers/Std140Builder;get()Ljava/nio/ByteBuffer;"),require=1)
    private ByteBuffer cw$append1218IdleFade(Std140Builder builder) {
        return builder.putVec4(CW_IDLE_POS).putVec4(CW_IDLE_PARAMS).get();
    }
}
*///?} elif >= 1.21.8 && <= 1.21.10 {
/*import com.mojang.blaze3d.buffers.Std140Builder;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.nio.ByteBuffer;

@Mixin(GlobalSettingsUniform.class)
public abstract class GlobalSettingsUniformMixin {
    @Unique private static final Vector4f CW_IDLE_POS = new Vector4f();
    @Unique private static final Vector4f CW_IDLE_PARAMS = new Vector4f(1.0f, 1.4f, 5.5f, 0.0f);
    // Actual 1.21.8 vanilla Std140SizeCalculator.get returns 20, not rounded.
    // vec4 starts at aligned offset 32; second at 48; complete buffer 64.
    @Unique private static int cw$extendedSize(int size) {
        if (size != 20) throw new IllegalStateException("Unexpected exact 1.21.8 vanilla Globals size " + size);
        return ((size + 15) & ~15) + 32;
    }
    @ModifyArg(method="<init>",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/"+"systems/GpuDevice;createBuffer(Ljava/util/function/Supplier;II)Lcom/mojang/blaze3d/buffers/GpuBuffer;"),index=2,require=1)
    private int cw$extend1218GlobalAllocation(int original) {return cw$extendedSize(original);}
    @ModifyArg(method="update",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/buffers/Std140Builder;onStack(Lorg/lwjgl/system/MemoryStack;I)Lcom/mojang/blaze3d/buffers/Std140Builder;"),index=1,require=1)
    private int cw$extend1218GlobalStack(int original) {return cw$extendedSize(original);}
    @Redirect(method="update",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/buffers/Std140Builder;get()Ljava/nio/ByteBuffer;"),require=1)
    private ByteBuffer cw$append1218IdleFade(Std140Builder builder) {
        return builder.putVec4(CW_IDLE_POS).putVec4(CW_IDLE_PARAMS).get();
    }
}
*///?} else {
import com.mojang.blaze3d.buffers.Std140Builder;
import io.github.justcnds.cinematicwheel.client.render.TerrainFadeUniformHelper;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.ByteBuffer;

/**
 * Appends CwPlayerFadePos (vec4) and CwFadeParams (vec4) to Vanilla's Globals UBO
 * (+32 bytes, matching the patched minecraft:globals.glsl std140 layout) so pure
 * Vanilla terrain smoothly fades blocking blocks with zero extra BindGroupLayouts.
 */
@Mixin(GlobalSettingsUniform.class)
public abstract class GlobalSettingsUniformMixin {
    @Unique
    private static final int CW_EXTRA_BYTES = 32;
    @Unique
    private static final Vector4f CW_FADE_POS = new Vector4f();
    @Unique
    private static final Vector4f CW_FADE_PARAMS = new Vector4f();

    @ModifyArg(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/renderpearl/api/device/GpuDevice;createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"
            ),
            index = 2
    )
    private long cinematicwheel$expandGlobalUboSize(long originalSize) {
        return originalSize + CW_EXTRA_BYTES;
    }

    @ModifyArg(
            method = "update",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/buffers/Std140Builder;onStack(Lorg/lwjgl/system/MemoryStack;I)Lcom/mojang/blaze3d/buffers/Std140Builder;"
            ),
            index = 1
    )
    private int cinematicwheel$expandGlobalStackSize(int originalSize) {
        return originalSize + CW_EXTRA_BYTES;
    }

    @Redirect(
            method = "update",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/buffers/Std140Builder;get()Ljava/nio/ByteBuffer;"
            )
    )
    private ByteBuffer cinematicwheel$appendTerrainFadeUniforms(
            Std140Builder builder,
            int width,
            int height,
            double glintAlpha,
            long gameTime,
            float partialTick,
            int menuBlurRadius,
            Vec3 cameraPos,
            boolean useRgss
    ) {
        TerrainFadeUniformHelper.compute(cameraPos, CW_FADE_POS, CW_FADE_PARAMS);
        return builder.putVec4(CW_FADE_POS).putVec4(CW_FADE_PARAMS).get();
    }
}
//?}
//?}
