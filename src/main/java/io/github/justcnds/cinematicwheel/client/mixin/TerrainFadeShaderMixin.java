package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 26.3 {
import com.google.common.collect.ImmutableMap;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.injection.Redirect;
//?} elif >= 1.21.5 {
/*import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.shaders.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.apache.commons.io.IOUtils;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.io.Reader;
import java.util.Map;
*///?} elif >= 1.21.3 {
/*import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.shaders.CompiledShader;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.apache.commons.io.IOUtils;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.io.Reader;
import java.util.Map;
*///?} else {
/*import com.mojang.blaze3d.shaders.Program;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
*///?}
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Injects zero-overhead IGN screen-door terrain fade into BOTH:
 * 1) Sodium's non-shader terrain shaders (sodium:blocks/block_layer_opaque + sodium:globals.glsl)
 * 2) Vanilla MC terrain shaders (ShaderManager on >=1.21.3, Program on <=1.21.1)
 */
//? if >= 1.21.3 {
@Mixin(ShaderManager.class)
//?} else {
/*@Mixin(Program.class)
*///?}
public abstract class TerrainFadeShaderMixin {
    @Unique
    private static final Logger CW_LOG = LoggerFactory.getLogger("cinematicwheel-terrain");
    @Unique
    private static final Pattern CW_VOID_MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\([^)]*\\)\\s*\\{");

    @Unique
    private static String buildDitherBody(String relPosVar, String fadePosUniform, String fadeParamsUniform) {
        return "\n    if (" + fadePosUniform + ".w > 0.005) {\n"
                + "        float cw_camDist = length(" + relPosVar + ");\n"
                + "        float cw_alpha = 1.0;\n"
                + "        float cw_relY = " + relPosVar + ".y - " + fadePosUniform + ".y;\n"
                + "        if (cw_relY > 0.001) {\n"
                + "            float cw_yFactor = smoothstep(0.0, 0.55, cw_relY);\n"
                + "            vec3 cw_pCenter = " + fadePosUniform + ".xyz + vec3(0.0, 1.0, 0.0);\n"
                + "            float cw_d = min(length(" + relPosVar + " - cw_pCenter), cw_camDist);\n"
                + "            float cw_t = clamp((cw_d - " + fadeParamsUniform + ".y) / max(0.001, " + fadeParamsUniform + ".z - " + fadeParamsUniform + ".y), 0.0, 1.0);\n"
                + "            float cw_smooth = cw_t * cw_t * (3.0 - 2.0 * cw_t);\n"
                + "            cw_alpha = mix(1.0, mix(" + fadeParamsUniform + ".x, 1.0, cw_smooth), " + fadePosUniform + ".w * cw_yFactor);\n"
                + "        }\n"
                + "        float cw_camClip = 1.0 - smoothstep(0.45, 1.15, cw_camDist);\n"
                + "        if (cw_camClip > 0.001) {\n"
                + "            cw_alpha = min(cw_alpha, mix(1.0, 0.0, " + fadePosUniform + ".w * cw_camClip));\n"
                + "        }\n"
                + "        if (cw_alpha < 0.995) {\n"
                + "            float cw_ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));\n"
                + "            if (cw_alpha < cw_ign) discard;\n"
                + "        }\n"
                + "    }\n";
    }

    //? if >= 26.3 {
    @Redirect(
            method = "loadInclude",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;")
    )
    private static String cinematicwheel$patchTerrainGlobalsInclude(
            Resource resource,
            Identifier id,
            Resource originalResource,
            ImmutableMap.Builder<?, ?> builder
    ) throws IOException {
        String src = resource.readAllAsString();
        String ns = id.getNamespace();
        String path = id.getPath();

        if ("sodium".equals(ns) && (path.equals("globals.glsl") || path.endsWith("/globals.glsl")) && !src.contains("u_CwPlayerFadePos")) {
            int closeIdx = src.lastIndexOf("};");
            if (closeIdx > 0) {
                CW_LOG.info("[CW] Patched Sodium globals.glsl for non-shader terrain fade");
                return src.substring(0, closeIdx)
                        + "    vec4 u_CwPlayerFadePos;\n"
                        + "    vec4 u_CwFadeParams;\n"
                        + src.substring(closeIdx);
            }
        } else if ("minecraft".equals(ns) && (path.equals("globals.glsl") || path.endsWith("/globals.glsl")) && !src.contains("CwPlayerFadePos")) {
            int closeIdx = src.lastIndexOf("};");
            if (closeIdx > 0) {
                CW_LOG.info("[CW] Patched Vanilla globals.glsl for non-shader terrain fade");
                return src.substring(0, closeIdx)
                        + "    vec4 CwPlayerFadePos;\n"
                        + "    vec4 CwFadeParams;\n"
                        + src.substring(closeIdx);
            }
        }
        return src;
    }

    @Redirect(
            method = "loadShader",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;")
    )
    private static String cinematicwheel$patchTerrainShaderSource(
            Resource resource,
            Identifier id,
            Resource originalResource,
            ShaderType shaderType,
            ImmutableMap.Builder<?, String> builder
    ) throws IOException {
        String src = resource.readAllAsString();
        boolean isVertex = (shaderType == ShaderType.VERTEX);
        boolean isFragment = (shaderType == ShaderType.FRAGMENT);
    //?} elif >= 1.21.5 {
    /*@Redirect(
            method = "loadShader",
            at = @At(value = "INVOKE", target = "Lorg/apache/commons/io/IOUtils;toString(Ljava/io/Reader;)Ljava/lang/String;")
    )
    private static String cinematicwheel$patchTerrainShaderSource(
            Reader reader,
            Identifier id,
            Resource originalResource,
            ShaderType shaderType,
            Map<Identifier, Resource> includes,
            ImmutableMap.Builder<?, String> builder
    ) throws IOException {
        String src = IOUtils.toString(reader);
        boolean isVertex = (shaderType == ShaderType.VERTEX);
        boolean isFragment = (shaderType == ShaderType.FRAGMENT);
    *///?} elif >= 1.21.3 {
    /*@Redirect(
            method = "loadShader",
            at = @At(value = "INVOKE", target = "Lorg/apache/commons/io/IOUtils;toString(Ljava/io/Reader;)Ljava/lang/String;")
    )
    private static String cinematicwheel$patchTerrainShaderSource(
            Reader reader,
            Identifier id,
            Resource originalResource,
            CompiledShader.Type shaderType,
            Map<Identifier, Resource> includes,
            ImmutableMap.Builder<?, String> builder
    ) throws IOException {
        String src = IOUtils.toString(reader);
        boolean isVertex = (shaderType == CompiledShader.Type.VERTEX);
        boolean isFragment = (shaderType == CompiledShader.Type.FRAGMENT);
    *///?}
    //? if >= 1.21.3 {
        String ns = id.getNamespace();
        String path = id.getPath();

        // 1) Sodium non-shader terrain shaders
        if ("sodium".equals(ns) && path.contains("block_layer_opaque")) {
            if (isVertex && !src.contains("v_CwRelPos")) {
                String markerDecl = "layout(location = 3) out float v_fadeFactor;";
                String markerPos = "vec3 position = (_vert_position + translation) - u_CameraOffset;";
                if (src.contains(markerDecl) && src.contains(markerPos)) {
                    src = src.replace(markerDecl, markerDecl + "\nlayout(location = 9) out vec3 v_CwRelPos;");
                    src = src.replace(markerPos, markerPos + "\n    v_CwRelPos = position;");
                    CW_LOG.info("[CW] Patched Sodium block_layer_opaque.vsh for terrain fade");
                }
            } else if (isFragment && !src.contains("v_CwRelPos")) {
                String markerDecl = "layout(location = 3) in float v_fadeFactor;";
                if (src.contains(markerDecl)) {
                    src = src.replace(markerDecl, markerDecl + "\nlayout(location = 9) in vec3 v_CwRelPos;");
                    Matcher m = CW_VOID_MAIN.matcher(src);
                    if (m.find()) {
                        src = src.substring(0, m.end())
                                + buildDitherBody("v_CwRelPos", "u_CwPlayerFadePos", "u_CwFadeParams")
                                + src.substring(m.end());
                        CW_LOG.info("[CW] Patched Sodium block_layer_opaque.fsh for terrain fade");
                    }
                }
            }
            return src;
        }

        //? if >= 1.21.11 && < 26.1 {
        /*if ("minecraft".equals(ns) && (path.endsWith("/terrain.vsh") || path.endsWith("/terrain.fsh")) && src.contains("#version 330") && !src.contains("cwRelPos")) {
            String exactMarker = "vec3 pos = " + "Pos" + "ition + (Chunk" + "Pos" + "ition - CameraBlock" + "Pos" + ") + Camera" + "Offset;";
            if (isVertex && src.contains(("out vec2 " + "texCoord0;")) && src.contains(exactMarker)) {
                src = src.replace(("out vec2 " + "texCoord0;"), ("out vec2 " + "texCoord0;\n") + "out vec3 " + "cwRelPos;");
                src = src.replace(exactMarker, exactMarker + "\n    cwRelPos = pos;");
                CW_LOG.info("[CW] Patched actual 1.21.11 GLSL330 terrain vertex chunk-camera");
            } else if (isFragment && src.contains(("in vec2 " + "texCoord0;"))) {
                Matcher match = CW_VOID_MAIN.matcher(src);
                if (match.find()) {
                    String decls = "in vec3 " + "cwRelPos;\n\n";
                    src = src.substring(0, match.start()) + decls + src.substring(match.start(), match.end()) + buildDitherBody("cwRelPos", "CwPlayerFadePos", "CwFadeParams") + src.substring(match.end());
                    CW_LOG.info("[CW] Patched actual 1.21.11 GLSL330 terrain fragment dither");
                }
            }
        }
        *///?} elif >= 1.21.10 && <= 1.21.10 {
        /*if ("minecraft".equals(ns) && (path.endsWith("/terrain.vsh") || path.endsWith("/terrain.fsh")) && src.contains("#version 330") && !src.contains("cwRelPos")) {
            if (isVertex && src.contains(("out vec2 " + "texCoord0;")) && src.contains("vec3 pos = Position + ModelOffset;")) {
                src = src.replace(("out vec2 " + "texCoord0;"), ("out vec2 " + "texCoord0;\n") + "out vec3 " + "cwRelPos;");
                src = src.replace("vec3 pos = Position + ModelOffset;", "vec3 pos = Position + ModelOffset;\n    cwRelPos = pos;");
                CW_LOG.info("[CW] Patched actual 1.21.10 GLSL330 terrain vertex ModelOffset");
            } else if (isFragment && src.contains(("in vec2 " + "texCoord0;"))) {
                src = src.replace("#version 330", "#version 330\n#moj_import <minecraft:globals.glsl>");
                Matcher match = CW_VOID_MAIN.matcher(src);
                if (match.find()) {
                    String decls = "in vec3 " + "cwRelPos;\n\n";
                    src = src.substring(0, match.start()) + decls + src.substring(match.start(), match.end()) + buildDitherBody("cwRelPos", "CwPlayerFadePos", "CwFadeParams") + src.substring(match.end());
                    CW_LOG.info("[CW] Patched actual 1.21.10 GLSL330 terrain fragment dither");
                }
            }
        }
        *///?} elif <= 1.21.5 || (>= 1.21.8 && <= 1.21.8) {
        // Exact GLSL150 ModelOffset pair (1.21.3–1.21.5 and exact 1.21.8) core/terrain pair. Do not use layout locations.
        if ("minecraft".equals(ns) && (path.endsWith("/terrain.vsh") || path.endsWith("/terrain.fsh")) && src.contains("#version 150") && !src.contains("cwRelPos")) {
            if (isVertex && src.contains(("out vec2 " + "texCoord0;")) && src.contains("vec3 pos = Position + ModelOffset;")) {
                src = src.replace(("out vec2 " + "texCoord0;"), ("out vec2 " + "texCoord0;\n") + "out vec3 " + "cwRelPos;");
                src = src.replace("vec3 pos = Position + ModelOffset;", "vec3 pos = Position + ModelOffset;\n    cwRelPos = pos;");
                CW_LOG.info("[CW] Patched actual 1.21.3 GLSL150 terrain vertex ModelOffset");
            } else if (isFragment && src.contains(("in vec2 " + "texCoord0;"))) {
                //? if >= 1.21.8 && <= 1.21.8 {
                /*src = src.replace("#version 150", "#version 150\n#moj_import <minecraft:globals.glsl>");
                *///?}
                Matcher m = CW_VOID_MAIN.matcher(src);
                if (m.find()) {
                    //? if >= 1.21.8 && <= 1.21.8 {
                    /*String decls = "in vec3 " + "cwRelPos;\n\n";
                    *///?} else {
                    String decls = "uniform vec4 CwPlayerFadePos;\nuniform vec4 CwFadeParams;\nin vec3 " + "cwRelPos;\n\n";
                    //?}
                    src = src.substring(0, m.start()) + decls + src.substring(m.start(), m.end())
                            + buildDitherBody("cwRelPos", "CwPlayerFadePos", "CwFadeParams") + src.substring(m.end());
                    CW_LOG.info("[CW] Patched actual 1.21.3 GLSL150 terrain fragment dither");
                }
            }
        }
        //?} else {
        // 2) Vanilla MC 26.4 terrain shaders
        if ("minecraft".equals(ns) && path.endsWith("/terrain.vsh") || ("minecraft".equals(ns) && path.endsWith("/terrain.fsh"))) {
            if (isVertex && !src.contains("cwRelPos")) {
                String markerDecl = "layout(location = 4) out float chunkVisibility;";
                String markerPos = "vec3 pos = vertexData.position + (ChunkPosition - CameraBlockPos) + CameraOffset;";
                if (src.contains(markerDecl) && src.contains(markerPos)) {
                    src = src.replace(markerDecl, markerDecl + "\nlayout(location = 9) out vec3 cwRelPos;");
                    src = src.replace(markerPos, markerPos + "\n    cwRelPos = pos;");
                    CW_LOG.info("[CW] Patched Vanilla terrain.vsh for terrain fade");
                }
            } else if (isFragment && !src.contains("cwRelPos")) {
                String markerDecl = "layout(location = 4) in float chunkVisibility;";
                if (src.contains(markerDecl)) {
                    src = src.replace(markerDecl, markerDecl + "\nlayout(location = 9) in vec3 cwRelPos;");
                    Matcher m = CW_VOID_MAIN.matcher(src);
                    if (m.find()) {
                        src = src.substring(0, m.end())
                                + buildDitherBody("cwRelPos", "CwPlayerFadePos", "CwFadeParams")
                                + src.substring(m.end());
                        CW_LOG.info("[CW] Patched Vanilla terrain.fsh for terrain fade");
                    }
                }
            }
        }
        //?}
        return src;
    }

    //? if <= 1.21.4 {
    /*// Real program links are complete before setupUniforms; register only the
    // two active uniforms in the normal vanilla list (no foreign GL state).
    @Redirect(method = "linkProgram", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/CompiledShaderProgram;setupUniforms(Ljava/util/List;Ljava/util/List;)V"), require = 1)
    private static void cinematicwheel$registerClassicTerrainUniforms(
            net.minecraft.client.renderer.CompiledShaderProgram linked,
            java.util.List<net.minecraft.client.renderer.ShaderProgramConfig.Uniform> uniforms,
            java.util.List<net.minecraft.client.renderer.ShaderProgramConfig.Sampler> samplers,
            net.minecraft.client.renderer.ShaderProgram original,
            net.minecraft.client.renderer.ShaderProgramConfig config,
            com.mojang.blaze3d.shaders.CompiledShader vertex,
            com.mojang.blaze3d.shaders.CompiledShader fragment) {
        if ("minecraft:core/terrain".equals(config.vertex().toString()) && "minecraft:core/terrain".equals(config.fragment().toString())) {
            int posLocation = com.mojang.blaze3d.shaders.Uniform.glGetUniformLocation(linked.getProgramId(), "CwPlayerFadePos");
            int paramsLocation = com.mojang.blaze3d.shaders.Uniform.glGetUniformLocation(linked.getProgramId(), "CwFadeParams");
            if (posLocation >= 0 && paramsLocation >= 0) {
                var extended = new java.util.ArrayList<>(uniforms);
                if (extended.stream().noneMatch(u -> u.name().equals("CwPlayerFadePos"))) extended.add(new net.minecraft.client.renderer.ShaderProgramConfig.Uniform("CwPlayerFadePos", "float", 4, java.util.List.of(0f, 0f, 0f, 0f)));
                if (extended.stream().noneMatch(u -> u.name().equals("CwFadeParams"))) extended.add(new net.minecraft.client.renderer.ShaderProgramConfig.Uniform("CwFadeParams", "float", 4, java.util.List.of(1f, 1.4f, 5.5f, 0f)));
                linked.setupUniforms(extended, samplers);
                CW_LOG.info("[CW] Actual 1.21.3 terrain active GL uniforms registered {} locations {}/{}", original, posLocation, paramsLocation);
                return;
            }
        }
        linked.setupUniforms(uniforms, samplers);
    }
    *///?}
    //?} else {
    /*@Unique
    private static boolean cw$isChunkShader(String name) {
        if (name == null) return false;
        return name.endsWith("rendertype_solid")
                || name.endsWith("rendertype_cutout")
                || name.endsWith("rendertype_cutout_mipped")
                || name.endsWith("rendertype_translucent");
    }

    @ModifyVariable(method = "compileShaderInternal", at = @At("HEAD"), argsOnly = true)
    private static InputStream cinematicwheel$patchChunkShaders(
            InputStream stream,
            Program.Type type,
            String name
    ) {
        if (!cw$isChunkShader(name) || stream == null) {
            return stream;
        }
        try {
            byte[] raw = stream.readAllBytes();
            String src = new String(raw, StandardCharsets.UTF_8);
            if (type == Program.Type.VERTEX && !src.contains("cwRelPos") && src.contains("vec3 pos = Position + ChunkOffset;")) {
                Matcher m = CW_VOID_MAIN.matcher(src);
                if (m.find()) {
                    // Keep the classic GLSL150 varying separate from cross-node SC literal substitutions.
                    src = src.substring(0, m.start()) + ("out vec3 " + "cwRelPos;\n\n") + src.substring(m.start());
                    src = src.replace("vec3 pos = Position + ChunkOffset;", "vec3 pos = Position + ChunkOffset;\n    cwRelPos = pos;");
                    CW_LOG.info("[CW] Patched classic chunk vertex shader {} for terrain fade", name);
                    return new ByteArrayInputStream(src.getBytes(StandardCharsets.UTF_8));
                }
            } else if (type == Program.Type.FRAGMENT && !src.contains("cwRelPos")) {
                Matcher m = CW_VOID_MAIN.matcher(src);
                if (m.find()) {
                    String decls = "uniform vec4 CwPlayerFadePos;\nuniform vec4 CwFadeParams;\nin vec3 " + "cwRelPos;\n\n";
                    src = src.substring(0, m.start()) + decls + src.substring(m.start(), m.end())
                            + buildDitherBody("cwRelPos", "CwPlayerFadePos", "CwFadeParams") + src.substring(m.end());
                    CW_LOG.info("[CW] Patched classic chunk fragment shader {} for terrain fade", name);
                    return new ByteArrayInputStream(src.getBytes(StandardCharsets.UTF_8));
                }
            }
            return new ByteArrayInputStream(raw);
        } catch (IOException e) {
            return stream;
        }
    }
    *///?}

    //? if >= 1.21.8 && <= 1.21.10 {
    /*@Redirect(method = "loadShader", at = @At(value = "INVOKE",target = "Ljava/lang/String;join(Ljava/lang/CharSequence;Ljava/lang/Iterable;)Ljava/lang/String;"),require = 1)
    private static String cinematicwheel$append1218GlobalsAfterImports(CharSequence delimiter, Iterable<? extends CharSequence> parts) {
        String src = String.join(delimiter, parts);
        String begin = "layout(std140) uniform Globals {";
        int start = src.indexOf(begin);
        if (start < 0) return src;
        int end = src.indexOf("};", start);
        if (end < 0) return src;
        String block = src.substring(start,end);
        if (block.contains("CwPlayerFadePos")) return src;
        if (!block.contains("vec2 ScreenSize;") || !block.contains("float GlintAlpha;")
                || !block.contains("float GameTime;") || !block.contains("int MenuBlurRadius;")) return src;
        if (src.contains("cwRelPos")) CW_LOG.info("[CW] Actual 1.21.8 terrain imports Globals std140 fade extension");
        return src.substring(0,end)+"    vec4 CwPlayerFadePos;\n    vec4 CwFadeParams;\n"+src.substring(end);
    }
    *///?}

    //? if >= 1.21.11 && < 26.3 {
    /*@Redirect(method = "loadShader",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;join(Ljava/lang/CharSequence;Ljava/lang/Iterable;)Ljava/lang/String;"),
            require = 1)
    private static String cinematicwheel$append262VanillaGlobalsAfterImports(CharSequence delimiter, Iterable<? extends CharSequence> chunks) {
        String src = String.join(delimiter, chunks);
        String begin = "layout(std140) uniform Globals {";
        int start = src.indexOf(begin);
        if (start < 0) return src;
        int end = src.indexOf("};", start);
        if (end < 0) return src;
        String block = src.substring(start, end);
        if (block.contains("vec4 CwPlayerFadePos;")) return src;
        if (!block.contains("ivec3 CameraBlockPos;") || !block.contains("vec3 CameraOffset;")
                || !block.contains("vec2 ScreenSize;") || !block.contains("float GlintAlpha;")
                || !block.contains("float GameTime;") || !block.contains("int MenuBlurRadius;")
                || !block.contains("int UseRgss;")) return src;
        if (src.contains("cwRelPos")) CW_LOG.info("[CW] Patched Vanilla 26.2 Globals after imports for terrain fade");
        return src.substring(0, end) + "    vec4 CwPlayerFadePos;\n    vec4 CwFadeParams;\n" + src.substring(end);
    }
    *///?}
}
