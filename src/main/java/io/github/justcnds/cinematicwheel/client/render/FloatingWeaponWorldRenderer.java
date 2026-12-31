package io.github.justcnds.cinematicwheel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.justcnds.cinematicwheel.CinematicWheelMod;
import io.github.justcnds.cinematicwheel.client.state.RemoteWheelManager;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
//? if fabric && >= 26.4 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
//?}
//? if >= 1.21.10 {
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
//? if >= 1.21.4 {
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
//?} else {
/*import net.minecraft.client.renderer.entity.ItemRenderer;
*///?}
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Built-in 3D world-space orbiting weapon ring (horizontal Aurelion Sol style orbit).
 * Includes multi-layer additive HDR radial bloom halos (RenderTypes.eyes) behind each weapon,
 * with the selected weapon radiating the brightest halo + optional inner anamorphic star flare.
 * 100% vanilla OpenGL / Vulkan / Iris safe (zero custom pipeline crashes or hard square edges).
 */
public final class FloatingWeaponWorldRenderer {
    private static final Matrix4f ROT_MATRIX = new Matrix4f();

    public static final Identifier WEAPON_GLOW_TEX = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "textures/misc/weapon_glow.png"
    );
    public static final Identifier WEAPON_STAR_FLARE_TEX = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "textures/misc/weapon_star_flare.png"
    );
    private static final float SHAFT_DIAG = 0.70710678f;

    /**
     * Screen-space projected glow record consumed by BlurEffectMixin's Post-Iris wheel_glow PostChain,
     * using MainDepthSampler for strict hardware depth occlusion (blocked by player body/cape) and
     * true 3D item-silhouette contour bloom across Vanilla, Photon, Rethinking Voxels, Complementary, etc.
     */
    public record ProjectedWeaponGlow(
            float screenU,
            float screenVGl,
            float viewDist,
            float halfHeightNorm,
            float weaponHalfHeightNorm,
            float glowIntensity,
            float focus,
            float r,
            float g,
            float b,
            boolean enableStarFlare,
            float flarePulse
    ) {}

    public record ProjectedWeaponMotion(
            float screenU,
            float screenVGl,
            float viewDist,
            float weaponHalfHeightNorm,
            float velU,
            float velV
    ) {}

    private static final List<ProjectedWeaponGlow> PROJECTED_GLOWS = new ArrayList<>(16);
    private static final List<ProjectedWeaponMotion> PROJECTED_MOTIONS = new ArrayList<>(16);
    private static final Map<Integer, float[]> PREV_WEAPON_SCREEN = new HashMap<>(16);
    private static final Map<Integer, float[]> CUR_WEAPON_SCREEN = new HashMap<>(16);
    private static final Vector4f TEMP_CLIP = new Vector4f();

    private static long lastParticleNanos = 0L;

    private FloatingWeaponWorldRenderer() {}

    public static List<ProjectedWeaponGlow> getProjectedGlows() {
        return Collections.unmodifiableList(PROJECTED_GLOWS);
    }

    public static List<ProjectedWeaponMotion> getProjectedMotions() {
        return Collections.unmodifiableList(PROJECTED_MOTIONS);
    }

    //? if < 26.1 {
    /*private static Matrix4f actualWorldView;
    private static Matrix4f actualWorldProjection;

    public static void captureWorldMatrices(Matrix4f view, Matrix4f projection) {
        // These are the render function's live matrices; consume in the same pass.
        actualWorldView = view;
        actualWorldProjection = projection;
    }

    public static void clearWorldMatrices() {
        actualWorldView = null;
        actualWorldProjection = null;
    }
    *///?}

    public static void clearProjectedGlows() {
        PROJECTED_GLOWS.clear();
        PROJECTED_MOTIONS.clear();
        PREV_WEAPON_SCREEN.clear();
    }

    //? if fabric && >= 26.4 {
    public static void collectSubmits(LevelSubmitContext context) {
        collectSubmits(context.poseStack(), context.submitNodeCollector(), context.levelState());
    }
    //?}

    //? if >= 1.21.10 {
    public static void collectSubmits(PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState levelState) {
    //?} else {
    /*public static void collectSubmits(PoseStack poseStack, MultiBufferSource collector, Camera mainCam) {
    *///?}
        PROJECTED_GLOWS.clear();
        PROJECTED_MOTIONS.clear();
        CUR_WEAPON_SCREEN.clear();
        RemoteWheelManager.updateFrame();

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;

        WheelConfig cfg = WheelConfig.get();
        if (cfg.showOtherPlayersWheel) {
            //? if >= 1.21.10 {
            renderRemotePlayers(poseStack, collector, levelState, mc, cfg);
            //?} else {
            /*renderRemotePlayers(poseStack, collector, mainCam, mc, cfg);
            *///?}
        }

        float p = WheelState.getEasedProgress();
        float prevP = WheelState.getPrevEasedProgress();
        if (p <= 0.005f) {
            PREV_WEAPON_SCREEN.clear();
            return;
        }

        List<WheelState.WheelEntry> entries = WheelState.getEntries();
        if (entries.isEmpty()) return;

        float partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        //? if >= 1.21.10 {
        Vec3 camPos = levelState.cameraRenderState.pos;
        //?} else {
        /*Vec3 camPos = mainCam.getPosition();
        *///?}
        Vec3 playerPos = player.getPosition(partialTicks);

        double worldAnchorX = playerPos.x;
        double worldAnchorY = playerPos.y + WheelState.getSmoothedBbHeight(player.getBbHeight()) * cfg.weaponAnchorHeight;
        double worldAnchorZ = playerPos.z;

        double anchorX = worldAnchorX - camPos.x;
        double anchorY = worldAnchorY - camPos.y;
        double anchorZ = worldAnchorZ - camPos.z;

        //? if >= 26.1 {
        float camYawDeg = levelState.cameraRenderState.yRot;
        float camPitchDeg = levelState.cameraRenderState.xRot;
        //?} elif >= 1.21.11 {
        /*net.minecraft.client.Camera mainCam = mc.gameRenderer.getMainCamera();
        float camYawDeg = mainCam.yRot();
        float camPitchDeg = mainCam.xRot();
        *///?} elif >= 1.21.10 {
        /*net.minecraft.client.Camera mainCam = mc.gameRenderer.getMainCamera();
        float camYawDeg = mainCam.getYRot();
        float camPitchDeg = mainCam.getXRot();
        *///?} else {
        /*float camYawDeg = mainCam.getYRot();
        float camPitchDeg = mainCam.getXRot();
        *///?}
        // Strip mouse-look horizontal sway so moving the mouse left/right creates true 3D parallax
        // instead of dragging the weapon ring around the player!
        float ringYawDeg = camYawDeg - WheelState.getCameraYawOffset() * p;
        double yawRad = Math.toRadians(ringYawDeg);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);

        int count = entries.size();
        float baseAngle = WheelState.getDisplayAngleRadians();

        float radius = cfg.weaponOrbitRadius * (0.22f + 0.78f * p);
        double timeSec = System.nanoTime() / 1_000_000_000.0;
        boolean transitioning = Math.abs(p - prevP) > 0.004f && p > 0.05f && p < 0.88f;

        long nowNanos = System.nanoTime();
        boolean emitParticles = cfg.enableWheelParticles && transitioning && (nowNanos - lastParticleNanos) >= 90_000_000L;
        if (emitParticles) {
            lastParticleNanos = nowNanos;
        }

        // Precompute RGB glow tint from HSV settings and grab exact camera view/projection matrices
        float[] glowRgb = hsvToRgb(cfg.weaponGlowHue, cfg.weaponGlowSaturation, 1.0f);
        //? if >= 26.1 {
        Matrix4f viewRotMat = levelState.cameraRenderState.viewRotationMatrix;
        Matrix4f projMat = levelState.cameraRenderState.projectionMatrix;
        //?} else {
        /*Matrix4f viewRotMat = actualWorldView;
        Matrix4f projMat = actualWorldProjection;
        if (viewRotMat == null || projMat == null) return;
        *///?}
        float flarePulse = 0.88f + 0.12f * (float) Math.sin(timeSec * 4.2);

        //? if >= 1.21.4 {
        ItemModelResolver resolver = mc.getItemModelResolver();
        //?} else {
        /*ItemRenderer itemRenderer = mc.getItemRenderer();
        *///?}

        for (int i = 0; i < count; i++) {
            WheelState.WheelEntry entry = entries.get(i);
            ItemStack stack = !entry.displayStack().isEmpty()
                    ? entry.displayStack()
                    : player.getInventory().getItem(entry.inventorySlot());
            if (stack.isEmpty()) continue;

            float focus = WheelState.getFocusWeight(i);
            double rawTheta = baseAngle + (Math.PI * 2.0 * i) / count;
            double theta = warpAngleForFrontCluster(rawTheta, count, cfg);
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);

            double hover = Math.sin(timeSec * 2.4 + i * 1.15) * cfg.weaponHoverAmplitude * p;
            double localRight = cos * radius;
            double localUp = sin * radius * cfg.weaponVerticalScale + (cfg.weaponSelectedLift * p * focus) + hover;
            double localDepth = sin * radius * cfg.weaponDepthScale + (cfg.weaponSelectedDepthOffset * p * focus);

            double relX = rightX * localRight + forwardX * localDepth;
            double relY = localUp;
            double relZ = rightZ * localRight + forwardZ * localDepth;

            if (emitParticles) {
                mc.level.addParticle(ParticleTypes.ENCHANT,
                        worldAnchorX + relX, worldAnchorY + relY, worldAnchorZ + relZ,
                        0.0, 0.02, 0.0);
            }

            float baseScale = Mth.lerp(focus, cfg.weaponUnselectedScale, cfg.weaponSelectedScale) * p;
            float pulse = 1.0f + cfg.weaponPulseAmplitude * focus * (float) Math.sin(timeSec * 5.0);
            float scale = baseScale * pulse;

            // Always project weapon center to screen space for per-object motion blur (and post-Iris glow)
            boolean projectedOk = false;
            float screenU = 0.0f;
            float screenVGl = 0.0f;
            float viewDist = 0.0f;
            float projScaleY = 1.0f;
            float weaponHalfHeightNorm = 0.0f;
            if (viewRotMat != null && projMat != null) {
                TEMP_CLIP.set((float) (anchorX + relX), (float) (anchorY + relY), (float) (anchorZ + relZ), 1.0f);
                TEMP_CLIP.mul(viewRotMat);
                viewDist = -TEMP_CLIP.z;
                if (viewDist > 0.08f) {
                    TEMP_CLIP.mul(projMat);
                    if (TEMP_CLIP.w > 0.001f) {
                        float ndcX = TEMP_CLIP.x / TEMP_CLIP.w;
                        float ndcY = TEMP_CLIP.y / TEMP_CLIP.w;
                        if (ndcX >= -1.5f && ndcX <= 1.5f && ndcY >= -1.5f && ndcY <= 1.5f) {
                            screenU = (ndcX + 1.0f) * 0.5f;
                            screenVGl = (ndcY + 1.0f) * 0.5f;
                            projScaleY = Math.abs(projMat.m11());
                            weaponHalfHeightNorm = (scale * 0.55f * projScaleY) / (2.0f * viewDist);
                            projectedOk = true;

                            int slotKey = entry.inventorySlot();
                            float velU = 0.0f;
                            float velV = 0.0f;
                            float[] prev = PREV_WEAPON_SCREEN.get(slotKey);
                            if (prev != null) {
                                velU = screenU - prev[0];
                                velV = screenVGl - prev[1];
                            }
                            CUR_WEAPON_SCREEN.put(slotKey, new float[] { screenU, screenVGl });
                            if (PROJECTED_MOTIONS.size() < 8) {
                                PROJECTED_MOTIONS.add(new ProjectedWeaponMotion(
                                        screenU, screenVGl, viewDist, weaponHalfHeightNorm, velU, velV
                                ));
                            }
                        }
                    }
                }
            }

            // --- Weapon Glow: strictly gated by cfg.enableWeaponGlow (zero lingering glow when OFF) ---
            if (cfg.enableWeaponGlow) {
                float glowIntensity = Mth.lerp(focus, cfg.weaponUnselectedGlow, cfg.weaponSelectedGlow) * p;
                float glowSize = Mth.lerp(focus, cfg.weaponUnselectedGlowSize, cfg.weaponSelectedGlowSize) * p * pulse;

                if (glowIntensity > 0.01f && glowSize > 0.02f) {
                    if (cfg.useShaderNativeGlow) {
                        // Classic 3D world-space RenderTypes.eyes (gbuffers_spidereyes) glow for shaders like Photon
                        submitShaderNativeGlow(
                                poseStack, collector,
                                anchorX + relX, anchorY + relY, anchorZ + relZ,
                                camYawDeg, camPitchDeg,
                                glowSize, glowIntensity, focus,
                                glowRgb[0], glowRgb[1], glowRgb[2],
                                cfg.enableSelectedCoreFlare, flarePulse
                        );
                    } else if (projectedOk && PROJECTED_GLOWS.size() < 8) {
                        // Post-Iris hardware-depth-occluded 3D item-silhouette contour glow
                        float halfHeightNorm = (glowSize * 0.5f * projScaleY) / (2.0f * viewDist);
                        PROJECTED_GLOWS.add(new ProjectedWeaponGlow(
                                screenU, screenVGl, viewDist,
                                halfHeightNorm, weaponHalfHeightNorm,
                                glowIntensity, focus,
                                glowRgb[0], glowRgb[1], glowRgb[2],
                                cfg.enableSelectedCoreFlare,
                                flarePulse
                        ));
                    }
                }
            }

            //? if >= 1.21.5 {
            ItemStackRenderState itemState = new ItemStackRenderState();
            resolver.updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, mc.level, player, i);
            if (itemState.isEmpty()) continue;
            //?} elif >= 1.21.4 {
            /*ItemStackRenderState itemState = new ItemStackRenderState();
            resolver.updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, false, mc.level, player, i);
            if (itemState.isEmpty()) continue;
            *///?}

            poseStack.pushPose();
            poseStack.translate(anchorX + relX, anchorY + relY, anchorZ + relZ);
            float unselectedTiltZ = (float) (Math.sin(theta) * 14.0f);
            float tiltZ = Mth.lerp(focus, unselectedTiltZ, cfg.weaponSelectedTiltZ);
            ROT_MATRIX.identity()
                    .rotate(Axis.YP.rotationDegrees(-ringYawDeg))
                    .rotate(Axis.ZP.rotationDegrees(tiltZ));
            if (cfg.enableWeaponSelectSpin) {
                float axialSpinDeg = WheelState.getAxialSpinDegrees(i);
                if (Math.abs(axialSpinDeg) > 0.1f) {
                    // In camera-facing item space, -X is screen-right and +Y is screen-up,
                    // so (-SHAFT_DIAG, +SHAFT_DIAG, 0) aligns exactly with the diagonal handle -> tip axis!
                    ROT_MATRIX.rotate((float) Math.toRadians(axialSpinDeg), -SHAFT_DIAG, SHAFT_DIAG, 0.0f);
                }
            }
            //? if >= 1.20.6 {
            poseStack.mulPose(ROT_MATRIX);
            //?} else {
            /*poseStack.mulPoseMatrix(ROT_MATRIX);
            *///?}
            poseStack.scale(scale, scale, scale);

            int lightLevel = Math.max(0, Math.min(15,
                    Math.round(Mth.lerp(focus, (float) cfg.weaponUnselectedLight, (float) cfg.weaponSelectedLight))));
            int packedLight = (lightLevel << 20) | (lightLevel << 4);
            //? if >= 1.21.10 {
            itemState.submit(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, 0);
            //?} elif >= 1.21.4 {
            /*itemState.render(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY);
            *///?} else {
            /*itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY, poseStack, collector, mc.level, i);
            *///?}
            poseStack.popPose();
        }
        PREV_WEAPON_SCREEN.clear();
        PREV_WEAPON_SCREEN.putAll(CUR_WEAPON_SCREEN);
    }

    //? if >= 1.21.10 {
    private static void renderRemotePlayers(PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState levelState, Minecraft mc, WheelConfig cfg) {
    //?} else {
    /*private static void renderRemotePlayers(PoseStack poseStack, MultiBufferSource collector, Camera mainCam, Minecraft mc, WheelConfig cfg) {
    *///?}
        var remotes = RemoteWheelManager.getActiveRemoteWheels();
        if (remotes.isEmpty() || mc.level == null) return;

        float partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        //? if >= 26.1 {
        Vec3 camPos = levelState.cameraRenderState.pos;
        float camYawDeg = levelState.cameraRenderState.yRot;
        float camPitchDeg = levelState.cameraRenderState.xRot;
        //?} elif >= 1.21.11 {
        /*Vec3 camPos = levelState.cameraRenderState.pos;
        net.minecraft.client.Camera mainCam = mc.gameRenderer.getMainCamera();
        float camYawDeg = mainCam.yRot();
        float camPitchDeg = mainCam.xRot();
        *///?} elif >= 1.21.10 {
        /*Vec3 camPos = levelState.cameraRenderState.pos;
        net.minecraft.client.Camera mainCam = mc.gameRenderer.getMainCamera();
        float camYawDeg = mainCam.getYRot();
        float camPitchDeg = mainCam.getXRot();
        *///?} else {
        /*Vec3 camPos = mainCam.getPosition();
        float camYawDeg = mainCam.getYRot();
        float camPitchDeg = mainCam.getXRot();
        *///?}
        double timeSec = System.nanoTime() / 1_000_000_000.0;
        float[] glowRgb = hsvToRgb(cfg.weaponGlowHue, cfg.weaponGlowSaturation, 1.0f);
        float flarePulse = 0.88f + 0.12f * (float) Math.sin(timeSec * 4.2);

        //? if >= 1.21.4 {
        ItemModelResolver resolver = mc.getItemModelResolver();
        //?} else {
        /*ItemRenderer itemRenderer = mc.getItemRenderer();
        *///?}

        for (RemoteWheelManager.RemoteWheelState st : remotes) {
            float rp = st.getEasedProgress();
            if (rp <= 0.005f || st.stacks == null || st.stacks.isEmpty()) continue;

            Player remotePlayer = mc.level.getPlayerByUUID(st.playerUuid);
            if (remotePlayer == null || remotePlayer == mc.player || !remotePlayer.isAlive() || remotePlayer.isInvisible()) {
                continue;
            }
            if (remotePlayer.distanceToSqr(camPos) > 48.0 * 48.0) continue;

            Vec3 playerPos = remotePlayer.getPosition(partialTicks);
            double anchorX = playerPos.x - camPos.x;
            double anchorY = playerPos.y + remotePlayer.getBbHeight() * cfg.weaponAnchorHeight - camPos.y;
            double anchorZ = playerPos.z - camPos.z;

            float ringYawDeg = st.ringYawDeg;
            double yawRad = Math.toRadians(ringYawDeg);
            double rightX = -Math.cos(yawRad);
            double rightZ = -Math.sin(yawRad);
            double forwardX = -Math.sin(yawRad);
            double forwardZ = Math.cos(yawRad);

            int count = st.stacks.size();
            float radius = cfg.weaponOrbitRadius * (0.22f + 0.78f * rp);

            for (int i = 0; i < count; i++) {
                ItemStack stack = st.stacks.get(i);
                if (stack == null || stack.isEmpty()) continue;

                float focus = (i == st.selectedIndex) ? 1.0f : 0.0f;
                double rawTheta = st.currentAngle + (Math.PI * 2.0 * i) / count;
                double theta = warpAngleForFrontCluster(rawTheta, count, cfg);
                double cos = Math.cos(theta);
                double sin = Math.sin(theta);

                double hover = Math.sin(timeSec * 2.4 + i * 1.15) * cfg.weaponHoverAmplitude * rp;
                double localRight = cos * radius;
                double localUp = sin * radius * cfg.weaponVerticalScale + (cfg.weaponSelectedLift * rp * focus) + hover;
                double localDepth = sin * radius * cfg.weaponDepthScale + (cfg.weaponSelectedDepthOffset * rp * focus);

                double relX = rightX * localRight + forwardX * localDepth;
                double relY = localUp;
                double relZ = rightZ * localRight + forwardZ * localDepth;

                float baseScale = Mth.lerp(focus, cfg.weaponUnselectedScale, cfg.weaponSelectedScale) * rp;
                float pulse = 1.0f + cfg.weaponPulseAmplitude * focus * (float) Math.sin(timeSec * 5.0);
                float scale = baseScale * pulse;

                if (cfg.enableWeaponGlow) {
                    float glowIntensity = Mth.lerp(focus, cfg.weaponUnselectedGlow, cfg.weaponSelectedGlow) * rp * 0.85f;
                    float glowSize = Mth.lerp(focus, cfg.weaponUnselectedGlowSize, cfg.weaponSelectedGlowSize) * rp * pulse;
                    if (glowIntensity > 0.01f && glowSize > 0.02f) {
                        submitShaderNativeGlow(
                                poseStack, collector,
                                anchorX + relX, anchorY + relY, anchorZ + relZ,
                                camYawDeg, camPitchDeg,
                                glowSize, glowIntensity, focus,
                                glowRgb[0], glowRgb[1], glowRgb[2],
                                cfg.enableSelectedCoreFlare, flarePulse
                        );
                    }
                }

                //? if >= 1.21.5 {
                ItemStackRenderState itemState = new ItemStackRenderState();
                resolver.updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, mc.level, remotePlayer, i);
                if (itemState.isEmpty()) continue;
                //?} elif >= 1.21.4 {
                /*ItemStackRenderState itemState = new ItemStackRenderState();
                resolver.updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, false, mc.level, remotePlayer, i);
                if (itemState.isEmpty()) continue;
                *///?}

                poseStack.pushPose();
                poseStack.translate(anchorX + relX, anchorY + relY, anchorZ + relZ);
                float unselectedTiltZ = (float) (Math.sin(theta) * 14.0f);
                float tiltZ = Mth.lerp(focus, unselectedTiltZ, cfg.weaponSelectedTiltZ);
                ROT_MATRIX.identity()
                        .rotate(Axis.YP.rotationDegrees(-ringYawDeg))
                        .rotate(Axis.ZP.rotationDegrees(tiltZ));
                //? if >= 1.20.6 {
                poseStack.mulPose(ROT_MATRIX);
                //?} else {
                /*poseStack.mulPoseMatrix(ROT_MATRIX);
                *///?}
                poseStack.scale(scale, scale, scale);

                int lightLevel = Math.max(0, Math.min(15,
                        Math.round(Mth.lerp(focus, (float) cfg.weaponUnselectedLight, (float) cfg.weaponSelectedLight))));
                int packedLight = (lightLevel << 20) | (lightLevel << 4);
                //? if >= 1.21.10 {
                itemState.submit(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, 0);
                //?} elif >= 1.21.4 {
                /*itemState.render(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY);
                *///?} else {
                /*itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY, poseStack, collector, mc.level, i);
                *///?}
                poseStack.popPose();
            }
        }
    }

    private static void submitShaderNativeGlow(
            PoseStack poseStack,
            //? if >= 1.21.10 {
            SubmitNodeCollector collector,
            //?} else {
            /*MultiBufferSource collector,
            *///?}
            double x, double y, double z,
            float camYawDeg, float camPitchDeg,
            float glowSize, float glowIntensity, float focus,
            float r, float g, float b,
            boolean enableStarFlare, float flarePulse
    ) {
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        ROT_MATRIX.identity()
                .rotate(Axis.YP.rotationDegrees(-camYawDeg))
                .rotate(Axis.XP.rotationDegrees(camPitchDeg));
        //? if >= 1.20.6 {
        poseStack.mulPose(ROT_MATRIX);
        //?} else {
        /*poseStack.mulPoseMatrix(ROT_MATRIX);
        *///?}
        // Push slightly behind the weapon center along camera view axis so weapon stays crisp in front
        poseStack.translate(0.0f, 0.0f, -0.06f);

        float half = glowSize * 0.5f;
        float pass1 = Math.min(1.0f, glowIntensity);
        submitBillboardQuad(poseStack, collector, WEAPON_GLOW_TEX, half, r * pass1, g * pass1, b * pass1);

        if (glowIntensity > 1.0f) {
            float extra = Math.min(1.0f, glowIntensity - 1.0f);
            float cr = Mth.lerp(0.35f, r, 1.0f) * extra;
            float cg = Mth.lerp(0.35f, g, 1.0f) * extra;
            float cb = Mth.lerp(0.35f, b, 1.0f) * extra;
            submitBillboardQuad(poseStack, collector, WEAPON_GLOW_TEX, half * 0.72f, cr, cg, cb);
        }

        if (enableStarFlare && focus > 0.04f) {
            float f = Math.min(1.0f, focus * Math.min(1.2f, glowIntensity) * flarePulse);
            float fr = Mth.lerp(0.55f, r, 1.0f) * f;
            float fg = Mth.lerp(0.55f, g, 1.0f) * f;
            float fb = Mth.lerp(0.55f, b, 1.0f) * f;
            submitBillboardQuad(poseStack, collector, WEAPON_STAR_FLARE_TEX, half * 0.92f, fr, fg, fb);
        }

        poseStack.popPose();
    }

    private static void submitBillboardQuad(
            PoseStack poseStack,
            //? if >= 1.21.10 {
            SubmitNodeCollector collector,
            //?} else {
            /*MultiBufferSource collector,
            *///?}
            Identifier tex,
            float half,
            float r, float g, float b
    ) {
        int ri = Math.max(0, Math.min(255, Math.round(r * 255.0f)));
        int gi = Math.max(0, Math.min(255, Math.round(g * 255.0f)));
        int bi = Math.max(0, Math.min(255, Math.round(b * 255.0f)));
        if (ri == 0 && gi == 0 && bi == 0) return;
        //? if >= 1.21.10 {
        collector.submitCustomGeometry(poseStack, RenderTypes.eyes(tex), (pose, consumer) -> {
            addGlowVertex(consumer, pose, -half, -half, 0.0f, 1.0f, ri, gi, bi);
            addGlowVertex(consumer, pose,  half, -half, 1.0f, 1.0f, ri, gi, bi);
            addGlowVertex(consumer, pose,  half,  half, 1.0f, 0.0f, ri, gi, bi);
            addGlowVertex(consumer, pose, -half,  half, 0.0f, 0.0f, ri, gi, bi);
        });
        //?} else {
        /*VertexConsumer consumer = collector.getBuffer(RenderTypes.eyes(tex));
        PoseStack.Pose pose = poseStack.last();
        addGlowVertex(consumer, pose, -half, -half, 0.0f, 1.0f, ri, gi, bi);
        addGlowVertex(consumer, pose,  half, -half, 1.0f, 1.0f, ri, gi, bi);
        addGlowVertex(consumer, pose,  half,  half, 1.0f, 0.0f, ri, gi, bi);
        addGlowVertex(consumer, pose, -half,  half, 0.0f, 0.0f, ri, gi, bi);
        *///?}
    }

    private static void addGlowVertex(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            float x, float y, float u, float v,
            int r, int g, int b
    ) {
        //? if >= 1.21 {
        consumer.addVertex(pose, x, y, 0.0f)
                .setColor(r, g, b, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0x00F000F0)
                .setNormal(pose, 0.0f, 0.0f, 1.0f);
        //?} elif >= 1.20.6 {
        /*consumer.vertex(pose.pose(), x, y, 0.0f)
                .color(r, g, b, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0x00F000F0)
                .normal(pose, 0.0f, 0.0f, 1.0f)
                .endVertex();
        *///?} else {
        /*consumer.vertex(pose.pose(), x, y, 0.0f)
                .color(r, g, b, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0x00F000F0)
                .normal(pose.normal(), 0.0f, 0.0f, 1.0f)
                .endVertex();
        *///?}
    }

    private static double warpAngleForFrontCluster(double rawTheta, int count, WheelConfig cfg) {
        if (!cfg.enableFrontCluster || count < 3) {
            return rawTheta;
        }
        int visible = Math.max(2, Math.min(count, cfg.wheelVisibleCount));
        double halfUniformSpan = Math.PI * (visible - 1) / (double) count;
        double halfTargetArc = Math.toRadians(cfg.wheelFrontArcDeg) * 0.5;
        if (halfUniformSpan <= halfTargetArc + 1e-4) {
            return rawTheta;
        }
        // Smooth C-infinity Mobius circle warp: dense in front arc, sparse in back, seamless 360-deg orbit
        double alpha = Math.tan(halfTargetArc * 0.5) / Math.tan(halfUniformSpan * 0.5);
        double phi = wrapPi(rawTheta);
        if (Math.abs(phi) >= Math.PI - 1e-5) {
            return phi;
        }
        return 2.0 * Math.atan(alpha * Math.tan(phi * 0.5));
    }

    private static double wrapPi(double a) {
        double twoPi = Math.PI * 2.0;
        a = (a + Math.PI) % twoPi;
        if (a < 0.0) a += twoPi;
        return a - Math.PI;
    }

    private static float[] hsvToRgb(float hDeg, float s, float v) {
        float h = ((hDeg % 360.0f) + 360.0f) % 360.0f;
        float c = v * s;
        float x = c * (1.0f - Math.abs((h / 60.0f) % 2.0f - 1.0f));
        float m = v - c;
        float r, g, b;
        if (h < 60.0f) { r = c; g = x; b = 0; }
        else if (h < 120.0f) { r = x; g = c; b = 0; }
        else if (h < 180.0f) { r = 0; g = c; b = x; }
        else if (h < 240.0f) { r = 0; g = x; b = c; }
        else if (h < 300.0f) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return new float[] { r + m, g + m, b + m };
    }
}
