package io.github.justcnds.cinematicwheel.client.mixin;
//? if >= 1.21.8 && <= 1.21.10 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import net.minecraft.client.renderer.RenderPipelines;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderPipelines.class)
public abstract class TerrainFadeGlobalsPipelineMixin {
    @Redirect(method="<clinit>",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;buildSnippet()Lcom/mojang/blaze3d/pipeline/RenderPipeline$Snippet;",ordinal=5),require=1)
    private static RenderPipeline.Snippet cw$bindGlobalsInTerrain(RenderPipeline.Builder builder) {
        RenderPipeline.Snippet s=builder.withUniform("Globals",UniformType.UNIFORM_BUFFER).buildSnippet();
        LoggerFactory.getLogger("cinematicwheel-terrain").info("[CW] Actual 1.21.8 terrain pipeline declares Globals UBO");
        return s;
    }
}
*///?}
