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

bool isDitheredDepth(vec2 uv, float d, float nearP, float farP, vec2 onePx) {
    float dL = linearizeDepth(texture(MainDepthSampler, uv - vec2(onePx.x, 0.0)).r, nearP, farP);
    float dR = linearizeDepth(texture(MainDepthSampler, uv + vec2(onePx.x, 0.0)).r, nearP, farP);
    float dU = linearizeDepth(texture(MainDepthSampler, uv - vec2(0.0, onePx.y)).r, nearP, farP);
    float dD = linearizeDepth(texture(MainDepthSampler, uv + vec2(0.0, onePx.y)).r, nearP, farP);
    bool jL = abs(dL - d) > 0.22;
    bool jR = abs(dR - d) > 0.22;
    bool jU = abs(dU - d) > 0.22;
    bool jD = abs(dD - d) > 0.22;
    int jumps = int(jL) + int(jR) + int(jU) + int(jD);
    return (jL && jR) || (jU && jD) || (jumps >= 3);
}

vec3 srgbToLinear(vec3 c) {
    return pow(max(c, vec3(0.0)), vec3(2.2));
}

// Perceptual encoding for 8-bit intermediate bloom mips: preserves faint outer tails without banding
vec3 encodeMip(vec3 lin) {
    return pow(clamp(lin, 0.0, 1.0), vec3(1.0 / 2.2));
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
    int count = int(GlowMeta.x + 0.5);
    if (count <= 0) {
        fragColor = vec4(0.0);
        return;
    }

    float nearP = CamMeta.x;
    float farP = CamMeta.y;
    float aspect = max(0.25, CamMeta.z);
    float myDepth = linearizeDepth(texture(MainDepthSampler, texCoord).r, nearP, farP);

    float bestEnergy = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i >= count) break;
        vec4 wp = getWPos(i);
        vec4 wg = getWGlow(i);
        float intensity = wg.y;
        if (intensity <= 0.005) continue;

        vec2 centerUv = wp.xy;
        float viewDist = wp.z;
        float itemR = max(0.015, wp.w);

        vec2 delta = (texCoord - centerUv) * vec2(aspect, 1.0);
        float dist = length(delta);
        if (dist > itemR * 1.40) continue;

        float depthTol = max(0.07, itemR * 0.35);
        float depthHit = 1.0 - smoothstep(depthTol * 0.45, depthTol * 1.05, abs(myDepth - viewDist));
        float boundHit = 1.0 - smoothstep(itemR * 1.12, itemR * 1.40, dist);
        float hit = depthHit * boundHit;
        if (hit > 0.01) {
            bestEnergy = max(bestEnergy, hit * intensity);
        }
    }

    if (bestEnergy <= 0.002) {
        fragColor = vec4(0.0);
        return;
    }

    // Never emit weapon bloom from screen-door dithered terrain pixels sitting at weapon depth
    vec2 onePx = 1.0 / max(OutSize, vec2(1.0));
    if (isDitheredDepth(texCoord, myDepth, nearP, farP, onePx)) {
        fragColor = vec4(0.0);
        return;
    }

    // Extract the item's REAL luminous color and harmonize it with the user's F8 glow tint!
    // Keeps pink swords rosy-gold, diamond swords aqua-gold, cooked meat warm ember, dark Netherite crisp.
    vec3 itemLin = srgbToLinear(texture(InSampler, texCoord).rgb);
    vec3 tintLin = srgbToLinear(GlowMeta.yzw);
    float tintMax = max(tintLin.r, max(tintLin.g, tintLin.b));
    float tintMin = min(tintLin.r, min(tintLin.g, tintLin.b));
    float tintSat = (tintMax > 0.001) ? (tintMax - tintMin) / tintMax : 0.0;

    // Normalize item albedo so dark items (Netherite) still emit clean luminous bloom
    float itemLuma = max(0.001, dot(itemLin, vec3(0.2126, 0.7152, 0.0722)));
    vec3 vividItem = mix(itemLin / max(itemLuma, 0.28), itemLin, 0.45);
    vividItem = clamp(vividItem, vec3(0.08), vec3(1.5));

    // When F8 saturation is subtle, inherit ~60% of the item's true color; when F8 saturation is high, honor user hue
    float tintWeight = mix(0.38, 0.85, clamp(tintSat, 0.0, 1.0));
    vec3 emitColor = mix(vividItem, tintLin, tintWeight);
    // Boost purity slightly so bloom never looks muddy or gray
    float emitLuma = dot(emitColor, vec3(0.2126, 0.7152, 0.0722));
    emitColor = max(vec3(0.0), mix(vec3(emitLuma), emitColor, 1.25));

    // Scale into [0..1] linear headroom (supports F8 intensity up to 2.0 smoothly)
    vec3 emitLin = emitColor * min(bestEnergy, 2.0) * 0.50;
    fragColor = vec4(encodeMip(emitLin), 1.0);
}
