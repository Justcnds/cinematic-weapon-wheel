#version 150

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;
uniform sampler2D BokehSampler;

uniform float NearPlane;
uniform float FarPlane;
uniform float FocusDist;
uniform float FocalRange;
uniform float DimStrength;
uniform float BlendAmount;
uniform float PlayerViewX;
uniform float PlayerViewY;
uniform float PlayerViewZ;
uniform float PlayerViewValid;
uniform float ProjX;
uniform float ProjY;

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

vec3 linearToSrgb(vec3 c) {
    c = c / (vec3(1.0) + max(vec3(0.0), c - vec3(0.90)) * 0.30);
    return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
}

void main() {
    vec3 sharpSrgb = texture(InSampler, texCoord).rgb;
    float rawDepth = texture(MainDepthSampler, texCoord).r;

    if (rawDepth <= 0.00001) {
        vec2 vigUv = (texCoord - vec2(0.5)) * vec2(1.08, 1.0);
        float vigMask = smoothstep(0.38, 0.98, length(vigUv));
        float dimAmt = clamp(DimStrength, 0.0, 1.0);
        vec3 lin = srgbToLinear(sharpSrgb) * (1.0 - vigMask * dimAmt * 0.55);
        fragColor = vec4(linearToSrgb(lin), 1.0);
        return;
    }

    float farCoc = 1.0;
    float nearCoc = 0.0;
    float dist = FarPlane;
    if (rawDepth < 0.99999) {
        dist = linearizeDepth(rawDepth, NearPlane, FarPlane);
        float farStart = FocusDist + FocalRange;
        float farEnd = farStart + 4.8;
        farCoc = clamp(smoothstep(farStart, farEnd, dist), 0.0, 1.0);
        float nearStart = max(0.35, FocusDist - FocalRange * 0.95);
        nearCoc = (1.0 - clamp(smoothstep(0.25, nearStart, dist), 0.0, 1.0)) * 0.85;
    }
    float coc = max(farCoc, nearCoc);

    float bgMask = 1.0;
    if (rawDepth < 0.99999) {
        if (PlayerViewValid > 0.5) {
            vec2 ndc = texCoord * 2.0 - 1.0;
            vec3 fragViewPos = vec3(
                    ndc.x * dist / max(0.01, ProjX),
                    ndc.y * dist / max(0.01, ProjY),
                    -dist
            );
            float radialDist = length(fragViewPos - vec3(PlayerViewX, PlayerViewY, PlayerViewZ));
            float nearRamp = smoothstep(1.35, 8.0, radialDist);
            float farRamp = smoothstep(1.35, 22.0, radialDist);
            float combined = mix(nearRamp, farRamp, 0.45);
            bgMask = combined * combined * (3.0 - 2.0 * combined);
        } else {
            bgMask = smoothstep(0.02, 0.85, farCoc);
        }
    }

    if (coc <= 0.01 && bgMask <= 0.004) {
        fragColor = vec4(sharpSrgb, 1.0);
        return;
    }

    vec3 sharpLin = srgbToLinear(sharpSrgb);
    vec3 bokehLin = srgbToLinear(texture(BokehSampler, texCoord).rgb);

    float mixWeight = smoothstep(0.02, 0.25, coc) * BlendAmount;
    vec3 outLin = mix(sharpLin, bokehLin, mixWeight);

    float dimAmount = clamp(DimStrength, 0.0, 1.0);
    float dimScale = clamp(dimAmount / 0.65, 0.0, 1.45);

    float bgLuma = dot(outLin, vec3(0.2126, 0.7152, 0.0722));
    float desatAmount = 0.36 * bgMask * clamp(max(BlendAmount, dimAmount), 0.0, 1.0);
    outLin = mix(outLin, vec3(bgLuma) * vec3(0.95, 0.98, 1.03), desatAmount);

    float minGain = pow(max(0.0, 1.0 - dimAmount * 0.988), 2.2);
    float bgShade = mix(1.0, minGain, bgMask);

    vec2 vigUv = (texCoord - vec2(0.5)) * vec2(1.08, 1.0);
    float vigMask = smoothstep(0.42, 1.02, length(vigUv)) * bgMask;
    float vigShade = 1.0 - vigMask * (0.30 * dimScale);

    outLin *= bgShade * vigShade;

    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    fragColor = vec4(clamp(linearToSrgb(outLin) + vec3(dither), 0.0, 1.0), 1.0);
}
