#version 150

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;
uniform vec2 OutSize;

uniform float CamBlurScale;
uniform float MaxCamBlurUv;
uniform float NearPlane;
uniform float FarPlane;
uniform float M00; uniform float M01; uniform float M03;
uniform float M10; uniform float M11; uniform float M13;
uniform float M20; uniform float M21; uniform float M23;
uniform float M30; uniform float M31; uniform float M33;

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

vec3 srgbToLinear(vec3 c) { return pow(max(c, vec3(0.0)), vec3(2.2)); }
vec3 linearToSrgb(vec3 c) { return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)); }

void main() {
    vec3 centerSrgb = texture(InSampler, texCoord).rgb;
    if (CamBlurScale <= 0.001) {
        fragColor = vec4(centerSrgb, 1.0);
        return;
    }

    float rawDepth = texture(MainDepthSampler, texCoord).r;
    float centerDist = linearizeDepth(rawDepth, NearPlane, FarPlane);

    float ndcZ = rawDepth * 2.0 - 1.0;
    vec4 curClip = vec4(texCoord * 2.0 - 1.0, ndcZ, 1.0);
    mat4 reproj = mat4(
        vec4(M00, M01, 0.0, M03),
        vec4(M10, M11, 0.0, M13),
        vec4(M20, M21, 0.0, M23),
        vec4(M30, M31, 0.0, M33)
    );
    vec4 prevClip = reproj * curClip;
    vec2 camVel = vec2(0.0);
    if (prevClip.w > 0.0001) {
        vec2 prevUv = (prevClip.xy / prevClip.w) * 0.5 + 0.5;
        camVel = (texCoord - prevUv) * CamBlurScale;
        float fgAtten = mix(0.25, 1.0, smoothstep(1.55, 2.45, centerDist));
        camVel *= fgAtten;
        float cSpeed = length(camVel);
        if (cSpeed > MaxCamBlurUv) {
            camVel *= (MaxCamBlurUv / cSpeed);
        }
    }

    float camPixelSpeed = length(camVel) * max(OutSize.x, OutSize.y);
    if (camPixelSpeed < 0.40) {
        fragColor = vec4(centerSrgb, 1.0);
        return;
    }

    float jitter = ign(gl_FragCoord.xy) - 0.5;
    vec3 centerLin = srgbToLinear(centerSrgb);
    int camSamples = int(clamp(ceil(camPixelSpeed * 0.45), 6.0, 14.0));
    vec3 accCam = centerLin;
    float wCamSum = 1.0;
    for (int i = 0; i < 14; i++) {
        if (i >= camSamples) break;
        float t = ((float(i) + 0.5 + jitter) / float(camSamples)) - 0.5;
        vec2 suv = clamp(texCoord + camVel * t, vec2(0.001), vec2(0.999));
        float sDist = linearizeDepth(texture(MainDepthSampler, suv).r, NearPlane, FarPlane);
        float depthDiff = abs(sDist - centerDist);
        float relTol = max(0.50, min(centerDist, sDist) * 0.40);
        float depthWeight = (centerDist < 2.2 && sDist > centerDist + 0.45)
                ? 0.08
                : (1.0 - smoothstep(relTol, relTol * 2.5, depthDiff) * 0.55);
        float w = depthWeight * (1.0 - abs(t) * 0.65);
        accCam += srgbToLinear(texture(InSampler, suv).rgb) * w;
        wCamSum += w;
    }
    vec3 outLin = accCam / max(wCamSum, 0.0001);
    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    fragColor = vec4(clamp(linearToSrgb(outLin) + vec3(dither), 0.0, 1.0), 1.0);
}
