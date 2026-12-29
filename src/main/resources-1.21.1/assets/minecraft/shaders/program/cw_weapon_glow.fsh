#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

uniform vec4 GlowMeta;
uniform vec4 CamMeta;
uniform vec4 WPos0;
uniform vec4 WPos1;
uniform vec4 WPos2;
uniform vec4 WPos3;
uniform vec4 WPos4;
uniform vec4 WPos5;
uniform vec4 WPos6;
uniform vec4 WPos7;
uniform vec4 WGlow0;
uniform vec4 WGlow1;
uniform vec4 WGlow2;
uniform vec4 WGlow3;
uniform vec4 WGlow4;
uniform vec4 WGlow5;
uniform vec4 WGlow6;
uniform vec4 WGlow7;

in vec2 texCoord;
out vec4 fragColor;

float linearizeDepth(float d, float nearP, float farP) {
    if (d >= 0.99999) return farP;
    return (nearP * farP) / max(0.0001, farP - d * (farP - nearP));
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

const vec2 RING16[16] = vec2[16](
    vec2( 1.0000,  0.0000), vec2( 0.9239,  0.3827), vec2( 0.7071,  0.7071), vec2( 0.3827,  0.9239),
    vec2( 0.0000,  1.0000), vec2(-0.3827,  0.9239), vec2(-0.7071,  0.7071), vec2(-0.9239,  0.3827),
    vec2(-1.0000,  0.0000), vec2(-0.9239, -0.3827), vec2(-0.7071, -0.7071), vec2(-0.3827, -0.9239),
    vec2( 0.0000, -1.0000), vec2( 0.3827, -0.9239), vec2( 0.7071, -0.7071), vec2( 0.9239, -0.3827)
);

void main() {
    vec3 baseSrgb = texture(DiffuseSampler, texCoord).rgb;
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

    float rawD = texture(MainDepthSampler, texCoord).r;
    bool depthValid = (rawD > 0.00001);
    float myDepth = depthValid ? linearizeDepth(rawD, nearP, farP) : farP;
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

        float occ = depthValid ? smoothstep(viewDist - 0.16, viewDist - 0.05, myDepth) : 1.0;
        if (occ <= 0.001) continue;

        vec2 delta = (texCoord - centerUv) * vec2(aspect, 1.0);
        float distFromCenter = length(delta);
        float maxReach = itemR * 1.65 + glowR * 1.15;
        if (distFromCenter > maxReach) continue;

        float scaledIntensity = min(intensity, 1.5) * 0.62 + max(0.0, intensity - 1.5) * 0.22;
        vec3 weaponGlow = vec3(0.0);

        if (depthValid) {
            float depthTol = max(0.18, itemR * 0.65);
            float onItemSelf = (1.0 - smoothstep(depthTol * 0.55, depthTol * 1.15, abs(myDepth - viewDist)))
                    * (1.0 - smoothstep(itemR * 1.25, itemR * 1.60, distFromCenter));

            float silAccum = 0.0;
            float weightSum = 0.0;
            float itemBoundR = itemR * 1.55;

            float r1 = glowR * 0.24;
            for (int k = 0; k < 16; k += 2) {
                vec2 sUv = texCoord + RING16[k] * r1 * invAspect;
                if (length((sUv - centerUv) * vec2(aspect, 1.0)) < itemBoundR) {
                    float sDepth = linearizeDepth(texture(MainDepthSampler, sUv).r, nearP, farP);
                    silAccum += (1.0 - smoothstep(depthTol * 0.55, depthTol * 1.20, abs(sDepth - viewDist))) * 1.35;
                }
                weightSum += 1.35;
            }
            float r2 = glowR * 0.56;
            for (int k = 1; k < 16; k += 2) {
                vec2 sUv = texCoord + RING16[k] * r2 * invAspect;
                if (length((sUv - centerUv) * vec2(aspect, 1.0)) < itemBoundR) {
                    float sDepth = linearizeDepth(texture(MainDepthSampler, sUv).r, nearP, farP);
                    silAccum += (1.0 - smoothstep(depthTol * 0.55, depthTol * 1.20, abs(sDepth - viewDist))) * 0.85;
                }
                weightSum += 0.85;
            }
            float r3 = glowR * 0.96;
            for (int k = 0; k < 16; k += 2) {
                vec2 sUv = texCoord + RING16[k] * r3 * invAspect;
                if (length((sUv - centerUv) * vec2(aspect, 1.0)) < itemBoundR) {
                    float sDepth = linearizeDepth(texture(MainDepthSampler, sUv).r, nearP, farP);
                    silAccum += (1.0 - smoothstep(depthTol * 0.55, depthTol * 1.20, abs(sDepth - viewDist))) * 0.42;
                }
                weightSum += 0.42;
            }

            float silField = clamp(silAccum / max(0.001, weightSum), 0.0, 1.0);
            float outerHalo = pow(silField, 0.82) * (1.0 - onItemSelf * 0.88);
            float itemEdgeRim = onItemSelf * (0.12 + 0.24 * (1.0 - silField));
            weaponGlow = glowTintLin * (outerHalo * scaledIntensity * 1.25);
            weaponGlow += mix(baseLin, glowTintLin, 0.35) * (itemEdgeRim * scaledIntensity * 0.70);

            if (starEnabled && focus > 0.04) {
                vec2 fDelta = delta / max(0.01, glowR * 0.88);
                float hStreak = exp(-abs(fDelta.y) * 14.0) * exp(-abs(fDelta.x) * 2.6);
                float vStreak = exp(-abs(fDelta.x) * 16.0) * exp(-abs(fDelta.y) * 4.5) * 0.45;
                float flare = (hStreak + vStreak) * focus * flarePulse * min(1.2, intensity) * 0.36;
                flare *= (1.0 - onItemSelf * 0.65);
                weaponGlow += mix(glowTintLin, vec3(1.0), 0.45) * flare;
            }
        } else {
            // Soft radial glow fallback when shader pack cleared depth buffer
            float nr = distFromCenter / max(0.01, glowR);
            float halo = exp(-nr * nr * 3.2);
            weaponGlow = glowTintLin * (halo * scaledIntensity * 0.85);
            if (starEnabled && focus > 0.04) {
                vec2 fDelta = delta / max(0.01, glowR * 0.88);
                float hStreak = exp(-abs(fDelta.y) * 14.0) * exp(-abs(fDelta.x) * 2.6);
                float vStreak = exp(-abs(fDelta.x) * 16.0) * exp(-abs(fDelta.y) * 4.5) * 0.45;
                weaponGlow += mix(glowTintLin, vec3(1.0), 0.45) * (hStreak + vStreak) * focus * flarePulse * min(1.2, intensity) * 0.30;
            }
        }

        addedGlowLin += weaponGlow * occ;
    }

    vec3 outLin = baseLin + addedGlowLin / (vec3(1.0) + baseLin * 0.85 + addedGlowLin * 0.45);
    fragColor = vec4(linearToSrgb(outLin), 1.0);
}
