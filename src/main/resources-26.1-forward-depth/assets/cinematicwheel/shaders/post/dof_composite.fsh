#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;
uniform sampler2D BokehSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform DofConfig {
    float NearPlane;
    float FarPlane;
    float FocusDist;
    float FocalRange;
    float MaxBokehPx;
    float DimStrength;
    float BlendAmount;
    float Padding;
};

layout(std140) uniform RadialDimData {
    vec4 PlayerView; // xyz = player center in camera view space, w = 1.0 if valid
    vec4 ProjInfo;   // x = abs(proj.m00), y = abs(proj.m11)
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// MC 26.1 / 26.1.1 / 26.1.2 forward depth (near = 0.0, far = 1.0):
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
    c = c / (vec3(1.0) + max(vec3(0.0), c - vec3(0.90)) * 0.30);
    return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
}

void main() {
    vec3 sharpSrgb = texture(InSampler, texCoord).rgb;
    float rawDepth = texture(MainDepthSampler, texCoord).r;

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

    // True 3D spherical distance from the player's center (creates a smooth circular spotlight
    // around the player & weapon wheel instead of a flat horizontal depth line across the ground!)
    float bgMask = 1.0;
    if (rawDepth < 0.99999) {
        if (PlayerView.w > 0.5) {
            vec2 ndc = texCoord * 2.0 - 1.0;
            vec3 fragViewPos = vec3(
                    ndc.x * dist / max(0.01, ProjInfo.x),
                    ndc.y * dist / max(0.01, ProjInfo.y),
                    -dist
            );
            float radialDist = length(fragViewPos - PlayerView.xyz);
            // Wide, silky-soft progressive falloff: 100% bright within 1.35m (player + weapons),
            // smoothly deepening across mid-ground (1.35..8m) and far distance (1.35..22m)
            float nearRamp = smoothstep(1.35, 8.0, radialDist);
            float farRamp = smoothstep(1.35, 22.0, radialDist);
            float combined = mix(nearRamp, farRamp, 0.45);
            bgMask = combined * combined * (3.0 - 2.0 * combined);
        } else {
            bgMask = smoothstep(0.02, 0.85, farCoc);
        }
    }

    // Subject (player + ALL orbiting 3D weapons) stays 100.0% razor sharp & full bright!
    if (coc <= 0.01 && bgMask <= 0.004) {
        fragColor = vec4(sharpSrgb, 1.0);
        return;
    }

    vec3 sharpLin = srgbToLinear(sharpSrgb);
    vec3 bokehLin = srgbToLinear(texture(BokehSampler, texCoord).rgb);

    float mixWeight = smoothstep(0.02, 0.25, coc) * BlendAmount;
    vec3 outLin = mix(sharpLin, bokehLin, mixWeight);

    // Perceptual gamma-aware dimming: 100% reaches near pitch-black dramatic spotlight,
    // while keeping the player & orbiting weapons 100% vivid and bright in the center.
    float dimAmount = clamp(DimStrength, 0.0, 1.0);
    float dimScale = clamp(dimAmount / 0.65, 0.0, 1.45);

    // 1) Subtle cool-muted background micro-desaturation
    float bgLuma = dot(outLin, vec3(0.2126, 0.7152, 0.0722));
    float desatAmount = 0.36 * bgMask * clamp(max(BlendAmount, dimAmount), 0.0, 1.0);
    outLin = mix(outLin, vec3(bgLuma) * vec3(0.95, 0.98, 1.03), desatAmount);

    // 2) Spherical radial background dimming (bright near player, progressively darker farther away)
    float minGain = pow(max(0.0, 1.0 - dimAmount * 0.988), 2.2);
    float bgShade = mix(1.0, minGain, bgMask);

    // 3) Gentle radial vignette only on darkened outer background (never clips the bright player core)
    vec2 vigUv = (texCoord - vec2(0.5)) * vec2(1.08, 1.0);
    float vigMask = smoothstep(0.42, 1.02, length(vigUv)) * bgMask;
    float vigShade = 1.0 - vigMask * (0.30 * dimScale);

    outLin *= bgShade * vigShade;

    // Triangular-PDF IGN dithering eliminates 8-bit quantization banding in smooth dark bokeh gradients
    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    vec3 finalSrgb = clamp(linearToSrgb(outLin) + vec3(dither), 0.0, 1.0);
    fragColor = vec4(finalSrgb, 1.0);
}
