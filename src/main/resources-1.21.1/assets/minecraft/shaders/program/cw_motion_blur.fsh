#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;
uniform vec2 OutSize;

uniform vec4 Col0;
uniform vec4 Col1;
uniform vec4 Col2;
uniform vec4 Col3;
uniform vec4 Params;
uniform vec4 ObjMeta;
uniform vec4 WPos0;
uniform vec4 WPos1;
uniform vec4 WPos2;
uniform vec4 WPos3;
uniform vec4 WPos4;
uniform vec4 WPos5;
uniform vec4 WPos6;
uniform vec4 WPos7;
uniform vec4 WVel0;
uniform vec4 WVel1;
uniform vec4 WVel2;
uniform vec4 WVel3;
uniform vec4 WVel4;
uniform vec4 WVel5;
uniform vec4 WVel6;
uniform vec4 WVel7;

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

float ign(vec2 px) {
    vec3 magic = vec3(0.06711056, 0.00583715, 52.9829189);
    return fract(magic.z * fract(dot(px, magic.xy)));
}

vec3 srgbToLinear(vec3 c) { return pow(max(c, vec3(0.0)), vec3(2.2)); }
vec3 linearToSrgb(vec3 c) { return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)); }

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

vec4 getWVel(int i) {
    if (i == 0) return WVel0;
    if (i == 1) return WVel1;
    if (i == 2) return WVel2;
    if (i == 3) return WVel3;
    if (i == 4) return WVel4;
    if (i == 5) return WVel5;
    if (i == 6) return WVel6;
    return WVel7;
}

void main() {
    vec3 centerSrgb = texture(DiffuseSampler, texCoord).rgb;
    float camBlurScale = Params.x;
    float objBlurScale = ObjMeta.z;
    if (camBlurScale <= 0.001 && objBlurScale <= 0.001) {
        fragColor = vec4(centerSrgb, 1.0);
        return;
    }

    float maxCamBlurUv = Params.y;
    float nearP = Params.z;
    float farP = Params.w;
    int weaponCount = int(ObjMeta.x + 0.5);
    float aspect = max(0.25, ObjMeta.y);
    float maxObjBlurUv = ObjMeta.w;

    float rawDepth = texture(MainDepthSampler, texCoord).r;
    float centerDist = linearizeDepth(rawDepth, nearP, farP);

    // 1) Camera depth-reprojection velocity (Standard-Z NDC: z = rawDepth * 2 - 1)
    vec2 camVel = vec2(0.0);
    if (camBlurScale > 0.001) {
        float ndcZ = rawDepth * 2.0 - 1.0;
        vec4 curClip = vec4(texCoord * 2.0 - 1.0, ndcZ, 1.0);
        mat4 reproj = mat4(Col0, Col1, Col2, Col3);
        vec4 prevClip = reproj * curClip;
        if (prevClip.w > 0.0001) {
            vec2 prevUv = (prevClip.xy / prevClip.w) * 0.5 + 0.5;
            camVel = (texCoord - prevUv) * camBlurScale;
            float fgAtten = mix(0.25, 1.0, smoothstep(1.55, 2.45, centerDist));
            camVel *= fgAtten;
            float cSpeed = length(camVel);
            if (cSpeed > maxCamBlurUv) {
                camVel *= (maxCamBlurUv / cSpeed);
            }
        }
    }

    // 2) Per-Object Weapon Wheel orbital velocity
    vec2 bestObjVel = vec2(0.0);
    float bestObjMask = 0.0;
    float bestObjDepth = 999.0;
    float bestObjSpeed = 0.0;

    if (weaponCount > 0 && objBlurScale > 0.001) {
        for (int i = 0; i < 8; i++) {
            if (i >= weaponCount) break;
            vec4 wp = getWPos(i);
            vec4 wv = getWVel(i);
            vec2 v = wv.xy * objBlurScale;
            float vLen = length(v);
            if (vLen < 0.0018) continue;
            if (vLen > maxObjBlurUv) {
                v *= (maxObjBlurUv / vLen);
                vLen = maxObjBlurUv;
            }

            float occ = smoothstep(wp.z - 0.14, wp.z - 0.03, centerDist);
            if (occ <= 0.01) continue;

            vec2 delta = (texCoord - wp.xy) * vec2(aspect, 1.0);
            vec2 vAsp = v * vec2(aspect, 1.0);
            float segLenSq = dot(vAsp, vAsp);
            float projT = (segLenSq > 1e-7) ? clamp(dot(delta, vAsp) / segLenSq, -0.58, 0.58) : 0.0;
            vec2 closest = delta - vAsp * projT;
            float capDist = length(closest);

            float r = max(0.025, wp.w);
            float capMask = 1.0 - smoothstep(r * 1.05, r * 1.65, capDist);
            float m = capMask * occ;
            if (m > 0.01 && vLen * m > bestObjSpeed * bestObjMask) {
                bestObjVel = v;
                bestObjMask = m;
                bestObjDepth = wp.z;
                bestObjSpeed = vLen;
            }
        }
    }

    float jitter = ign(gl_FragCoord.xy) - 0.5;
    vec2 onePx = 1.0 / max(OutSize, vec2(1.0));
    vec3 centerLin = srgbToLinear(centerSrgb);

    // Stage 1: Camera motion blur
    float camPixelSpeed = length(camVel) * max(OutSize.x, OutSize.y);
    vec3 camLin = centerLin;
    if (camPixelSpeed >= 0.40) {
        int camSamples = int(clamp(ceil(camPixelSpeed * 0.45), 6.0, 14.0));
        vec3 accCam = centerLin;
        float wCamSum = 1.0;
        for (int i = 0; i < 14; i++) {
            if (i >= camSamples) break;
            float t = ((float(i) + 0.5 + jitter) / float(camSamples)) - 0.5;
            vec2 suv = clamp(texCoord + camVel * t, vec2(0.001), vec2(0.999));
            float sDist = linearizeDepth(texture(MainDepthSampler, suv).r, nearP, farP);
            float depthDiff = abs(sDist - centerDist);
            float relTol = max(0.50, min(centerDist, sDist) * 0.40);
            float depthWeight = (centerDist < 2.2 && sDist > centerDist + 0.45)
                    ? 0.08
                    : (1.0 - smoothstep(relTol, relTol * 2.5, depthDiff) * 0.55);
            float w = depthWeight * (1.0 - abs(t) * 0.65);
            accCam += srgbToLinear(texture(DiffuseSampler, suv).rgb) * w;
            wCamSum += w;
        }
        camLin = accCam / max(wCamSum, 0.0001);
    }

    // Stage 2: Per-object weapon trail blur
    vec3 outLin = camLin;
    float objPixelSpeed = bestObjSpeed * max(OutSize.x, OutSize.y);
    if (bestObjMask > 0.01 && objPixelSpeed >= 0.40) {
        float centerIsWeapon = 0.0;
        if (abs(centerDist - bestObjDepth) < 0.20) {
            if (!isDitheredDepth(texCoord, centerDist, nearP, farP, onePx)) {
                centerIsWeapon = 1.0 - smoothstep(0.08, 0.20, abs(centerDist - bestObjDepth));
            }
        }

        int objSamples = int(clamp(ceil(objPixelSpeed * 0.45), 6.0, 14.0));
        vec3 weaponAcc = centerLin * centerIsWeapon;
        float weaponWSum = centerIsWeapon;
        float totalEnv = 1.0;

        for (int i = 0; i < 14; i++) {
            if (i >= objSamples) break;
            float t = ((float(i) + 0.5 + jitter) / float(objSamples)) - 0.5;
            vec2 suv = clamp(texCoord + bestObjVel * t, vec2(0.001), vec2(0.999));
            float sDist = linearizeDepth(texture(MainDepthSampler, suv).r, nearP, farP);
            float envelope = 1.0 - abs(t) * 0.65;
            totalEnv += envelope;

            if (abs(sDist - bestObjDepth) < 0.20) {
                if (!isDitheredDepth(suv, sDist, nearP, farP, onePx)) {
                    float notOccluded = smoothstep(bestObjDepth - 0.12, bestObjDepth - 0.02, sDist);
                    float hitWeapon = (1.0 - smoothstep(0.08, 0.20, abs(sDist - bestObjDepth))) * notOccluded;
                    float w = hitWeapon * envelope;
                    weaponAcc += srgbToLinear(texture(DiffuseSampler, suv).rgb) * w;
                    weaponWSum += w;
                }
            }
        }

        if (weaponWSum > 0.001) {
            vec3 weaponAvg = weaponAcc / weaponWSum;
            float trailCoverage = clamp((weaponWSum / max(totalEnv, 0.001)) * 1.35, 0.0, 1.0);
            float blendAlpha = max(centerIsWeapon * 0.85, trailCoverage) * bestObjMask;
            outLin = mix(camLin, weaponAvg, blendAlpha);
        }
    }

    if (camPixelSpeed < 0.40 && (bestObjMask <= 0.01 || objPixelSpeed < 0.40)) {
        fragColor = vec4(centerSrgb, 1.0);
        return;
    }

    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    vec3 outSrgb = clamp(linearToSrgb(outLin) + vec3(dither), 0.0, 1.0);
    fragColor = vec4(outSrgb, 1.0);
}
