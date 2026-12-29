package io.github.justcnds.cinematicwheel.client.mixin.compat;

//? if >= 1.21.8 {
import com.mojang.blaze3d.buffers.Std140Builder;
import io.github.justcnds.cinematicwheel.client.render.TerrainFadeUniformHelper;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.ByteBuffer;

/**
 * Soft-compat mixin for Sodium 0.9.x (MC 26.4, gated by IMixinConfigPlugin).
 * Appends u_CwPlayerFadePos (vec4) and u_CwFadeParams (vec4) into Sodium's existing
 * 256-byte u_Globals UBO slot (200 -> 240 bytes <= 256) so blocking terrain smoothly
 * fades out when Iris shaders are disabled.
 */
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.UniformBufferManager$GlobalUniforms", remap = false)
public abstract class SodiumGlobalUniformsMixin {
    @Unique
    private static final Vector4f CW_FADE_POS = new Vector4f();
    @Unique
    private static final Vector4f CW_FADE_PARAMS = new Vector4f();

    @Redirect(
            method = "write",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/buffers/Std140Builder;get()Ljava/nio/ByteBuffer;"
            ),
            remap = false
    )
    private ByteBuffer cinematicwheel$appendSodiumTerrainFadeUniforms(Std140Builder builder) {
        TerrainFadeUniformHelper.computeFromMainCamera(CW_FADE_POS, CW_FADE_PARAMS);
        return builder.putVec4(CW_FADE_POS).putVec4(CW_FADE_PARAMS).get();
    }
}
//?}
