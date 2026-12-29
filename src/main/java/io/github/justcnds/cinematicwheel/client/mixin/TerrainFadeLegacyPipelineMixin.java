package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 1.21.5 && <= 1.21.5 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import net.minecraft.client.renderer.RenderPipelines;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderPipelines.class)
public abstract class TerrainFadeLegacyPipelineMixin {
    @Redirect(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;buildSnippet()Lcom/mojang/blaze3d/pipeline/RenderPipeline$Snippet;", ordinal = 7), require = 1)
    private static RenderPipeline.Snippet cinematicwheel$declareTerrainFade(RenderPipeline.Builder builder) {
        RenderPipeline.Snippet snippet = builder.withUniform("CwPlayerFadePos", UniformType.VEC4)
                .withUniform("CwFadeParams", UniformType.VEC4).buildSnippet();
        LoggerFactory.getLogger("cinematicwheel-terrain").info("[CW] Actual 1.21.5 terrain snippet declares both VEC4 uniforms");
        return snippet;
    }
}
*///?}
