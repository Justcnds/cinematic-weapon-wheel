package io.github.justcnds.cinematicwheel.client.mixin.compat.iris;

//? if >= 26.1 {
import net.minecraft.util.Mth;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;
import net.irisshaders.iris.pipeline.transform.TransformPatcher;
import net.irisshaders.iris.samplers.ProgramSamplers;
import net.irisshaders.iris.targets.ColorAttachmentPlan;
import net.irisshaders.iris.uniforms.CameraUniforms;
import net.irisshaders.iris.uniforms.buffer.DrawUniforms;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hooks Iris's TransformPatcher.patchProgram at HEAD (right before Vulkan/GL UBO & varying lowering)
 * to inject zero-overhead Bayer 4x4 screen-door transparency into terrain shaders (non-shadow only).
 * Registers cwPlayerFadePos & cwFadeParams directly on DrawUniforms so Vulkan UBO packing always includes them.
 */
@Mixin(value = TransformPatcher.class, remap = false)
public abstract class IrisTransformPatcherMixin {
    @Unique
    private static final Logger CW_LOG = LoggerFactory.getLogger("cinematicwheel-iris");
    @Unique
    private static final Pattern CW_VOID_MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\([^)]*\\)\\s*\\{");
    @Unique
    private static final Pattern CW_VERT_INIT = Pattern.compile("_vert_init\\s*\\(\\s*\\)\\s*;");
    @Unique
    private static final Vector4f CW_PLAYER_FADE_POS = new Vector4f();
    @Unique
    private static final Vector4f CW_FADE_PARAMS = new Vector4f(0.20f, 1.4f, 5.5f, 0.0f);
    @Unique
    private static double cwSmoothedFeetY = Double.NaN;
    @Unique
    private static long cwLastFeetNanos = System.nanoTime();

    @Unique
    private static final String CW_FRAG_DECLS =
            "\nin vec3 cw_relPos;\n"
            + "uniform vec4 cwPlayerFadePos;\n"
            + "uniform vec4 cwFadeParams;\n";

    @Unique
    private static final String CW_FRAG_DITHER_BODY =
            "\n    if (cwPlayerFadePos.w > 0.005) {\n"
            + "        float cw_camDist = length(cw_relPos);\n"
            + "        float cw_alpha = 1.0;\n"
            + "        float cw_relY = cw_relPos.y - cwPlayerFadePos.y;\n"
            + "        if (cw_relY > 0.001) {\n"
            + "            float cw_yFactor = smoothstep(0.0, 0.55, cw_relY);\n"
            + "            vec3 cw_pCenter = cwPlayerFadePos.xyz + vec3(0.0, 1.0, 0.0);\n"
            + "            float cw_d = min(length(cw_relPos - cw_pCenter), cw_camDist);\n"
            + "            float cw_t = clamp((cw_d - cwFadeParams.y) / max(0.001, cwFadeParams.z - cwFadeParams.y), 0.0, 1.0);\n"
            + "            float cw_smooth = cw_t * cw_t * (3.0 - 2.0 * cw_t);\n"
            + "            cw_alpha = mix(1.0, mix(cwFadeParams.x, 1.0, cw_smooth), cwPlayerFadePos.w * cw_yFactor);\n"
            + "        }\n"
            + "        float cw_camClip = 1.0 - smoothstep(0.45, 1.15, cw_camDist);\n"
            + "        if (cw_camClip > 0.001) {\n"
            + "            cw_alpha = min(cw_alpha, mix(1.0, 0.0, cwPlayerFadePos.w * cw_camClip));\n"
            + "        }\n"
            + "        if (cw_alpha < 0.995) {\n"
            + "            float cw_ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));\n"
            + "            if (cw_alpha < cw_ign) discard;\n"
            + "        }\n"
            + "    }\n";

    @Unique
    private static boolean isTargetTerrainProgram(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains("shadow") || lower.contains("dh_") || lower.contains("hand")
                || lower.contains("sky") || lower.contains("cloud") || lower.contains("particle")
                || lower.contains("composite") || lower.contains("deferred") || lower.contains("final")
                || lower.contains("entity") || lower.contains("entities")) {
            return false;
        }
        return lower.contains("terrain") || lower.contains("water") || lower.contains("block");
    }

    @Unique
    private static void ensureUniformsRegistered(DrawUniforms uniforms) {
        if (uniforms == null) return;
        if (!uniforms.isRegistered("cwPlayerFadePos")) {
            uniforms.uniform4f(UniformUpdateFrequency.PER_FRAME, "cwPlayerFadePos", () -> {
                WheelConfig cfg = WheelConfig.get();
                float p = WheelState.getEasedProgress();
                Minecraft mc = Minecraft.getInstance();
                if (!cfg.enableNearbyFade || p <= 0.005f || mc.player == null) {
                    cwSmoothedFeetY = Double.NaN;
                    cwLastFeetNanos = System.nanoTime();
                    return CW_PLAYER_FADE_POS.set(0.0f, 0.0f, 0.0f, 0.0f);
                }
                Vector3d camPos = CameraUniforms.getUnshiftedCameraPosition();
                float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
                Vec3 playerPos = mc.player.getPosition(pt);
                long now = System.nanoTime();
                double dt = Math.min(0.05, Math.max(0.0, (now - cwLastFeetNanos) * 1e-9));
                cwLastFeetNanos = now;
                if (Double.isNaN(cwSmoothedFeetY) || Math.abs(playerPos.y - cwSmoothedFeetY) > 12.0) {
                    cwSmoothedFeetY = playerPos.y;
                } else {
                    double k = 1.0 - Math.exp(-dt * 4.2);
                    cwSmoothedFeetY += (playerPos.y - cwSmoothedFeetY) * k;
                }
                return CW_PLAYER_FADE_POS.set(
                        (float) (playerPos.x - camPos.x),
                        (float) (cwSmoothedFeetY - camPos.y),
                        (float) (playerPos.z - camPos.z),
                        p
                );
            });
        }
        if (!uniforms.isRegistered("cwFadeParams")) {
            uniforms.uniform4f(UniformUpdateFrequency.PER_FRAME, "cwFadeParams", () -> {
                WheelConfig cfg = WheelConfig.get();
                float minAlpha = WheelState.clampCompat(cfg.nearbyEntityMinAlpha, 0.05f, 1.0f);
                float nearDist = 1.4f;
                float farDist = Math.max(nearDist + 0.5f, cfg.nearbyFadeRadius);
                return CW_FADE_PARAMS.set(minAlpha, nearDist, farDist, 0.0f);
            });
        }
    }

    @Inject(method = "patchProgram", at = @At("HEAD"), remap = false)
    private static void cinematicwheel$injectTerrainDitherAtPatchProgram(
            String name,
            Map<PatchShaderType, String> sources,
            ProgramSamplers samplers,
            DrawUniforms uniforms,
            ColorAttachmentPlan.Program plan,
            CallbackInfoReturnable<?> cir
    ) {
        if (!isTargetTerrainProgram(name) || sources == null) return;
        if (sources.get(PatchShaderType.GEOMETRY) != null
                || sources.get(PatchShaderType.TESS_CONTROL) != null
                || sources.get(PatchShaderType.TESS_EVAL) != null) {
            CW_LOG.info("[CW] Skip {} (geom/tess present)", name);
            return;
        }
        String vsh = sources.get(PatchShaderType.VERTEX);
        String fsh = sources.get(PatchShaderType.FRAGMENT);
        if (vsh == null || fsh == null) return;
        if (vsh.contains("cw_relPos") || fsh.contains("cw_relPos")) return;

        Matcher vMain = CW_VOID_MAIN.matcher(vsh);
        Matcher fMain = CW_VOID_MAIN.matcher(fsh);
        if (!vMain.find() || !fMain.find()) {
            CW_LOG.info("[CW] Skip {} (no void main)", name);
            return;
        }

        String patchedVsh = null;
        if (vsh.contains("_vert_position")
                && vsh.contains("iris_RegionOffset")
                && vsh.contains("u_CameraOffset")) {
            int vDeclPos = vMain.start();
            String vshWithDecl = vsh.substring(0, vDeclPos) + "\nout vec3 cw_relPos;\n" + vsh.substring(vDeclPos);
            String chunkExpr = vsh.contains("_get_draw_translation")
                    ? "_get_draw_translation(_draw_id)"
                    : (vsh.contains("_draw_id")
                            ? "(vec3((uvec3(_draw_id) >> uvec3(5u, 0u, 2u)) & uvec3(7u, 3u, 7u)) * 16.0)"
                            : "vec3(0.0)");
            String assignStmt = "\n    cw_relPos = (_vert_position + iris_RegionOffset + " + chunkExpr + ") - u_CameraOffset;\n";

            Matcher shiftedInit = CW_VERT_INIT.matcher(vshWithDecl);
            if (shiftedInit.find(vDeclPos)) {
                int afterInit = shiftedInit.end();
                patchedVsh = vshWithDecl.substring(0, afterInit) + assignStmt + vshWithDecl.substring(afterInit);
            } else {
                // Fallback: inject right before the closing brace of void main()
                Matcher mainAgain = CW_VOID_MAIN.matcher(vshWithDecl);
                if (mainAgain.find()) {
                    int mainClose = findMatchingBrace(vshWithDecl, mainAgain.end() - 1);
                    if (mainClose > mainAgain.end()) {
                        patchedVsh = vshWithDecl.substring(0, mainClose) + assignStmt + vshWithDecl.substring(mainClose);
                    }
                }
            }
        } else if (vsh.contains("iris_Pos") && vsh.contains("iris_ChunkOffset")) {
            int vDeclPos = vMain.start();
            String vshWithDecl = vsh.substring(0, vDeclPos) + "\nout vec3 cw_relPos;\n" + vsh.substring(vDeclPos);
            Matcher vMain2 = CW_VOID_MAIN.matcher(vshWithDecl);
            if (vMain2.find()) {
                patchedVsh = vshWithDecl.substring(0, vMain2.end())
                        + "\n    cw_relPos = iris_Pos + iris_ChunkOffset;\n"
                        + vshWithDecl.substring(vMain2.end());
            }
        }

        if (patchedVsh == null) {
            CW_LOG.info("[CW] Skip {} (unrecognized vertex pos symbols; hasInit={}, hasVertPos={}, hasRegion={}, hasCamOff={})",
                    name, vsh.contains("_vert_init"), vsh.contains("_vert_position"),
                    vsh.contains("iris_RegionOffset"), vsh.contains("u_CameraOffset"));
            return;
        }

        String patchedFsh = fsh.substring(0, fMain.start())
                + CW_FRAG_DECLS
                + fsh.substring(fMain.start(), fMain.end())
                + CW_FRAG_DITHER_BODY
                + fsh.substring(fMain.end());

        try {
            ensureUniformsRegistered(uniforms);
            sources.put(PatchShaderType.VERTEX, patchedVsh);
            sources.put(PatchShaderType.FRAGMENT, patchedFsh);
            CW_LOG.info("[CW] Injected Bayer 4x4 terrain fade into Iris program: {} (uniforms registered={})",
                    name, uniforms != null && uniforms.isRegistered("cwPlayerFadePos"));
        } catch (Throwable t) {
            CW_LOG.warn("[CW] Failed to inject terrain fade into {}: {}", name, t.toString());
        }
    }

    @Unique
    private static int findMatchingBrace(String src, int openBraceIdx) {
        int depth = 0;
        for (int i = openBraceIdx; i < src.length(); i++) {
            char c = src.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }
}
//?}
