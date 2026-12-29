#version 150

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;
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

vec3 encodeMip(vec3 lin) {
    return pow(clamp(lin, 0.0, 1.0), vec3(1.0 / 2.2));
}

void main() {
    int count = int(GlowCount + 0.5);
    if (count <= 0) {
        fragColor = vec4(0.0);
        return;
    }

    float nearP = NearPlane;
    float farP = FarPlane;
    float aspect = max(0.25, Aspect);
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
            bestEnergy = max(bestEnergy, hit * intensity + (StarEnabled + wg.x + wg.z + wg.w) * 1e-7);
        }
    }

    if (bestEnergy <= 0.002) {
        fragColor = vec4(0.0);
        return;
    }

    vec2 onePx = 1.0 / max(OutSize, vec2(1.0));
    if (isDitheredDepth(texCoord, myDepth, nearP, farP, onePx)) {
        fragColor = vec4(0.0);
        return;
    }

    vec3 itemLin = srgbToLinear(texture(InSampler, texCoord).rgb);
    vec3 tintLin = srgbToLinear(vec3(GlowR, GlowG, GlowB));
    float tintMax = max(tintLin.r, max(tintLin.g, tintLin.b));
    float tintMin = min(tintLin.r, min(tintLin.g, tintLin.b));
    float tintSat = (tintMax > 0.001) ? (tintMax - tintMin) / tintMax : 0.0;

    float itemLuma = max(0.001, dot(itemLin, vec3(0.2126, 0.7152, 0.0722)));
    vec3 vividItem = mix(itemLin / max(itemLuma, 0.28), itemLin, 0.45);
    vividItem = clamp(vividItem, vec3(0.08), vec3(1.5));

    float tintWeight = mix(0.38, 0.85, clamp(tintSat, 0.0, 1.0));
    vec3 emitColor = mix(vividItem, tintLin, tintWeight);
    float emitLuma = dot(emitColor, vec3(0.2126, 0.7152, 0.0722));
    emitColor = max(vec3(0.0), mix(vec3(emitLuma), emitColor, 1.25));

    vec3 emitLin = emitColor * min(bestEnergy, 2.0) * 0.50;
    fragColor = vec4(encodeMip(emitLin), 1.0);
}
