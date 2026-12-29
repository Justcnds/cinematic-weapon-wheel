package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 1.21.8 {
//? if >= 26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
*///?}
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(PostPass.class)
public interface PostPassAccessor {
    @Accessor("customUniforms")
    Map<String, GpuBuffer> cinematicwheel$getCustomUniforms();
}
//?}
