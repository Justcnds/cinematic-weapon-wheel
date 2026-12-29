package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 1.21.8 || <= 1.21.1 {
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(PostChain.class)
public interface PostChainAccessor {
    @Accessor("passes")
    List<PostPass> cinematicwheel$getPasses();
}
//?}
