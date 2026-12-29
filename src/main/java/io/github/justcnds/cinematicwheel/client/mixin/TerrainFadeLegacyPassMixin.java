package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 1.21.5 && <= 1.21.5 {
/*import com.mojang.blaze3d.opengl.GlRenderPass;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import io.github.justcnds.cinematicwheel.client.render.TerrainFadeUniformHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GlRenderPass.class)
public abstract class TerrainFadeLegacyPassMixin {
    @Unique private final Vector4f cw$fadePosition = new Vector4f();
    @Unique private final Vector4f cw$fadeParams = new Vector4f();

    @Inject(method = "setPipeline", at = @At("TAIL"), require = 1)
    private void cinematicwheel$submitTerrainFade(RenderPipeline pipeline, CallbackInfo ci) {
        if (!"minecraft:core/terrain".equals(pipeline.getVertexShader().toString())
                || !"minecraft:core/terrain".equals(pipeline.getFragmentShader().toString())) return;
        Minecraft mc = Minecraft.getInstance();
        Camera cam = mc == null || mc.gameRenderer == null ? null : mc.gameRenderer.getMainCamera();
        TerrainFadeUniformHelper.compute(cam == null ? null : cam.getPosition(), cw$fadePosition, cw$fadeParams);
        RenderPass pass = (RenderPass)(Object)this;
        pass.setUniform("CwPlayerFadePos", cw$fadePosition.x, cw$fadePosition.y, cw$fadePosition.z, cw$fadePosition.w);
        pass.setUniform("CwFadeParams", cw$fadeParams.x, cw$fadeParams.y, cw$fadeParams.z, cw$fadeParams.w);
    }
}
*///?}
