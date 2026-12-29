#version 150

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;
uniform sampler2D MaskSampler;
uniform sampler2D BloomSampler;
uniform vec2 OutSize;
uniform vec2 InSize;

uniform float GlowCount;
uniform float GlowR;
uniform float GlowG;
uniform float GlowB;
uniform float NearPlane;
uniform float FarPlane;
uniform float Aspect;
uniform float StarEnabled;
uniform float W0X;
uniform float W0Y;
uniform float W0Z;
uniform float W0W;
uniform float W1X;
uniform float W1Y;
uniform float W1Z;
uniform float W1W;
uniform float W2X;
uniform float W2Y;
uniform float W2Z;
uniform float W2W;
uniform float W3X;
uniform float W3Y;
uniform float W3Z;
uniform float W3W;
uniform float W4X;
uniform float W4Y;
uniform float W4Z;
uniform float W4W;
uniform float W5X;
uniform float W5Y;
uniform float W5Z;
uniform float W5W;
uniform float W6X;
uniform float W6Y;
uniform float W6Z;
uniform float W6W;
uniform float W7X;
uniform float W7Y;
uniform float W7Z;
uniform float W7W;
uniform float G0X;
uniform float G0Y;
uniform float G0Z;
uniform float G0W;
uniform float G1X;
uniform float G1Y;
uniform float G1Z;
uniform float G1W;
uniform float G2X;
uniform float G2Y;
uniform float G2Z;
uniform float G2W;
uniform float G3X;
uniform float G3Y;
uniform float G3Z;
uniform float G3W;
uniform float G4X;
uniform float G4Y;
uniform float G4Z;
uniform float G4W;
uniform float G5X;
uniform float G5Y;
uniform float G5Z;
uniform float G5W;
uniform float G6X;
uniform float G6Y;
uniform float G6Z;
uniform float G6W;
uniform float G7X;
uniform float G7Y;
uniform float G7Z;
uniform float G7W;
vec4 getWPos(int i) {
    if (i == 0) return vec4(W0X, W0Y, W0Z, W0W);
    if (i == 1) return vec4(W1X, W1Y, W1Z, W1W);
    if (i == 2) return vec4(W2X, W2Y, W2Z, W2W);
    if (i == 3) return vec4(W3X, W3Y, W3Z, W3W);
    if (i == 4) return vec4(W4X, W4Y, W4Z, W4W);
    if (i == 5) return vec4(W5X, W5Y, W5Z, W5W);
    if (i == 6) return vec4(W6X, W6Y, W6Z, W6W);
    return vec4(W7X, W7Y, W7Z, W7W);
}
vec4 getWGlow(int i) {
    if (i == 0) return vec4(G0X, G0Y, G0Z, G0W);
    if (i == 1) return vec4(G1X, G1Y, G1Z, G1W);
    if (i == 2) return vec4(G2X, G2Y, G2Z, G2W);
    if (i == 3) return vec4(G3X, G3Y, G3Z, G3W);
    if (i == 4) return vec4(G4X, G4Y, G4Z, G4W);
    if (i == 5) return vec4(G5X, G5Y, G5Z, G5W);
    if (i == 6) return vec4(G6X, G6Y, G6Z, G6W);
    return vec4(G7X, G7Y, G7Z, G7W);
}

in vec2 texCoord;
out vec4 fragColor;

float linearizeDepth(float d, float nearP, float farP) {
    if (d >= 0.99999) return farP;
    return (nearP * farP) / max(0.0001, farP - d * (farP - nearP));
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

void main() {
    vec3 baseSrgb = texture(InSampler, texCoord).rgb;
    int count = int(GlowCount + 0.5);
    if (count <= 0) {
        fragColor = vec4(baseSrgb, 1.0);
        return;
    }

    float nearP = NearPlane;
    float farP = FarPlane;
    float aspect = max(0.25, Aspect);
    bool starEnabled = StarEnabled > 0.5;
    vec3 glowTintLin = srgbToLinear(vec3(GlowR, GlowG, GlowB));

    float myDepth = linearizeDepth(texture(MainDepthSampler, texCoord).r, nearP, farP);
    vec4 selfMask = texture(MaskSampler, texCoord);

    vec2 bt = 0.75 / max(OutSize * 0.5, vec2(1.0));
    vec3 bloomLin = (
        srgbToLinear(texture(BloomSampler, texCoord + vec2(-bt.x, -bt.y)).rgb) +
        srgbToLinear(texture(BloomSampler, texCoord + vec2( bt.x, -bt.y)).rgb) +
        srgbToLinear(texture(BloomSampler, texCoord + vec2(-bt.x,  bt.y)).rgb) +
        srgbToLinear(texture(BloomSampler, texCoord + vec2( bt.x,  bt.y)).rgb)
    ) * 0.25;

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

    float bloomLuma = max(bloomLin.r, max(bloomLin.g, bloomLin.b));
    float softTail = smoothstep(0.0005, 0.022, bloomLuma);
    vec3 smoothBloom = bloomLin * mix(0.55, 1.0, softTail);

    vec3 outerBloom = smoothBloom * 2.15 * (1.0 - onItemSelf * 0.78) * maxAllowedOcc;
    vec3 innerSheen = bloomLin * 0.45 * onItemSelf;
    vec3 starLin = mix(glowTintLin, vec3(1.0), 0.50) * starEnergy * (1.0 - onItemSelf * 0.75);

    vec3 addedLin = outerBloom + innerSheen + starLin;
    vec3 outLin = baseLin + addedLin / (vec3(1.0) + baseLin * 0.65 + addedLin * 0.32);

    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    vec3 finalSrgb = clamp(linearToSrgb(outLin) + vec3(dither), 0.0, 1.0);
    fragColor = vec4(finalSrgb, 1.0);
}
