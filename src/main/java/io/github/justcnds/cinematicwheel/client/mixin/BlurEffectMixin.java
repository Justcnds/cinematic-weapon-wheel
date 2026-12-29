package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 1.21.8 {
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.RenderSystem;
//? if >= 26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
*///?}
import io.github.justcnds.cinematicwheel.CinematicWheelMod;
import io.github.justcnds.cinematicwheel.client.render.FloatingWeaponWorldRenderer;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
//? if >= 26.3 {
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
//?} elif >= 26.1 {
/*import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
*///?} else {
/*import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.joml.Quaternionf;
*///?}
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Map;

/**
 * True camera-grade Depth-of-Field (Bokeh DoF) + depth-exact background darkening
 * powered natively by MC 26.4.1 PostChain + hardware depth buffer (use_depth_buffer: true).
 *
 * CRITICAL MC 26.4.1 DETAIL:
 * When no vanilla post-effect is active, GameRenderer.render3dHud() clears
 * mainRenderTarget.getDepthTexture() to 0.0 before drawing the first-person hand.
 * Hooking at render3dHud HEAD guarantees MainDepthSampler still holds the intact
 * Reverse-Z D32_FLOAT world + player + orbiting 3D weapon depth buffer!
 */
@Mixin(GameRenderer.class)
public abstract class BlurEffectMixin {
    private static final Identifier DOF_LOW = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "wheel_dof_low"
    );
    private static final Identifier DOF_MID = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "wheel_dof_mid"
    );
    private static final Identifier DOF_HIGH = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "wheel_dof_high"
    );
    private static final Identifier WEAPON_GLOW = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "wheel_glow"
    );
    private static final Identifier MOTION_BLUR = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "wheel_motion_blur"
    );

    private static boolean disabledAfterError = false;
    private static boolean glowDisabledAfterError = false;
    private static boolean motionBlurDisabledAfterError = false;
    private static final ByteBuffer DOF_UBO_SCRATCH =
            ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder());
    private static final ByteBuffer RADIAL_DIM_UBO_SCRATCH =
            ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder());
    private static final Vector4f PLAYER_VIEW_VEC = new Vector4f();
    private static final ByteBuffer MOTION_UBO_SCRATCH =
            ByteBuffer.allocateDirect(22 * 16).order(ByteOrder.nativeOrder());
    private static final float[] REPROJ_FLOATS = new float[16];
    private static final Matrix4f CUR_VP = new Matrix4f();
    private static final Matrix4f INV_CUR_VP = new Matrix4f();
    private static final Matrix4f PREV_VP = new Matrix4f();
    private static final Matrix4f REPROJ_MAT = new Matrix4f();
    private static Vec3 prevCamPos = null;
    private static boolean hasPrevCamera = false;
    private static long lastFrameNanos = 0L;
    private static final ByteBuffer GLOW_UBO_SCRATCH =
            ByteBuffer.allocateDirect(18 * 16).order(ByteOrder.nativeOrder());
    private static final ByteBuffer UPSAMPLE_UBO_SCRATCH =
            ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
    // Jimenez 2014 progressive upsample pyramid weights (up4 -> up3 -> up2 -> up1)
    private static final float[] UP_COARSE_WEIGHTS = { 0.68f, 0.66f, 0.64f, 0.62f };
    private static final float[] UP_FINE_WEIGHTS   = { 0.55f, 0.48f, 0.40f, 0.30f };

    @Shadow
    @Final
    private Minecraft minecraft;

    //? if >= 26.2 {
    @Shadow
    @Final
    private RenderTarget mainRenderTarget;
    //?}

    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    //? if >= 26.3 {
    @Inject(method = "render3dHud", at = @At("HEAD"))
    private void cinematicwheel$applyCameraDof(
            CameraRenderState cameraRenderState,
            PlayerRenderState playerRenderState,
            OptionsRenderState optionsRenderState,
            boolean isPostEffectActive,
            CallbackInfo ci
    ) {
        Vec3 camPos = cameraRenderState != null ? cameraRenderState.pos : null;
        Matrix4f viewMat = cameraRenderState != null ? cameraRenderState.viewRotationMatrix : null;
        Matrix4f projMat = cameraRenderState != null ? cameraRenderState.projectionMatrix : null;
        RenderTarget target = this.mainRenderTarget;
    //?} elif >= 26.1 {
    /*@Shadow
    @Final
    private GameRenderState gameRenderState;

    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void cinematicwheel$applyCameraDof(DeltaTracker deltaTracker, CallbackInfo ci) {
        CameraRenderState cameraRenderState = (this.gameRenderState != null && this.gameRenderState.levelRenderState != null)
                ? this.gameRenderState.levelRenderState.cameraRenderState
                : null;
        Vec3 camPos = cameraRenderState != null ? cameraRenderState.pos : null;
        Matrix4f viewMat = cameraRenderState != null ? cameraRenderState.viewRotationMatrix : null;
        Matrix4f projMat = cameraRenderState != null ? cameraRenderState.projectionMatrix : null;
        RenderTarget target = this.mainRenderTarget;
    *///?} else {
    /*@Shadow
    private float getFov(Camera camera, float partialTicks, boolean useFovSetting) {
        return 70.0f;
    }

    @Shadow
    public abstract Matrix4f getProjectionMatrix(float fov);

    //? if >= 1.21.10 {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V", shift = At.Shift.AFTER))
    //?} else {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V", shift = At.Shift.AFTER))
    //?}
    private void cinematicwheel$applyCameraDof(DeltaTracker deltaTracker, CallbackInfo ci) {
        float partialTicks = deltaTracker.getGameTimeDeltaPartialTick(true);
        Camera mainCam = this.minecraft.gameRenderer.getMainCamera();
        //? if >= 1.21.11 {
        Vec3 camPos = mainCam != null ? mainCam.position() : null;
        //?} else {
        Vec3 camPos = mainCam != null ? mainCam.getPosition() : null;
        //?}
        Matrix4f viewMat = mainCam != null ? new Matrix4f().rotation(new Quaternionf(mainCam.rotation()).conjugate()) : null;
        Matrix4f projMat = mainCam != null ? this.getProjectionMatrix(this.getFov(mainCam, partialTicks, true)) : null;
        RenderTarget target = (this.minecraft).getMainRenderTarget();
    *///?}
        WheelConfig cfg = WheelConfig.get();
        float progress = WheelState.getEasedProgress();

        // 1) Camera Depth-of-Field + cinematic background contrast (continuous dynamic UBO)
        if (!disabledAfterError && cfg.enableFocusPostEffect) {
            float blurAmount = progress * cfg.dofStrength;
            float dimAmount = progress * cfg.backgroundDimStrength;
            if (progress > 0.01f && (blurAmount > 0.01f || dimAmount > 0.01f)) {
                try {
                    PostChain chain = this.minecraft.getShaderManager()
                            .getPostChain(DOF_HIGH, LevelTargetBundle.MAIN_TARGETS);
                    if (chain != null) {
                        cinematicwheel$uploadDofUniforms(chain, dimAmount, blurAmount, camPos, viewMat, projMat);
                        chain.process(target, this.resourcePool);
                    }
                } catch (Throwable t) {
                    disabledAfterError = true;
                    CinematicWheelMod.LOGGER.warn("Disabled wheel DoF post-effect due to error: {}", t.toString());
                }
            }
        }

        // 2) Camera Depth-Reprojection Motion Blur (runs AFTER DoF so circular bokeh stretches into
        // crisp cinematic directional streaks during Alt orbit-in/out & mouse sway!)
        long nowNanos = System.nanoTime();
        float dtSec = (lastFrameNanos > 0L) ? (float) ((nowNanos - lastFrameNanos) / 1_000_000_000.0) : (1.0f / 60.0f);
        lastFrameNanos = nowNanos;
        if (projMat != null && viewMat != null && camPos != null) {
            CUR_VP.set(projMat).mul(viewMat);
            Vec3 curPos = camPos;

            if (!motionBlurDisabledAfterError && cfg.enableMotionBlur && hasPrevCamera && prevCamPos != null
                    && progress > 0.005f && cfg.motionBlurStrength > 0.01f) {
                double dx = curPos.x - prevCamPos.x;
                double dy = curPos.y - prevCamPos.y;
                double dz = curPos.z - prevCamPos.z;
                // Ignore sudden teleports / dimension switches
                if ((dx * dx + dy * dy + dz * dz) < 256.0) {
                    try {
                        INV_CUR_VP.set(CUR_VP).invert();
                        REPROJ_MAT.set(PREV_VP)
                                .translate((float) dx, (float) dy, (float) dz)
                                .mul(INV_CUR_VP);
                        // Keep full shutter strength during fast orbit-in/out & wheel scrolling
                        float gate = Math.min(1.0f, progress * 12.0f);
                        float fpsNorm = WheelState.clampCompat((1.0f / 60.0f) / Math.max(dtSec, 0.002f), 0.35f, 3.0f);
                        float camBlurScale = 2.0f * cfg.motionBlurStrength * gate * fpsNorm;
                        float objBlurScale = 1.45f * cfg.motionBlurStrength * gate * fpsNorm;
                        PostChain mbChain = this.minecraft.getShaderManager()
                                .getPostChain(MOTION_BLUR, LevelTargetBundle.MAIN_TARGETS);
                        if (mbChain != null) {
                            cinematicwheel$uploadMotionBlurUniforms(
                                    mbChain, target, REPROJ_MAT, camBlurScale, objBlurScale,
                                    FloatingWeaponWorldRenderer.getProjectedMotions()
                            );
                            mbChain.process(target, this.resourcePool);
                        }
                    } catch (Throwable t) {
                        motionBlurDisabledAfterError = true;
                        CinematicWheelMod.LOGGER.warn("Disabled wheel motion blur post-effect due to error: {}", t.toString());
                    }
                }
            }

            PREV_VP.set(CUR_VP);
            prevCamPos = curPos;
            hasPrevCamera = true;
        } else {
            hasPrevCamera = false;
        }

        // 3) Post-Iris hardware-depth-occluded 3D item-silhouette glow (runs while MainDepthSampler is intact!)
        if (!glowDisabledAfterError && cfg.enableWeaponGlow && !cfg.useShaderNativeGlow) {
            List<FloatingWeaponWorldRenderer.ProjectedWeaponGlow> glows =
                    FloatingWeaponWorldRenderer.getProjectedGlows();
            if (!glows.isEmpty()) {
                try {
                    PostChain glowChain = this.minecraft.getShaderManager()
                            .getPostChain(WEAPON_GLOW, LevelTargetBundle.MAIN_TARGETS);
                    if (glowChain != null) {
                        cinematicwheel$uploadWeaponGlowUniforms(glowChain, target, glows);
                        glowChain.process(target, this.resourcePool);
                    }
                } catch (Throwable t) {
                    glowDisabledAfterError = true;
                    CinematicWheelMod.LOGGER.warn("Disabled wheel silhouette glow post-effect due to error: {}", t.toString());
                }
            }
        }
    }

    @Unique
    private static GpuBuffer cwEnsureCopyDst(String label, GpuBuffer buf, Map<String, GpuBuffer> uniforms, String key) {
        if ((buf.usage() & GpuBuffer.USAGE_COPY_DST) == 0) {
            long size = buf.size();
            buf.close();
            //? if >= 1.21.11 {
            buf = RenderSystem.getDevice().createBuffer(
                    () -> label,
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    size
            );
            //?} else {
            /*buf = RenderSystem.getDevice().createBuffer(
                    () -> label,
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    (int) size
            );
            *///?}
            uniforms.put(key, buf);
        }
        return buf;
    }

    @Unique
    private void cinematicwheel$uploadMotionBlurUniforms(
            PostChain chain,
            RenderTarget target,
            Matrix4f reprojMat,
            float camBlurScale,
            float objBlurScale,
            List<FloatingWeaponWorldRenderer.ProjectedWeaponMotion> motions
    ) {
        List<PostPass> passes = ((PostChainAccessor) chain).cinematicwheel$getPasses();
        if (passes == null || passes.isEmpty()) return;

        int count = (motions != null) ? Math.min(8, motions.size()) : 0;
        float aspect = (float) target.width / Math.max(1.0f, (float) target.height);

        reprojMat.get(REPROJ_FLOATS);
        MOTION_UBO_SCRATCH.clear();
        // Col0..Col3
        for (int i = 0; i < 16; i++) {
            MOTION_UBO_SCRATCH.putFloat(REPROJ_FLOATS[i]);
        }
        // Params: camBlurScale, maxCamBlurUv, nearPlane, farPlane
        MOTION_UBO_SCRATCH.putFloat(camBlurScale);
        MOTION_UBO_SCRATCH.putFloat(0.11f);
        MOTION_UBO_SCRATCH.putFloat(0.05f);
        MOTION_UBO_SCRATCH.putFloat(192.0f);
        // ObjMeta: weaponCount, aspect, objBlurScale, maxObjBlurUv
        MOTION_UBO_SCRATCH.putFloat((float) count);
        MOTION_UBO_SCRATCH.putFloat(aspect);
        MOTION_UBO_SCRATCH.putFloat(objBlurScale);
        MOTION_UBO_SCRATCH.putFloat(0.14f);
        // WPos0..7
        for (int i = 0; i < 8; i++) {
            if (i < count) {
                FloatingWeaponWorldRenderer.ProjectedWeaponMotion m = motions.get(i);
                MOTION_UBO_SCRATCH.putFloat(m.screenU());
                MOTION_UBO_SCRATCH.putFloat(m.screenVGl());
                MOTION_UBO_SCRATCH.putFloat(m.viewDist());
                MOTION_UBO_SCRATCH.putFloat(m.weaponHalfHeightNorm());
            } else {
                MOTION_UBO_SCRATCH.putFloat(0.0f);
                MOTION_UBO_SCRATCH.putFloat(0.0f);
                MOTION_UBO_SCRATCH.putFloat(0.0f);
                MOTION_UBO_SCRATCH.putFloat(0.0f);
            }
        }
        // WVel0..7
        for (int i = 0; i < 8; i++) {
            if (i < count) {
                FloatingWeaponWorldRenderer.ProjectedWeaponMotion m = motions.get(i);
                MOTION_UBO_SCRATCH.putFloat(m.velU());
                MOTION_UBO_SCRATCH.putFloat(m.velV());
                MOTION_UBO_SCRATCH.putFloat(0.0f);
                MOTION_UBO_SCRATCH.putFloat(0.0f);
            } else {
                MOTION_UBO_SCRATCH.putFloat(0.0f);
                MOTION_UBO_SCRATCH.putFloat(0.0f);
                MOTION_UBO_SCRATCH.putFloat(0.0f);
                MOTION_UBO_SCRATCH.putFloat(0.0f);
            }
        }
        MOTION_UBO_SCRATCH.flip();

        var encoder = RenderSystem.getDevice().createCommandEncoder();
        for (PostPass pass : passes) {
            Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).cinematicwheel$getCustomUniforms();
            if (uniforms == null) continue;
            GpuBuffer mbBuf = uniforms.get("MotionBlurData");
            if (mbBuf != null) {
                mbBuf = cwEnsureCopyDst("cinematicwheel_motion_blur_ubo", mbBuf, uniforms, "MotionBlurData");
                MOTION_UBO_SCRATCH.rewind();
                encoder.writeToBuffer(mbBuf.slice(), MOTION_UBO_SCRATCH);
            }
        }
    }

    @Unique
    private void cinematicwheel$uploadDofUniforms(
            PostChain chain,
            float dimAmount,
            float blurAmount,
            Vec3 camPos,
            Matrix4f viewMat,
            Matrix4f projMat
    ) {
        List<PostPass> passes = ((PostChainAccessor) chain).cinematicwheel$getPasses();
        if (passes == null || passes.isEmpty()) return;

        DOF_UBO_SCRATCH.clear();
        DOF_UBO_SCRATCH.putFloat(0.05f);       // NearPlane
        DOF_UBO_SCRATCH.putFloat(192.0f);      // FarPlane
        DOF_UBO_SCRATCH.putFloat(1.55f);       // FocusDist
        DOF_UBO_SCRATCH.putFloat(0.95f);       // FocalRange
        DOF_UBO_SCRATCH.putFloat(18.0f);       // MaxBokehPx
        DOF_UBO_SCRATCH.putFloat(WheelState.clampCompat(dimAmount, 0.0f, 1.0f));    // DimStrength
        DOF_UBO_SCRATCH.putFloat(WheelState.clampCompat(blurAmount, 0.0f, 1.0f));   // BlendAmount
        DOF_UBO_SCRATCH.putFloat(0.0f);        // Padding
        DOF_UBO_SCRATCH.flip();

        float pvX = 0.0f, pvY = 0.0f, pvZ = -1.5f, pvValid = 0.0f;
        float projX = 1.0f, projY = 1.0f;
        if (this.minecraft.player != null
                && camPos != null
                && viewMat != null
                && projMat != null) {
            float partialTicks = this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            Vec3 playerPos = this.minecraft.player.getPosition(partialTicks);
            double relX = playerPos.x - camPos.x;
            double relY = (playerPos.y + this.minecraft.player.getBbHeight() * 0.5) - camPos.y;
            double relZ = playerPos.z - camPos.z;
            PLAYER_VIEW_VEC.set((float) relX, (float) relY, (float) relZ, 1.0f);
            PLAYER_VIEW_VEC.mul(viewMat);
            pvX = PLAYER_VIEW_VEC.x;
            pvY = PLAYER_VIEW_VEC.y;
            pvZ = PLAYER_VIEW_VEC.z;
            pvValid = 1.0f;
            projX = Math.max(0.01f, Math.abs(projMat.m00()));
            projY = Math.max(0.01f, Math.abs(projMat.m11()));
        }

        RADIAL_DIM_UBO_SCRATCH.clear();
        RADIAL_DIM_UBO_SCRATCH.putFloat(pvX);
        RADIAL_DIM_UBO_SCRATCH.putFloat(pvY);
        RADIAL_DIM_UBO_SCRATCH.putFloat(pvZ);
        RADIAL_DIM_UBO_SCRATCH.putFloat(pvValid);
        RADIAL_DIM_UBO_SCRATCH.putFloat(projX);
        RADIAL_DIM_UBO_SCRATCH.putFloat(projY);
        RADIAL_DIM_UBO_SCRATCH.putFloat(0.0f);
        RADIAL_DIM_UBO_SCRATCH.putFloat(0.0f);
        RADIAL_DIM_UBO_SCRATCH.flip();

        var encoder = RenderSystem.getDevice().createCommandEncoder();
        for (PostPass pass : passes) {
            Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).cinematicwheel$getCustomUniforms();
            if (uniforms == null) continue;
            GpuBuffer dofBuf = uniforms.get("DofConfig");
            if (dofBuf != null) {
                dofBuf = cwEnsureCopyDst("cinematicwheel_dof_config_ubo", dofBuf, uniforms, "DofConfig");
                DOF_UBO_SCRATCH.rewind();
                encoder.writeToBuffer(dofBuf.slice(), DOF_UBO_SCRATCH);
            }
            GpuBuffer radialBuf = uniforms.get("RadialDimData");
            if (radialBuf != null) {
                radialBuf = cwEnsureCopyDst("cinematicwheel_radial_dim_ubo", radialBuf, uniforms, "RadialDimData");
                RADIAL_DIM_UBO_SCRATCH.rewind();
                encoder.writeToBuffer(radialBuf.slice(), RADIAL_DIM_UBO_SCRATCH);
            }
        }
    }

    @Unique
    private void cinematicwheel$uploadWeaponGlowUniforms(
            PostChain glowChain,
            RenderTarget target,
            List<FloatingWeaponWorldRenderer.ProjectedWeaponGlow> glows
    ) {
        List<PostPass> passes = ((PostChainAccessor) glowChain).cinematicwheel$getPasses();
        if (passes == null || passes.isEmpty()) return;

        int count = Math.min(8, glows.size());
        FloatingWeaponWorldRenderer.ProjectedWeaponGlow first = glows.get(0);
        float aspect = (float) target.width / Math.max(1.0f, (float) target.height);

        GLOW_UBO_SCRATCH.clear();
        // GlowMeta: count, r, g, b
        GLOW_UBO_SCRATCH.putFloat((float) count);
        GLOW_UBO_SCRATCH.putFloat(first.r());
        GLOW_UBO_SCRATCH.putFloat(first.g());
        GLOW_UBO_SCRATCH.putFloat(first.b());

        // CamMeta: nearPlane, farPlane, aspect, starFlareEnabled
        GLOW_UBO_SCRATCH.putFloat(0.05f);
        GLOW_UBO_SCRATCH.putFloat(192.0f);
        GLOW_UBO_SCRATCH.putFloat(aspect);
        GLOW_UBO_SCRATCH.putFloat(first.enableStarFlare() ? 1.0f : 0.0f);

        // WPos0..7: screenU, screenVGl, viewDist, weaponHalfHeightNorm
        for (int i = 0; i < 8; i++) {
            if (i < count) {
                FloatingWeaponWorldRenderer.ProjectedWeaponGlow g = glows.get(i);
                GLOW_UBO_SCRATCH.putFloat(g.screenU());
                GLOW_UBO_SCRATCH.putFloat(g.screenVGl());
                GLOW_UBO_SCRATCH.putFloat(g.viewDist());
                GLOW_UBO_SCRATCH.putFloat(g.weaponHalfHeightNorm());
            } else {
                GLOW_UBO_SCRATCH.putFloat(0.0f);
                GLOW_UBO_SCRATCH.putFloat(0.0f);
                GLOW_UBO_SCRATCH.putFloat(0.0f);
                GLOW_UBO_SCRATCH.putFloat(0.0f);
            }
        }

        // WGlow0..7: glowHalfHeightNorm, glowIntensity, focus, flarePulse
        for (int i = 0; i < 8; i++) {
            if (i < count) {
                FloatingWeaponWorldRenderer.ProjectedWeaponGlow g = glows.get(i);
                GLOW_UBO_SCRATCH.putFloat(g.halfHeightNorm());
                GLOW_UBO_SCRATCH.putFloat(g.glowIntensity());
                GLOW_UBO_SCRATCH.putFloat(g.focus());
                GLOW_UBO_SCRATCH.putFloat(g.flarePulse());
            } else {
                GLOW_UBO_SCRATCH.putFloat(0.0f);
                GLOW_UBO_SCRATCH.putFloat(0.0f);
                GLOW_UBO_SCRATCH.putFloat(0.0f);
                GLOW_UBO_SCRATCH.putFloat(0.0f);
            }
        }
        GLOW_UBO_SCRATCH.flip();

        // Scale Jimenez 3x3 tent filter radius & wide-tail energy smoothly with F8 glow size slider
        float sizeNorm = WheelState.clampCompat(WheelConfig.get().weaponSelectedGlowSize / 1.25f, 0.30f, 2.20f);
        float tentRadius = WheelState.clampCompat(0.75f + 0.45f * sizeNorm, 0.65f, 1.85f);
        float tailScale = WheelState.clampCompat(0.70f + 0.32f * sizeNorm, 0.60f, 1.30f);

        var encoder = RenderSystem.getDevice().createCommandEncoder();
        int upIdx = 0;
        for (PostPass pass : passes) {
            Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).cinematicwheel$getCustomUniforms();
            if (uniforms == null) continue;

            GpuBuffer glowBuf = uniforms.get("WeaponGlowData");
            if (glowBuf != null) {
                glowBuf = cwEnsureCopyDst("cinematicwheel_weapon_glow_ubo", glowBuf, uniforms, "WeaponGlowData");
                GLOW_UBO_SCRATCH.rewind();
                encoder.writeToBuffer(glowBuf.slice(), GLOW_UBO_SCRATCH);
            }

            GpuBuffer upBuf = uniforms.get("UpsampleParams");
            if (upBuf != null && upIdx < UP_COARSE_WEIGHTS.length) {
                upBuf = cwEnsureCopyDst("cinematicwheel_weapon_upsample_ubo", upBuf, uniforms, "UpsampleParams");
                UPSAMPLE_UBO_SCRATCH.clear();
                UPSAMPLE_UBO_SCRATCH.putFloat(tentRadius);
                UPSAMPLE_UBO_SCRATCH.putFloat(UP_COARSE_WEIGHTS[upIdx] * tailScale);
                UPSAMPLE_UBO_SCRATCH.putFloat(UP_FINE_WEIGHTS[upIdx]);
                UPSAMPLE_UBO_SCRATCH.putFloat(0.0f);
                UPSAMPLE_UBO_SCRATCH.flip();
                encoder.writeToBuffer(upBuf.slice(), UPSAMPLE_UBO_SCRATCH);
                upIdx++;
            }
        }
    }
}
//?} elif >= 1.21.3 {
/*import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import io.github.justcnds.cinematicwheel.CinematicWheelMod;
import io.github.justcnds.cinematicwheel.client.render.FloatingWeaponWorldRenderer;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = GameRenderer.class, priority = 900)
public abstract class BlurEffectMixin {
    @Unique
    private static final Identifier CW_DOF_ID = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "cw_wheel_dof"
    );
    @Unique
    private static final Identifier CW_MB_ID = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "cw_wheel_motion_blur"
    );
    @Unique
    private static final Identifier CW_GLOW_ID = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "cw_wheel_glow"
    );

    @Unique private static boolean cw$dofFailed = false;
    @Unique private static boolean cw$mbFailed = false;
    @Unique private static boolean cw$glowFailed = false;
    @Unique private final Vector4f cw$playerViewVec = new Vector4f();
    @Unique private final Matrix4f cw$viewRotMat = new Matrix4f();
    @Unique private final Matrix4f cw$curVp = new Matrix4f();
    @Unique private final Matrix4f cw$invCurVp = new Matrix4f();
    @Unique private final Matrix4f cw$prevVp = new Matrix4f();
    @Unique private final Matrix4f cw$reprojMat = new Matrix4f();
    @Unique private final float[] cw$reprojFloats = new float[16];
    @Unique private Vec3 cw$prevCamPos = null;
    @Unique private boolean cw$hasPrevCam = false;
    @Unique private long cw$lastFrameNanos = 0L;

    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private CrossFrameResourcePool resourcePool;

    @Shadow
    private float getFov(Camera camera, float partialTicks, boolean useFovSetting) {
        return 70.0f;
    }

    @Shadow
    public abstract Matrix4f getProjectionMatrix(float fov);

    //? if <= 1.21.4 {
    @Unique private final Vector4f cw$classicTerrainFadePos = new Vector4f();
    @Unique private final Vector4f cw$classicTerrainFadeParams = new Vector4f();

    //? if <= 1.21.3 {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V", shift = At.Shift.BEFORE), require = 1)
    //?} else {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V", shift = At.Shift.BEFORE), require = 1)
    //?}
    private void cinematicwheel$updateClassicTerrainFadeUniforms(DeltaTracker deltaTracker, CallbackInfo ci) {
        var camera = this.minecraft.gameRenderer.getMainCamera();
        io.github.justcnds.cinematicwheel.client.render.TerrainFadeUniformHelper.compute(camera == null ? null : camera.getPosition(), cw$classicTerrainFadePos, cw$classicTerrainFadeParams);
        var manager = this.minecraft.getShaderManager();
        // These are the five actual official 1.21.3 program configs using core/terrain.
        for (var id : java.util.List.of(net.minecraft.client.renderer.CoreShaders.RENDERTYPE_SOLID,
                net.minecraft.client.renderer.CoreShaders.RENDERTYPE_CUTOUT, net.minecraft.client.renderer.CoreShaders.RENDERTYPE_CUTOUT_MIPPED,
                net.minecraft.client.renderer.CoreShaders.RENDERTYPE_TRANSLUCENT, net.minecraft.client.renderer.CoreShaders.RENDERTYPE_TRIPWIRE)) {
            var program = manager.getProgram(id);
            if (program == null) continue;
            var pos = program.getUniform("CwPlayerFadePos");
            var params = program.getUniform("CwFadeParams");
            if (pos != null && params != null) {
                pos.set(cw$classicTerrainFadePos.x, cw$classicTerrainFadePos.y, cw$classicTerrainFadePos.z, cw$classicTerrainFadePos.w);
                params.set(cw$classicTerrainFadeParams.x, cw$classicTerrainFadeParams.y, cw$classicTerrainFadeParams.z, cw$classicTerrainFadeParams.w);
            }
        }
    }
    //?}

    //? if <= 1.21.3 {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V", shift = At.Shift.AFTER))
    //?} else {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V", shift = At.Shift.AFTER))
    //?}
    private void cinematicwheel$applyCameraDof(DeltaTracker deltaTracker, CallbackInfo ci) {
        Camera camera = this.minecraft.gameRenderer.getMainCamera();
        float partialTicks = deltaTracker.getGameTimeDeltaPartialTick(true);
        WheelConfig cfg = WheelConfig.get();
        float progress = WheelState.getEasedProgress();

        long nowNanos = System.nanoTime();
        float dtSec = (cw$lastFrameNanos > 0L) ? (float) ((nowNanos - cw$lastFrameNanos) / 1_000_000_000.0) : (1.0f / 60.0f);
        cw$lastFrameNanos = nowNanos;

        Matrix4f projMat = null;
        Vec3 curPos = null;
        if (camera != null) {
            projMat = this.getProjectionMatrix(this.getFov(camera, partialTicks, true));
            cw$viewRotMat.identity().rotate(new Quaternionf(camera.rotation()).conjugate());
            cw$curVp.set(projMat).mul(cw$viewRotMat);
            curPos = camera.getPosition();
        }

        if (progress <= 0.005f) {
            if (curPos != null) {
                cw$prevVp.set(cw$curVp);
                cw$prevCamPos = curPos;
                cw$hasPrevCam = true;
            } else {
                cw$hasPrevCam = false;
            }
            return;
        }

        if (!cw$dofFailed && cfg.enableFocusPostEffect) {
            float blurAmount = progress * cfg.dofStrength;
            float dimAmount = progress * cfg.backgroundDimStrength;
            if (blurAmount > 0.01f || dimAmount > 0.01f) {
                float pvX = 0.0f, pvY = 0.0f, pvZ = -1.5f, pvValid = 0.0f;
                float projX = 1.0f, projY = 1.0f;
                if (this.minecraft.player != null && camera != null && projMat != null) {
                    Vec3 camPos = camera.getPosition();
                    Vec3 playerPos = this.minecraft.player.getPosition(partialTicks);
                    double relX = playerPos.x - camPos.x;
                    double relY = (playerPos.y + this.minecraft.player.getBbHeight() * 0.5) - camPos.y;
                    double relZ = playerPos.z - camPos.z;
                    cw$playerViewVec.set((float) relX, (float) relY, (float) relZ, 1.0f).mul(cw$viewRotMat);
                    pvX = cw$playerViewVec.x;
                    pvY = cw$playerViewVec.y;
                    pvZ = cw$playerViewVec.z;
                    pvValid = 1.0f;
                    projX = Math.max(0.01f, Math.abs(projMat.m00()));
                    projY = Math.max(0.01f, Math.abs(projMat.m11()));
                }
                float clampedDim = WheelState.clampCompat(dimAmount, 0.0f, 1.0f);
                float clampedBlur = WheelState.clampCompat(blurAmount, 0.0f, 1.0f);
                try {
                    PostChain chain = this.minecraft.getShaderManager()
                            .getPostChain(CW_DOF_ID, LevelTargetBundle.MAIN_TARGETS);
                    if (chain != null) {
                        //? if >= 1.21.5 {
                        final float fDim = clampedDim;
                        final float fBlur = clampedBlur;
                        final float fPvX = pvX, fPvY = pvY, fPvZ = pvZ, fPvV = pvValid;
                        final float fPx = projX, fPy = projY;
                        final float fFocus = (pvValid > 0.5f) ? WheelState.clampCompat(-pvZ, 0.55f, 3.50f) : 1.55f;
                        chain.process(this.minecraft.getMainRenderTarget(), this.resourcePool, pass -> {
                            pass.setUniform("NearPlane", 0.05f);
                            pass.setUniform("FarPlane", 192.0f);
                            pass.setUniform("FocusDist", fFocus);
                            pass.setUniform("FocalRange", 0.95f);
                            pass.setUniform("MaxBokehPx", 18.0f);
                            pass.setUniform("DimStrength", fDim);
                            pass.setUniform("BlendAmount", fBlur);
                            pass.setUniform("PlayerViewX", fPvX);
                            pass.setUniform("PlayerViewY", fPvY);
                            pass.setUniform("PlayerViewZ", fPvZ);
                            pass.setUniform("PlayerViewValid", fPvV);
                            pass.setUniform("ProjX", fPx);
                            pass.setUniform("ProjY", fPy);
                        });
                        //?} else {
                        chain.setUniform("NearPlane", 0.05f);
                        chain.setUniform("FarPlane", 192.0f);
                        chain.setUniform("FocusDist", (pvValid > 0.5f) ? WheelState.clampCompat(-pvZ, 0.55f, 3.50f) : 1.55f);
                        chain.setUniform("FocalRange", 0.95f);
                        chain.setUniform("MaxBokehPx", 18.0f);
                        chain.setUniform("DimStrength", clampedDim);
                        chain.setUniform("BlendAmount", clampedBlur);
                        chain.setUniform("PlayerViewX", pvX);
                        chain.setUniform("PlayerViewY", pvY);
                        chain.setUniform("PlayerViewZ", pvZ);
                        chain.setUniform("PlayerViewValid", pvValid);
                        chain.setUniform("ProjX", projX);
                        chain.setUniform("ProjY", projY);
                        chain.process(this.minecraft.getMainRenderTarget(), this.resourcePool);
                        //?}
                    }
                } catch (Throwable t) {
                    cw$dofFailed = true;
                    CinematicWheelMod.LOGGER.warn("Disabled wheel DoF post-effect due to error: {}", t.toString());
                }
            }
        }

        if (curPos != null) {
            if (!cw$mbFailed && cfg.enableMotionBlur && cw$hasPrevCam && cw$prevCamPos != null && cfg.motionBlurStrength > 0.01f) {
                double dx = curPos.x - cw$prevCamPos.x;
                double dy = curPos.y - cw$prevCamPos.y;
                double dz = curPos.z - cw$prevCamPos.z;
                if ((dx * dx + dy * dy + dz * dz) < 256.0) {
                    try {
                        cw$invCurVp.set(cw$curVp).invert();
                        cw$reprojMat.set(cw$prevVp)
                                .translate((float) dx, (float) dy, (float) dz)
                                .mul(cw$invCurVp);
                        cw$reprojMat.get(cw$reprojFloats);
                        float gate = Math.min(1.0f, progress * 12.0f);
                        float fpsNorm = WheelState.clampCompat((1.0f / 60.0f) / Math.max(dtSec, 0.002f), 0.35f, 3.0f);
                        float camBlurScale = 2.0f * cfg.motionBlurStrength * gate * fpsNorm;
                        PostChain mbChain = this.minecraft.getShaderManager()
                                .getPostChain(CW_MB_ID, LevelTargetBundle.MAIN_TARGETS);
                        if (mbChain != null) {
                            //? if >= 1.21.5 {
                            final float fScale = camBlurScale;
                            final float[] m = cw$reprojFloats;
                            mbChain.process(this.minecraft.getMainRenderTarget(), this.resourcePool, pass -> {
                                pass.setUniform("CamBlurScale", fScale);
                                pass.setUniform("MaxCamBlurUv", 0.11f);
                                pass.setUniform("NearPlane", 0.05f);
                                pass.setUniform("FarPlane", 192.0f);
                                pass.setUniform("M00", m[0]); pass.setUniform("M01", m[1]); pass.setUniform("M02", m[2]); pass.setUniform("M03", m[3]);
                                pass.setUniform("M10", m[4]); pass.setUniform("M11", m[5]); pass.setUniform("M12", m[6]); pass.setUniform("M13", m[7]);
                                pass.setUniform("M20", m[8]); pass.setUniform("M21", m[9]); pass.setUniform("M22", m[10]); pass.setUniform("M23", m[11]);
                                pass.setUniform("M30", m[12]); pass.setUniform("M31", m[13]); pass.setUniform("M32", m[14]); pass.setUniform("M33", m[15]);
                            });
                            //?} else {
                            float[] m = cw$reprojFloats;
                            mbChain.setUniform("CamBlurScale", camBlurScale);
                            mbChain.setUniform("MaxCamBlurUv", 0.11f);
                            mbChain.setUniform("NearPlane", 0.05f);
                            mbChain.setUniform("FarPlane", 192.0f);
                            mbChain.setUniform("M00", m[0]); mbChain.setUniform("M01", m[1]); mbChain.setUniform("M02", m[2]); mbChain.setUniform("M03", m[3]);
                            mbChain.setUniform("M10", m[4]); mbChain.setUniform("M11", m[5]); mbChain.setUniform("M12", m[6]); mbChain.setUniform("M13", m[7]);
                            mbChain.setUniform("M20", m[8]); mbChain.setUniform("M21", m[9]); mbChain.setUniform("M22", m[10]); mbChain.setUniform("M23", m[11]);
                            mbChain.setUniform("M30", m[12]); mbChain.setUniform("M31", m[13]); mbChain.setUniform("M32", m[14]); mbChain.setUniform("M33", m[15]);
                            mbChain.process(this.minecraft.getMainRenderTarget(), this.resourcePool);
                            //?}
                        }
                    } catch (Throwable t) {
                        cw$mbFailed = true;
                        CinematicWheelMod.LOGGER.warn("Disabled wheel motion blur post-effect due to error: {}", t.toString());
                    }
                }
            }
            cw$prevVp.set(cw$curVp);
            cw$prevCamPos = curPos;
            cw$hasPrevCam = true;
        } else {
            cw$hasPrevCam = false;
        }

        if (!cw$glowFailed && cfg.enableWeaponGlow && !cfg.useShaderNativeGlow) {
            List<FloatingWeaponWorldRenderer.ProjectedWeaponGlow> glows = FloatingWeaponWorldRenderer.getProjectedGlows();
            if (!glows.isEmpty()) {
                try {
                    PostChain glowChain = this.minecraft.getShaderManager()
                            .getPostChain(CW_GLOW_ID, LevelTargetBundle.MAIN_TARGETS);
                    if (glowChain != null) {
                        var rt = this.minecraft.getMainRenderTarget();
                        final float fAspect = (float) rt.width / Math.max(1.0f, (float) rt.height);
                        final int fCount = Math.min(8, glows.size());
                        final FloatingWeaponWorldRenderer.ProjectedWeaponGlow fFirst = glows.get(0);
                        //? if >= 1.21.5 {
                        glowChain.process(rt, this.resourcePool, pass -> {
                            pass.setUniform("GlowCount", (float) fCount);
                            pass.setUniform("GlowR", fFirst.r());
                            pass.setUniform("GlowG", fFirst.g());
                            pass.setUniform("GlowB", fFirst.b());
                            pass.setUniform("NearPlane", 0.05f);
                            pass.setUniform("FarPlane", 192.0f);
                            pass.setUniform("Aspect", fAspect);
                            pass.setUniform("StarEnabled", fFirst.enableStarFlare() ? 1.0f : 0.0f);
                            for (int i = 0; i < 8; i++) {
                                if (i < fCount) {
                                    FloatingWeaponWorldRenderer.ProjectedWeaponGlow g = glows.get(i);
                                    pass.setUniform("W" + i + "X", g.screenU());
                                    pass.setUniform("W" + i + "Y", g.screenVGl());
                                    pass.setUniform("W" + i + "Z", g.viewDist());
                                    pass.setUniform("W" + i + "W", g.weaponHalfHeightNorm());
                                    pass.setUniform("G" + i + "X", g.halfHeightNorm());
                                    pass.setUniform("G" + i + "Y", g.glowIntensity());
                                    pass.setUniform("G" + i + "Z", g.focus());
                                    pass.setUniform("G" + i + "W", g.flarePulse());
                                } else {
                                    pass.setUniform("W" + i + "X", 0.0f); pass.setUniform("W" + i + "Y", 0.0f);
                                    pass.setUniform("W" + i + "Z", 0.0f); pass.setUniform("W" + i + "W", 0.0f);
                                    pass.setUniform("G" + i + "X", 0.0f); pass.setUniform("G" + i + "Y", 0.0f);
                                    pass.setUniform("G" + i + "Z", 0.0f); pass.setUniform("G" + i + "W", 0.0f);
                                }
                            }
                        });
                        //?} else {
                        glowChain.setUniform("GlowCount", (float) fCount);
                        glowChain.setUniform("GlowR", fFirst.r());
                        glowChain.setUniform("GlowG", fFirst.g());
                        glowChain.setUniform("GlowB", fFirst.b());
                        glowChain.setUniform("NearPlane", 0.05f);
                        glowChain.setUniform("FarPlane", 192.0f);
                        glowChain.setUniform("Aspect", fAspect);
                        glowChain.setUniform("StarEnabled", fFirst.enableStarFlare() ? 1.0f : 0.0f);
                        for (int i = 0; i < 8; i++) {
                            if (i < fCount) {
                                FloatingWeaponWorldRenderer.ProjectedWeaponGlow g = glows.get(i);
                                glowChain.setUniform("W" + i + "X", g.screenU());
                                glowChain.setUniform("W" + i + "Y", g.screenVGl());
                                glowChain.setUniform("W" + i + "Z", g.viewDist());
                                glowChain.setUniform("W" + i + "W", g.weaponHalfHeightNorm());
                                glowChain.setUniform("G" + i + "X", g.halfHeightNorm());
                                glowChain.setUniform("G" + i + "Y", g.glowIntensity());
                                glowChain.setUniform("G" + i + "Z", g.focus());
                                glowChain.setUniform("G" + i + "W", g.flarePulse());
                            } else {
                                glowChain.setUniform("W" + i + "X", 0.0f); glowChain.setUniform("W" + i + "Y", 0.0f);
                                glowChain.setUniform("W" + i + "Z", 0.0f); glowChain.setUniform("W" + i + "W", 0.0f);
                                glowChain.setUniform("G" + i + "X", 0.0f); glowChain.setUniform("G" + i + "Y", 0.0f);
                                glowChain.setUniform("G" + i + "Z", 0.0f); glowChain.setUniform("G" + i + "W", 0.0f);
                            }
                        }
                        glowChain.process(rt, this.resourcePool);
                        //?}
                    }
                } catch (Throwable t) {
                    cw$glowFailed = true;
                    CinematicWheelMod.LOGGER.warn("Disabled wheel glow post-effect due to error: {}", t.toString());
                }
            }
        }
    }
}
*///?} else {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import io.github.justcnds.cinematicwheel.CinematicWheelMod;
import io.github.justcnds.cinematicwheel.client.render.FloatingWeaponWorldRenderer;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = GameRenderer.class, priority = 900)
public abstract class BlurEffectMixin {
    @Unique
    private static final Identifier CW_DOF_CHAIN_ID = Identifier.fromNamespaceAndPath("minecraft", "shaders/post/cw_wheel_dof.json");
    @Unique
    private static final Identifier CW_MB_CHAIN_ID = Identifier.fromNamespaceAndPath("minecraft", "shaders/post/cw_wheel_motion_blur.json");
    @Unique
    private static final Identifier CW_GLOW_CHAIN_ID = Identifier.fromNamespaceAndPath("minecraft", "shaders/post/cw_wheel_glow.json");

    @Unique private PostChain cw$dofChain = null;
    @Unique private PostChain cw$mbChain = null;
    @Unique private PostChain cw$glowChain = null;
    @Unique private TextureTarget cw$depthCopy = null;
    @Unique private int cw$lastW = -1;
    @Unique private int cw$lastH = -1;
    @Unique private boolean cw$dofFailed = false;
    @Unique private boolean cw$mbFailed = false;
    @Unique private boolean cw$glowFailed = false;

    @Unique private final Vector4f cw$playerViewVec = new Vector4f();
    @Unique private final Matrix4f cw$viewRotMat = new Matrix4f();
    @Unique private final Matrix4f cw$curVp = new Matrix4f();
    @Unique private final Matrix4f cw$invCurVp = new Matrix4f();
    @Unique private final Matrix4f cw$prevVp = new Matrix4f();
    @Unique private final Matrix4f cw$reprojMat = new Matrix4f();
    @Unique private final float[] cw$reprojFloats = new float[16];
    @Unique private Vec3 cw$prevCamPos = null;
    @Unique private boolean cw$hasPrevCam = false;
    @Unique private long cw$lastFrameNanos = 0L;

    @Shadow @Final Minecraft minecraft;
    @Shadow @Final private Camera mainCamera;

    @Shadow
    private double getFov(Camera camera, float partialTicks, boolean useFovSetting) {
        return 70.0;
    }

    @Shadow
    public abstract Matrix4f getProjectionMatrix(double fov);

    @Inject(method = "close", at = @At("HEAD"))
    private void cinematicwheel$closePostChains(CallbackInfo ci) {
        cw$disposeChains();
    }

    @Unique
    private void cw$disposeChains() {
        if (cw$dofChain != null) { try { cw$dofChain.close(); } catch (Throwable ignored) {} cw$dofChain = null; }
        if (cw$mbChain != null) { try { cw$mbChain.close(); } catch (Throwable ignored) {} cw$mbChain = null; }
        if (cw$glowChain != null) { try { cw$glowChain.close(); } catch (Throwable ignored) {} cw$glowChain = null; }
        if (cw$depthCopy != null) { try { cw$depthCopy.destroyBuffers(); } catch (Throwable ignored) {} cw$depthCopy = null; }
        cw$lastW = -1;
        cw$lastH = -1;
    }

    @Unique
    private void cw$bindDepthToChain(PostChain chain, RenderTarget mainTarget) {
        List<PostPass> passes = ((PostChainAccessor) chain).cinematicwheel$getPasses();
        if (passes == null) return;
        int w = mainTarget.width;
        int h = mainTarget.height;
        for (PostPass pass : passes) {
            String name = pass.getName();
            if ("cw_dof_coc".equals(name) || "cw_dof_composite".equals(name)
                    || "cw_motion_blur".equals(name) || "cw_glow_mask".equals(name) || "cw_glow_composite".equals(name)) {
                pass.addAuxAsset("MainDepthSampler", mainTarget::getDepthTextureId, w, h);
            }
        }
    }

    @Unique
    private void cw$ensureSize(RenderTarget mainTarget) {
        if (cw$lastW != mainTarget.width || cw$lastH != mainTarget.height) {
            cw$disposeChains();
            cw$lastW = mainTarget.width;
            cw$lastH = mainTarget.height;
        }
    }

    //? if >= 1.21 {
    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void cinematicwheel$applyClassicPostEffects(net.minecraft.client.DeltaTracker deltaTracker, CallbackInfo ci) {
        float partialTicks = deltaTracker.getGameTimeDeltaPartialTick(true);
    //?} elif >= 1.20.6 {
    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void cinematicwheel$applyClassicPostEffects(float partialTicks, long finishTimeNano, CallbackInfo ci) {
    //?} else {
    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void cinematicwheel$applyClassicPostEffects(float partialTicks, long finishTimeNano, com.mojang.blaze3d.vertex.PoseStack poseStack, CallbackInfo ci) {
    //?}
        Camera camera = this.mainCamera;
        WheelConfig cfg = WheelConfig.get();
        float progress = WheelState.getEasedProgress();

        long nowNanos = System.nanoTime();
        float dtSec = (cw$lastFrameNanos > 0L) ? (float) ((nowNanos - cw$lastFrameNanos) / 1_000_000_000.0) : (1.0f / 60.0f);
        cw$lastFrameNanos = nowNanos;

        Matrix4f projMat = null;
        Vec3 curPos = null;
        if (camera != null) {
            projMat = this.getProjectionMatrix(this.getFov(camera, partialTicks, true));
            //? if >= 1.21 {
            cw$viewRotMat.identity().rotate(new Quaternionf(camera.rotation()).conjugate());
            //?} else {
            cw$viewRotMat.identity().rotateY((float) Math.PI).rotate(new Quaternionf(camera.rotation()).conjugate());
            //?}
            cw$curVp.set(projMat).mul(cw$viewRotMat);
            curPos = camera.getPosition();
        }

        if (progress <= 0.005f) {
            if (curPos != null) {
                cw$prevVp.set(cw$curVp);
                cw$prevCamPos = curPos;
                cw$hasPrevCam = true;
            } else {
                cw$hasPrevCam = false;
            }
            return;
        }

        RenderTarget mainTarget = this.minecraft.getMainRenderTarget();
        if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) return;
        cw$ensureSize(mainTarget);

        if (cw$depthCopy == null) {
            cw$depthCopy = new TextureTarget(mainTarget.width, mainTarget.height, true, Minecraft.ON_OSX);
        }
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainTarget.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, cw$depthCopy.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, mainTarget.width, mainTarget.height, 0, 0, cw$depthCopy.width, cw$depthCopy.height, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, mainTarget.frameBufferId);

        boolean ranAny = false;

        if (!cw$dofFailed && cfg.enableFocusPostEffect) {
            float blurAmount = progress * cfg.dofStrength;
            float dimAmount = progress * cfg.backgroundDimStrength;
            if (blurAmount > 0.01f || dimAmount > 0.01f) {
                try {
                    if (cw$dofChain == null) {
                        cw$dofChain = new PostChain(
                                this.minecraft.getTextureManager(),
                                this.minecraft.getResourceManager(),
                                mainTarget,
                                CW_DOF_CHAIN_ID
                        );
                        cw$dofChain.resize(mainTarget.width, mainTarget.height);
                        cw$bindDepthToChain(cw$dofChain, cw$depthCopy);
                    }
                    cw$uploadDofUniforms(cw$dofChain, dimAmount, blurAmount, camera, partialTicks, projMat);
                    cw$dofChain.process(partialTicks);
                    ranAny = true;
                } catch (Throwable t) {
                    cw$dofFailed = true;
                    CinematicWheelMod.LOGGER.warn("Disabled classic DoF post-effect due to error: {}", t.toString());
                }
            }
        }

        if (curPos != null) {
            if (!cw$mbFailed && cfg.enableMotionBlur && cw$hasPrevCam && cw$prevCamPos != null && cfg.motionBlurStrength > 0.01f) {
                double dx = curPos.x - cw$prevCamPos.x;
                double dy = curPos.y - cw$prevCamPos.y;
                double dz = curPos.z - cw$prevCamPos.z;
                if ((dx * dx + dy * dy + dz * dz) < 256.0) {
                    try {
                        cw$invCurVp.set(cw$curVp).invert();
                        cw$reprojMat.set(cw$prevVp)
                                .translate((float) dx, (float) dy, (float) dz)
                                .mul(cw$invCurVp);
                        float gate = Math.min(1.0f, progress * 12.0f);
                        float fpsNorm = WheelState.clampCompat((1.0f / 60.0f) / Math.max(dtSec, 0.002f), 0.35f, 3.0f);
                        float camBlurScale = 2.0f * cfg.motionBlurStrength * gate * fpsNorm;
                        float objBlurScale = 1.45f * cfg.motionBlurStrength * gate * fpsNorm;
                        if (cw$mbChain == null) {
                            cw$mbChain = new PostChain(
                                    this.minecraft.getTextureManager(),
                                    this.minecraft.getResourceManager(),
                                    mainTarget,
                                    CW_MB_CHAIN_ID
                            );
                            cw$mbChain.resize(mainTarget.width, mainTarget.height);
                            cw$bindDepthToChain(cw$mbChain, cw$depthCopy);
                        }
                        cw$uploadMotionBlurUniforms(cw$mbChain, cw$reprojMat, camBlurScale, objBlurScale,
                                FloatingWeaponWorldRenderer.getProjectedMotions(), mainTarget);
                        cw$mbChain.process(partialTicks);
                        ranAny = true;
                    } catch (Throwable t) {
                        cw$mbFailed = true;
                        CinematicWheelMod.LOGGER.warn("Disabled classic motion blur post-effect due to error: {}", t.toString());
                    }
                }
            }
            cw$prevVp.set(cw$curVp);
            cw$prevCamPos = curPos;
            cw$hasPrevCam = true;
        } else {
            cw$hasPrevCam = false;
        }

        if (!cw$glowFailed && cfg.enableWeaponGlow && !cfg.useShaderNativeGlow) {
            List<FloatingWeaponWorldRenderer.ProjectedWeaponGlow> glows = FloatingWeaponWorldRenderer.getProjectedGlows();
            if (!glows.isEmpty()) {
                try {
                    if (cw$glowChain == null) {
                        cw$glowChain = new PostChain(
                                this.minecraft.getTextureManager(),
                                this.minecraft.getResourceManager(),
                                mainTarget,
                                CW_GLOW_CHAIN_ID
                        );
                        cw$glowChain.resize(mainTarget.width, mainTarget.height);
                        cw$bindDepthToChain(cw$glowChain, cw$depthCopy);
                    }
                    cw$uploadGlowUniforms(cw$glowChain, glows, mainTarget);
                    cw$glowChain.process(partialTicks);
                    ranAny = true;
                } catch (Throwable t) {
                    cw$glowFailed = true;
                    CinematicWheelMod.LOGGER.warn("Disabled classic weapon glow post-effect due to error: {}", t.toString());
                }
            }
        }

        if (ranAny) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, cw$depthCopy.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, mainTarget.frameBufferId);
            GL30.glBlitFramebuffer(0, 0, cw$depthCopy.width, cw$depthCopy.height, 0, 0, mainTarget.width, mainTarget.height, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            mainTarget.bindWrite(false);
        }
    }

    @Unique
    private void cw$uploadMotionBlurUniforms(
            PostChain chain,
            Matrix4f reprojMat,
            float camBlurScale,
            float objBlurScale,
            List<FloatingWeaponWorldRenderer.ProjectedWeaponMotion> motions,
            RenderTarget mainTarget
    ) {
        List<PostPass> passes = ((PostChainAccessor) chain).cinematicwheel$getPasses();
        if (passes == null) return;
        int count = (motions != null) ? Math.min(8, motions.size()) : 0;
        float aspect = (float) mainTarget.width / Math.max(1.0f, (float) mainTarget.height);
        reprojMat.get(cw$reprojFloats);

        for (PostPass pass : passes) {
            if (!"cw_motion_blur".equals(pass.getName())) continue;
            EffectInstance eff = pass.getEffect();
            if (eff == null) continue;
            eff.safeGetUniform("Col0").set(cw$reprojFloats[0], cw$reprojFloats[1], cw$reprojFloats[2], cw$reprojFloats[3]);
            eff.safeGetUniform("Col1").set(cw$reprojFloats[4], cw$reprojFloats[5], cw$reprojFloats[6], cw$reprojFloats[7]);
            eff.safeGetUniform("Col2").set(cw$reprojFloats[8], cw$reprojFloats[9], cw$reprojFloats[10], cw$reprojFloats[11]);
            eff.safeGetUniform("Col3").set(cw$reprojFloats[12], cw$reprojFloats[13], cw$reprojFloats[14], cw$reprojFloats[15]);
            eff.safeGetUniform("Params").set(camBlurScale, 0.11f, 0.05f, 192.0f);
            eff.safeGetUniform("ObjMeta").set((float) count, aspect, objBlurScale, 0.14f);
            for (int i = 0; i < 8; i++) {
                if (i < count) {
                    FloatingWeaponWorldRenderer.ProjectedWeaponMotion m = motions.get(i);
                    eff.safeGetUniform("WPos" + i).set(m.screenU(), m.screenVGl(), m.viewDist(), m.weaponHalfHeightNorm());
                    eff.safeGetUniform("WVel" + i).set(m.velU(), m.velV(), 0.0f, 0.0f);
                } else {
                    eff.safeGetUniform("WPos" + i).set(0.0f, 0.0f, 0.0f, 0.0f);
                    eff.safeGetUniform("WVel" + i).set(0.0f, 0.0f, 0.0f, 0.0f);
                }
            }
        }
    }

    @Unique
    private void cw$uploadDofUniforms(PostChain chain, float dimAmount, float blurAmount, Camera camera, float partialTicks, Matrix4f projMat) {
        List<PostPass> passes = ((PostChainAccessor) chain).cinematicwheel$getPasses();
        if (passes == null) return;

        float pvX = 0.0f, pvY = 0.0f, pvZ = -1.5f, pvValid = 0.0f;
        float projX = 1.0f, projY = 1.0f;
        if (this.minecraft.player != null && camera != null && projMat != null) {
            Vec3 camPos = camera.getPosition();
            Vec3 playerPos = this.minecraft.player.getPosition(partialTicks);
            double relX = playerPos.x - camPos.x;
            double relY = (playerPos.y + this.minecraft.player.getBbHeight() * 0.5) - camPos.y;
            double relZ = playerPos.z - camPos.z;
            cw$playerViewVec.set((float) relX, (float) relY, (float) relZ, 1.0f).mul(cw$viewRotMat);
            pvX = cw$playerViewVec.x;
            pvY = cw$playerViewVec.y;
            pvZ = cw$playerViewVec.z;
            pvValid = 1.0f;
            projX = Math.max(0.01f, Math.abs(projMat.m00()));
            projY = Math.max(0.01f, Math.abs(projMat.m11()));
        }

        float clampedDim = WheelState.clampCompat(dimAmount, 0.0f, 1.0f);
        float clampedBlur = WheelState.clampCompat(blurAmount, 0.0f, 1.0f);
        float actualFocusDist = (pvValid > 0.5f) ? WheelState.clampCompat(-pvZ, 0.55f, 3.50f) : 1.55f;

        for (PostPass pass : passes) {
            EffectInstance eff = pass.getEffect();
            if (eff == null) continue;
            String name = pass.getName();
            if ("cw_dof_coc".equals(name)) {
                eff.safeGetUniform("NearPlane").set(0.05f);
                eff.safeGetUniform("FarPlane").set(192.0f);
                eff.safeGetUniform("FocusDist").set(actualFocusDist);
                eff.safeGetUniform("FocalRange").set(0.95f);
            } else if ("cw_dof_bokeh".equals(name)) {
                eff.safeGetUniform("MaxBokehPx").set(18.0f);
                eff.safeGetUniform("BlendAmount").set(clampedBlur);
            } else if ("cw_dof_composite".equals(name)) {
                eff.safeGetUniform("NearPlane").set(0.05f);
                eff.safeGetUniform("FarPlane").set(192.0f);
                eff.safeGetUniform("FocusDist").set(actualFocusDist);
                eff.safeGetUniform("FocalRange").set(0.95f);
                eff.safeGetUniform("DimStrength").set(clampedDim);
                eff.safeGetUniform("BlendAmount").set(clampedBlur);
                eff.safeGetUniform("PlayerView").set(pvX, pvY, pvZ, pvValid);
                eff.safeGetUniform("ProjInfo").set(projX, projY, 0.0f, 0.0f);
            }
        }
    }

    @Unique
    private void cw$uploadGlowUniforms(PostChain chain, List<FloatingWeaponWorldRenderer.ProjectedWeaponGlow> glows, RenderTarget mainTarget) {
        List<PostPass> passes = ((PostChainAccessor) chain).cinematicwheel$getPasses();
        if (passes == null) return;

        int count = Math.min(8, glows.size());
        FloatingWeaponWorldRenderer.ProjectedWeaponGlow first = glows.get(0);
        float aspect = (float) mainTarget.width / Math.max(1.0f, (float) mainTarget.height);

        for (PostPass pass : passes) {
            String pname = pass.getName();
            if (!"cw_glow_mask".equals(pname) && !"cw_glow_composite".equals(pname)) continue;
            EffectInstance eff = pass.getEffect();
            if (eff == null) continue;
            eff.safeGetUniform("GlowMeta").set((float) count, first.r(), first.g(), first.b());
            eff.safeGetUniform("CamMeta").set(0.05f, 192.0f, aspect, first.enableStarFlare() ? 1.0f : 0.0f);
            for (int i = 0; i < 8; i++) {
                if (i < count) {
                    FloatingWeaponWorldRenderer.ProjectedWeaponGlow g = glows.get(i);
                    eff.safeGetUniform("WPos" + i).set(g.screenU(), g.screenVGl(), g.viewDist(), g.weaponHalfHeightNorm());
                    eff.safeGetUniform("WGlow" + i).set(g.halfHeightNorm(), g.glowIntensity(), g.focus(), g.flarePulse());
                } else {
                    eff.safeGetUniform("WPos" + i).set(0.0f, 0.0f, 0.0f, 0.0f);
                    eff.safeGetUniform("WGlow" + i).set(0.0f, 0.0f, 0.0f, 0.0f);
                }
            }
        }
    }
}
*///?}
