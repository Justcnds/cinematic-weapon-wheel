#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D MainDepthSampler;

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

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// MC 26.1 / 26.1.1 / 26.1.2 forward depth (near = 0.0, far = 1.0):
// Projection.getMatrix calls setPerspective(fov, aspect, zNear, zFar, isZZeroToOne).
float linearizeDepth(float d, float nearP, float farP) {
    if (d >= 0.99999) return farP;
    return (nearP * farP) / max(0.0001, farP - d * (farP - nearP));
}

vec3 srgbToLinear(vec3 c) {
    return pow(max(c, vec3(0.0)), vec3(2.2));
}

// Compute far-field + near-lens Circle of Confusion (0.0 = tack-sharp subject, 1.0 = full bokeh)
float computeCoc(float rawDepth) {
    if (rawDepth >= 0.99999) {
        return 1.0;
    }
    float dist = linearizeDepth(rawDepth, NearPlane, FarPlane);
    float farStart = FocusDist + FocalRange;
    float farEnd = farStart + 4.8;
    float farCoc = clamp(smoothstep(farStart, farEnd, dist), 0.0, 1.0);
    // Softly defocus extreme near-lens occluders (grass/leaves right against the camera)
    float nearStart = max(0.35, FocusDist - FocalRange * 0.95);
    float nearCoc = (1.0 - clamp(smoothstep(0.25, nearStart, dist), 0.0, 1.0)) * 0.85;
    return max(farCoc, nearCoc);
}

void main() {
    // Store perceptual sRGB in the 8-bit RGBA8 intermediate buffer so dark shadows retain full 8-bit precision
    // (storing linear RGB in RGBA8 crushes sRGB 0..55 into only ~7 discrete levels and causes severe banding).
    vec3 rgbSrgb = texture(InSampler, texCoord).rgb;
    float rawDepth = texture(MainDepthSampler, texCoord).r;
    float coc = computeCoc(rawDepth);
    fragColor = vec4(rgbSrgb, coc);
}
