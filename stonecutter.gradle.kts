plugins {
    id("dev.kikugie.stonecutter")
    id("net.fabricmc.fabric-loom") version "1.20-SNAPSHOT" apply false
    id("net.fabricmc.fabric-loom-remap") version "1.20-SNAPSHOT" apply false
    id("net.neoforged.moddev") version "2.0.152" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.152" apply false
}

stonecutter active "26.4-fabric" /* [SC] DO NOT EDIT */

stonecutter parameters {
    val loader = node.metadata.project.substringAfterLast('-')
    constants.match(loader, "fabric", "neoforge", "forge")

    // Official 26.3 terrain vertex consumes Position directly; 26.4 decodes vertexData.
    // Keep the exact paired varying declaration/assignment active on both stages.
    replacements.string(current.version == "26.1" || current.version == "26.2" || current.version == "26.3") {
        replace("vec3 pos = vertexData.position + (ChunkPosition - CameraBlockPos) + CameraOffset;",
                "vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;")
    }

    // Exact official 26.2 named old rendering/GLSL ABI (not RenderPearl 26.3):
    // actual Globals layout starts two new vec4s at byte64, base UBO logical56.
    replacements.string(current.version == "26.2") {
        // Exact 26.2 ScreenEffectRenderer.submitBlockSprite(TextureAtlasSprite,PoseStack,SubmitNodeCollector,int).
        replace("Identifier texture,\n            float u0,\n            float u1,\n            float v0,\n            float v1,\n            PoseStack poseStack,",
                "net.minecraft.client.renderer.texture.TextureAtlasSprite texture,\n            PoseStack poseStack,")
        // Official 26.2 ItemInHandRenderer renamed method with the historical exact descriptor.
        replace("method = \"renderHandsWithItems\"", "method = \"submitHandsWithItems\"")
    }

    // The actual 26.1.2 and 26.2 official renderer have identical Globals/GLSL API.
    replacements.string(current.version == "26.1" || current.version == "26.2") {
        replace("Lcom/mojang/renderpearl/api/device/GpuDevice;createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;",
                "Lcom/mojang/blaze3d/systems/GpuDevice;createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/blaze3d/buffers/GpuBuffer;")
        replace("long gameTime,\n            float partialTick,\n            int menuBlurRadius,\n            Vec3 cameraPos,",
                "long gameTime,\n            net.minecraft.client.DeltaTracker partialTick,\n            int menuBlurRadius,\n            Vec3 cameraPos,")
        replace("private static final int CW_EXTRA_BYTES = 32;", "private static final int CW_EXTRA_BYTES = 40;")
        replace("layout(location = 4) out float chunkVisibility;", "out vec2 texCoord0;")
        replace("layout(location = 4) in float chunkVisibility;", "in vec2 texCoord0;")
        replace("layout(location = 9) out vec3 cwRelPos;", "out vec3 cwRelPos;")
        replace("layout(location = 9) in vec3 cwRelPos;", "in vec3 cwRelPos;")
    }

    replacements.string(current.version == "26.1") {
        // 26.1.2 GameRenderer still uses the official Minecraft-owned target.
        replace("RenderTarget target = this.mainRenderTarget;", "RenderTarget target = this.minecraft.getMainRenderTarget();")
        replace("Patched Vanilla 26.2 Globals after imports", "Patched Vanilla 26.1 Globals after imports")
    }

    // Automatic cross-era Mojang & Fabric API renames
    replacements.string(eval(current.version, "<26.1")) {
        // Restrict actual type tokens: broad inverse replacement also rewrote getGuiGraphics().
        replace("GuiGraphicsExtractor ", "GuiGraphics ")
        replace("GuiGraphicsExtractor;", "GuiGraphics;")
        // Only the actual historical level state classes move packages. OptionsRenderState does not.
        replace("net.minecraft.client.renderer.state.level.LevelRenderState", "net.minecraft.client.renderer.state.LevelRenderState")
        replace("net/minecraft/client/renderer/state/level/LevelRenderState", "net/minecraft/client/renderer/state/LevelRenderState")
        replace("net.minecraft.client.renderer.state.level.CameraRenderState", "net.minecraft.client.renderer.state.CameraRenderState")
        replace("net/minecraft/client/renderer/state/level/CameraRenderState", "net/minecraft/client/renderer/state/CameraRenderState")
        replace("net.minecraft.client.renderer.state.level.PlayerRenderState", "net.minecraft.client.renderer.state.PlayerRenderState")
        replace("net/minecraft/client/renderer/state/level/PlayerRenderState", "net/minecraft/client/renderer/state/PlayerRenderState")
        replace("net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState", "net.minecraft.client.renderer.state.FirstPersonHandsAndItemsRenderState")
        replace("net/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState", "net/minecraft/client/renderer/state/FirstPersonHandsAndItemsRenderState")
        replace("net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper", "net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper")
        replace("KeyMappingHelper.registerKeyMapping", "KeyBindingHelper.registerKeyBinding")
        replace("ScreenEvents.afterExtract", "ScreenEvents.afterRender")
        replace("original.extractRenderState(", "original.render(")
        replace("public void extractBackground(", "public void renderBackground(")
        replace("public void extractRenderState(", "public void render(")
        replace("super.extractRenderState(", "super.render(")
        replace("method = \"extractRenderState\"", "method = \"render\"")
        replace("graphics.item(", "graphics.renderItem(")
        replace("graphics.centeredText(", "graphics.drawCenteredString(")
        replace("net.minecraft.world.inventory.ContainerInput", "net.minecraft.world.inventory.ClickType")
        replace("ContainerInput.SWAP", "ClickType.SWAP")
        replace("handleContainerInput(", "handleInventoryMouseClick(")
        replace("PayloadTypeRegistry.serverboundPlay()", "PayloadTypeRegistry.playC2S()")
        replace("PayloadTypeRegistry.clientboundPlay()", "PayloadTypeRegistry.playS2C()")
    }

    replacements.string(eval(current.version, "<1.21.11")) {
        replace("net.minecraft.resources.Identifier", "net.minecraft.resources.ResourceLocation")
        replace("Identifier.tryParse", "ResourceLocation.tryParse")
        replace("final Identifier", "final ResourceLocation")
        replace("private static Identifier", "private static ResourceLocation")
        replace("Set<Identifier>", "Set<ResourceLocation>")
        replace("Map<Identifier", "Map<ResourceLocation")
        replace("Identifier[]", "ResourceLocation[]")
        replace("Identifier id", "ResourceLocation id")
        replace("Identifier tex", "ResourceLocation tex")
        replace("Identifier texture", "ResourceLocation texture")
        replace("(Identifier ", "(ResourceLocation ")
        replace("net.minecraft.client.renderer.rendertype.RenderTypes", "net.minecraft.client.renderer.RenderType")
        replace("RenderTypes.eyes(", "RenderType.eyes(")
    }

    replacements.string(eval(current.version, "<1.21.3")) {
        replace("BuiltInRegistries.ITEM.getValue(", "BuiltInRegistries.ITEM.get(")
    }

    if (eval(current.version, "<1.21")) {
        replacements.string(true) {
            replace("getDeltaTracker().getGameTimeDeltaPartialTick(true)", "getFrameTime()")
            replace("Identifier.fromNamespaceAndPath(", "new ResourceLocation(")
        }
    } else {
        replacements.string(eval(current.version, "<1.21.11")) {
            replace("Identifier.fromNamespaceAndPath(", "ResourceLocation.fromNamespaceAndPath(")
            replace("Identifier.parse(", "ResourceLocation.parse(")
        }
        replacements.string(eval(current.version, "<1.21.3")) {
            replace("getDeltaTracker().getGameTimeDeltaPartialTick(true)", "getTimer().getGameTimeDeltaPartialTick(true)")
        }
    }
}

stonecutter tasks {
    order("build")
}
