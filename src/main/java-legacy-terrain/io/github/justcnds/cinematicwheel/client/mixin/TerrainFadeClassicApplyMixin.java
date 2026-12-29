package io.github.justcnds.cinematicwheel.client.mixin;

import io.github.justcnds.cinematicwheel.client.render.TerrainFadeUniformHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft 1.20.1 through 1.21.1 only. The exact official ShaderInstance.apply()
 * binds the actual linked program and uploads every ordinary uniform before RETURN.
 * The two CW-only GLSL uniforms are injected at runtime and are therefore not part
 * of the vanilla JSON list. Write to their real driver locations on this bound
 * program, without touching pipeline state, shader metadata, or unrelated programs.
 */
@Mixin(ShaderInstance.class)
public abstract class TerrainFadeClassicApplyMixin {
    @Shadow public abstract String getName();
    @Shadow public abstract int getId();
    @Unique private int cw$posLocation = -2;
    @Unique private int cw$paramsLocation = -2;
    @Unique private final Vector4f cw$fadePos = new Vector4f();
    @Unique private final Vector4f cw$fadeParams = new Vector4f();

    @Inject(method = "apply", at = @At("RETURN"), require = 1)
    private void cw$writeClassicTerrainFade(CallbackInfo ci) {
        String name = this.getName();
        if (name == null || !(name.endsWith("rendertype_solid")
                || name.endsWith("rendertype_cutout")
                || name.endsWith("rendertype_cutout_mipped")
                || name.endsWith("rendertype_translucent"))) return;
        if (cw$posLocation == -2) {
            int program = this.getId();
            cw$posLocation = GL20.glGetUniformLocation(program, "CwPlayerFadePos");
            cw$paramsLocation = GL20.glGetUniformLocation(program, "CwFadeParams");
        }
        if (cw$posLocation < 0 || cw$paramsLocation < 0) return;
        Minecraft mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        TerrainFadeUniformHelper.compute(camera == null ? null : camera.getPosition(), cw$fadePos, cw$fadeParams);
        GL20.glUniform4f(cw$posLocation, cw$fadePos.x, cw$fadePos.y, cw$fadePos.z, cw$fadePos.w);
        GL20.glUniform4f(cw$paramsLocation, cw$fadeParams.x, cw$fadeParams.y, cw$fadeParams.z, cw$fadeParams.w);
    }
}
