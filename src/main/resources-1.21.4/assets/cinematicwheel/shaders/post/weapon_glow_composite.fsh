#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;
uniform sampler2D MaskSampler;
uniform sampler2D BloomSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform WeaponGlowData {
    vec4 GlowMeta; // x=count, y=r, z=g, w=b
    vec4 CamMeta;  // x=nearPlane, y=farPlane, z=aspect, w=starFlareEnabled
    vec4 WPos0;    // x=screenU, y=screenVGl, z=viewDist, w=weaponHalfH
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

float linearizeDepth(float d, float nearP, float farP) {
    if (d <= 0.00001) return farP;
    return (nearP * farP) / max(0.0001, nearP + d * (farP - nearP));
}

float ign(vec2 px) {
    vec3 magic = vec3(0.06711056, 0.00583715, 52.9829189);
    return fract(magic.z * fract(dot(px, magic.xy)));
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
    vec4 selfMask = texture(MaskSampler, texCoord);

    // Final 4-tap rotated tent filter on BloomSampler eliminates any bilinear diamond artifacts
    vec2 bt = 0.75 / max(OutSize * 0.5, vec2(1.0));
    vec3 bloomLin = (
        srgbToLinear(texture(BloomSampler, texCoord + vec2(-bt.x, -bt.y)).rgb) +
        srgbToLinear(texture(BloomSampler, texCoord + vec2( bt.x, -bt.y)).rgb) +
        srgbToLinear(texture(BloomSampler, texCoord + vec2(-bt.x,  bt.y)).rgb) +
        srgbToLinear(texture(BloomSampler, texCoord + vec2( bt.x,  bt.y)).rgb)
    ) * 0.25;

    // Hardware depth occlusion: find whether any weapon whose bloom reaches this pixel is in front of myDepth.
    // Smoothly prevents hidden weapons behind the player body/cape from bleeding glow through!
    float maxAllowedOcc = 0.0;
    float starEnergy = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i >= count) break;
        vec4 wp = getWPos(i);
        vec4 wg = getWGlow(i);
        if (wg.y <= 0.005) continue;

        vec2 delta = (texCoord - wp.xy) * vec2(aspect, 1.0);
        float dist = length(delta);
        float reach = max(0.03, wp.w) * 2.0 + max(0.24, wg.x * 3.0);
        if (dist > reach) continue;

        // Smooth radial envelope + gentle depth transition prevents sharp diagonal cutoffs on the player's arm/body
        float radialAtten = 1.0 - smoothstep(reach * 0.42, reach, dist);
        float occ = smoothstep(wp.z - 0.30, wp.z - 0.01, myDepth);
        maxAllowedOcc = max(maxAllowedOcc, occ * radialAtten);

        if (starEnabled && wg.z > 0.04 && occ > 0.01) {
            vec2 fDelta = delta / max(0.02, wg.x * 1.05);
            float hStreak = exp(-abs(fDelta.y) * 18.0) * exp(-abs(fDelta.x) * 2.4);
            float vStreak = exp(-abs(fDelta.x) * 20.0) * exp(-abs(fDelta.y) * 4.5) * 0.38;
            float flare = (hStreak + vStreak) * wg.z * wg.w * min(1.2, wg.y) * 0.30;
            starEnergy += flare * occ * radialAtten;
        }
    }

    float onItemSelf = selfMask.a;
    vec3 baseLin = srgbToLinear(baseSrgb);

    // Soft exponential toe melts the faintest outer bloom tail seamlessly into dark textures
    float bloomLuma = max(bloomLin.r, max(bloomLin.g, bloomLin.b));
    float softTail = smoothstep(0.0005, 0.022, bloomLuma);
    vec3 smoothBloom = bloomLin * mix(0.55, 1.0, softTail);

    // Physical optical bloom energy (scaled back from [0..1] mip headroom)
    vec3 outerBloom = smoothBloom * 2.15 * (1.0 - onItemSelf * 0.78) * maxAllowedOcc;
    // Gentle self-emissive sheen on the item surface itself (keeps crisp texture detail, zero blowout)
    vec3 innerSheen = bloomLin * 0.45 * onItemSelf;
    vec3 starLin = mix(glowTintLin, vec3(1.0), 0.50) * starEnergy * (1.0 - onItemSelf * 0.75);

    vec3 addedLin = outerBloom + innerSheen + starLin;

    // Soft-knee filmic bloom compositing: vibrant optical glow without clipping highlights to flat white
    vec3 outLin = baseLin + addedLin / (vec3(1.0) + baseLin * 0.65 + addedLin * 0.32);

    // Triangular-PDF Interleaved Gradient Noise dithering: completely eliminates 8-bit color banding!
    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    vec3 finalSrgb = clamp(linearToSrgb(outLin) + vec3(dither), 0.0, 1.0);
    fragColor = vec4(finalSrgb, 1.0);
}
