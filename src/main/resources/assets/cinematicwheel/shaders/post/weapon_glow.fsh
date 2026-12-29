#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform WeaponGlowData {
    vec4 GlowMeta; // x=count, y=r, z=g, w=b
    vec4 CamMeta;  // x=nearPlane, y=farPlane, z=aspect, w=starFlareEnabled
    vec4 WPos0;    // x=screenU, y=screenV (OpenGL bottom-up), z=viewDist, w=weaponHalfH
    vec4 WPos1;
    vec4 WPos2;
    vec4 WPos3;
    vec4 WPos4;
    vec4 WPos5;
    vec4 WPos6;
    vec4 WPos7;
    vec4 WGlow0;   // x=glowHalfH, y=glowIntensity, z=focus, w=flarePulse
    vec4 WGlow1;
    vec4 WGlow2;
    vec4 WGlow3;
    vec4 WGlow4;
    vec4 WGlow5;
    vec4 WGlow6;
    vec4 WGlow7;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// MC 26.4.1 Reverse-Z (zZeroToOne = true, near = 1.0, far = 0.0):
float linearizeDepth(float d, float nearP, float farP) {
    if (d <= 0.00001) return farP;
    return (nearP * farP) / max(0.0001, nearP + d * (farP - nearP));
}

vec3 srgbToLinear(vec3 c) {
    return pow(max(c, vec3(0.0)), vec3(2.2));
}

vec3 linearToSrgb(vec3 c) {
    return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
}

vec4 getWPos(int i) {
    if (i == 0) return WPos0;
    if (i == 1) return WPos1;
    if (i == 2) return WPos2;
    if (i == 3) return WPos3;
    if (i == 4) return WPos4;
    if (i == 5) return WPos5;
    if (i == 6) return WPos6;
    return WPos7;
}

vec4 getWGlow(int i) {
    if (i == 0) return WGlow0;
    if (i == 1) return WGlow1;
    if (i == 2) return WGlow2;
    if (i == 3) return WGlow3;
    if (i == 4) return WGlow4;
    if (i == 5) return WGlow5;
    if (i == 6) return WGlow6;
    return WGlow7;
}

// 16-direction unit ring for smooth silhouette contour expansion
const vec2 RING16[16] = vec2[16](
    vec2( 1.0000,  0.0000), vec2( 0.9239,  0.3827), vec2( 0.7071,  0.7071), vec2( 0.3827,  0.9239),
    vec2( 0.0000,  1.0000), vec2(-0.3827,  0.9239), vec2(-0.7071,  0.7071), vec2(-0.9239,  0.3827),
    vec2(-1.0000,  0.0000), vec2(-0.9239, -0.3827), vec2(-0.7071, -0.7071), vec2(-0.3827, -0.9239),
    vec2( 0.0000, -1.0000), vec2( 0.3827, -0.9239), vec2( 0.7071, -0.7071), vec2( 0.9239, -0.3827)
);

void main() {
    vec3 baseSrgb = texture(InSampler, texCoord).rgb;
    int count = int(GlowMeta.x + 0.5);
    if (count <= 0) {
        fragColor = vec4(baseSrgb, 1.0);
        return;
    }

    float nearP = CamMeta.x;
    float farP = CamMeta.y;
    float aspect = max(0.25, CamMeta.z);
    bool starEnabled = CamMeta.w > 0.5;
    vec3 glowTintLin = srgbToLinear(GlowMeta.yzw);

    float myDepth = linearizeDepth(texture(MainDepthSampler, texCoord).r, nearP, farP);
    vec3 baseLin = srgbToLinear(baseSrgb);
    vec3 addedGlowLin = vec3(0.0);

    vec2 invAspect = vec2(1.0 / aspect, 1.0);

    for (int i = 0; i < 8; i++) {
        if (i >= count) break;
        vec4 wp = getWPos(i);
        vec4 wg = getWGlow(i);

        float intensity = wg.y;
        float glowR = wg.x;
        if (intensity <= 0.005 || glowR <= 0.002) continue;

        vec2 centerUv = wp.xy;
        float viewDist = wp.z;
        float itemR = max(0.015, wp.w);
        float focus = wg.z;
        float flarePulse = wg.w;

        // 1) STRICT HARDWARE DEPTH OCCLUSION:
        // If player body, cape, or any foreground geometry is closer than this weapon,
        // occlude its glow cleanly so hidden weapons NEVER bleed through the player!
        float occ = smoothstep(viewDist - 0.16, viewDist - 0.05, myDepth);
        if (occ <= 0.001) continue;

        // Fast bounding-box reject in aspect-corrected screen space
        vec2 delta = (texCoord - centerUv) * vec2(aspect, 1.0);
        float distFromCenter = length(delta);
        float maxReach = itemR * 1.65 + glowR * 1.15;
        if (distFromCenter > maxReach) continue;

        // Check if current pixel lies directly on this 3D weapon's silhouette surface
        float depthTol = max(0.18, itemR * 0.65);
        float onItemSelf = (1.0 - smoothstep(depthTol * 0.55, depthTol * 1.15, abs(myDepth - viewDist)))
                * (1.0 - smoothstep(itemR * 1.25, itemR * 1.60, distFromCenter));

        // 2) TRUE 3D ITEM-SILHOUETTE CONTOUR BLOOM:
        // Sample 3 concentric rings around texCoord to gather weapon-silhouette coverage.
        // Because we test MainDepthSampler against viewDist at each tap, the resulting halo
        // follows the EXACT 3D rotated shape of the sword/bow/rabbit/shield rather than a circle!
        float silAccum = 0.0;
        float weightSum = 0.0;
        float itemBoundR = itemR * 1.55;

        // Ring 1 (tight contour hugging edges): 8 taps at 0.24 * glowR
        float r1 = glowR * 0.24;
        for (int k = 0; k < 16; k += 2) {
            vec2 off = RING16[k] * r1 * invAspect;
            vec2 sUv = texCoord + off;
            float sDist = length((sUv - centerUv) * vec2(aspect, 1.0));
            if (sDist < itemBoundR) {
                float sDepth = linearizeDepth(texture(MainDepthSampler, sUv).r, nearP, farP);
                float hit = 1.0 - smoothstep(depthTol * 0.55, depthTol * 1.20, abs(sDepth - viewDist));
                silAccum += hit * 1.35;
            }
            weightSum += 1.35;
        }

        // Ring 2 (mid soft aura): 8 staggered taps at 0.56 * glowR
        float r2 = glowR * 0.56;
        for (int k = 1; k < 16; k += 2) {
            vec2 off = RING16[k] * r2 * invAspect;
            vec2 sUv = texCoord + off;
            float sDist = length((sUv - centerUv) * vec2(aspect, 1.0));
            if (sDist < itemBoundR) {
                float sDepth = linearizeDepth(texture(MainDepthSampler, sUv).r, nearP, farP);
                float hit = 1.0 - smoothstep(depthTol * 0.55, depthTol * 1.20, abs(sDepth - viewDist));
                silAccum += hit * 0.85;
            }
            weightSum += 0.85;
        }

        // Ring 3 (wide atmospheric outer falloff): 8 taps at 0.96 * glowR
        float r3 = glowR * 0.96;
        for (int k = 0; k < 16; k += 2) {
            vec2 off = RING16[k] * r3 * invAspect;
            vec2 sUv = texCoord + off;
            float sDist = length((sUv - centerUv) * vec2(aspect, 1.0));
            if (sDist < itemBoundR) {
                float sDepth = linearizeDepth(texture(MainDepthSampler, sUv).r, nearP, farP);
                float hit = 1.0 - smoothstep(depthTol * 0.55, depthTol * 1.20, abs(sDepth - viewDist));
                silAccum += hit * 0.42;
            }
            weightSum += 0.42;
        }

        float silField = clamp(silAccum / max(0.001, weightSum), 0.0, 1.0);
        // Smooth organic falloff curve
        float outerHalo = pow(silField, 0.82) * (1.0 - onItemSelf * 0.88);

        // Gentle, non-blowout surface emissive lift on the item itself (preserves pixel details!)
        float itemEdgeRim = onItemSelf * (0.12 + 0.24 * (1.0 - silField));
        float scaledIntensity = min(intensity, 1.5) * 0.62 + max(0.0, intensity - 1.5) * 0.22;

        vec3 weaponGlow = glowTintLin * (outerHalo * scaledIntensity * 1.25);
        // Subtle warm-tinted lift on the item surface itself so dark shaders still read clearly
        weaponGlow += mix(baseLin, glowTintLin, 0.35) * (itemEdgeRim * scaledIntensity * 0.70);

        // 3) Optional depth-occluded anamorphic star flare on selected weapon (never bleeds through player!)
        if (starEnabled && focus > 0.04) {
            vec2 fDelta = delta / max(0.01, glowR * 0.88);
            float hStreak = exp(-abs(fDelta.y) * 14.0) * exp(-abs(fDelta.x) * 2.6);
            float vStreak = exp(-abs(fDelta.x) * 16.0) * exp(-abs(fDelta.y) * 4.5) * 0.45;
            float flare = (hStreak + vStreak) * focus * flarePulse * min(1.2, intensity) * 0.36;
            // Attenuate flare over the item center so it never burns the sprite to flat white
            flare *= (1.0 - onItemSelf * 0.65);
            weaponGlow += mix(glowTintLin, vec3(1.0), 0.45) * flare;
        }

        addedGlowLin += weaponGlow * occ;
    }

    // Soft-knee filmic bloom compositing: luminous & saturated without ugly flat-white clipping!
    vec3 outLin = baseLin + addedGlowLin / (vec3(1.0) + baseLin * 0.85 + addedGlowLin * 0.45);
    fragColor = vec4(linearToSrgb(outLin), 1.0);
}
