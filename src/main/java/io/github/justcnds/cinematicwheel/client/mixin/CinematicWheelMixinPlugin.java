package io.github.justcnds.cinematicwheel.client.mixin;

//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?} elif neoforge {
/*import net.neoforged.fml.loading.LoadingModList;
*///?} elif forge {
/*import net.minecraftforge.fml.loading.LoadingModList;
*///?}
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class CinematicWheelMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        //? if (fabric && >= 1.21.8) || (!fabric && > 1.20.4) {
        if (mixinClassName.endsWith("GuiHudHideMixin")) {
            return false;
        }
        //?}
        //? if fabric && >= 26.4 {
        if (mixinClassName.endsWith("LevelRenderSubmitMixin")) {
            return false;
        }
        //?}
        //? if < 26.1 {
        /*if (mixinClassName.endsWith("IrisTransformPatcherMixin")) {
            return false;
        }
        *///?}
        //? if < 1.21.8 {
        /*if (mixinClassName.endsWith("GlobalSettingsUniformMixin")
                || mixinClassName.endsWith("SodiumGlobalUniformsMixin")
                || mixinClassName.endsWith("PostPassAccessor")) {
            return false;
        }
        //? if >= 1.21.3 {
        if (mixinClassName.endsWith("PostChainAccessor")) {
            return false;
        }
        //?}
        *///?}
        //? if < 1.21.3 {
        /*if (mixinClassName.endsWith("RecipeBookScreenOverlayMixin")) {
            return false;
        }
        *///?}
        if (mixinClassName.contains(".compat.iris.")) {
            return isModLoaded("iris") || isModLoaded("oculus");
        }
        if (mixinClassName.endsWith("SodiumGlobalUniformsMixin")) {
            return isModLoaded("sodium") || isModLoaded("embeddium");
        }
        return true;
    }

    private static boolean isModLoaded(String modId) {
        //? if fabric {
        return FabricLoader.getInstance().isModLoaded(modId);
        //?} else {
        /*return LoadingModList.get() != null && LoadingModList.get().getModFileById(modId) != null;
        *///?}
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
