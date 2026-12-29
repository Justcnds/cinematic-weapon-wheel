#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

uniform float NearPlane;
uniform float FarPlane;
uniform float FocusDist;
uniform float FocalRange;

in vec2 texCoord;
out vec4 fragColor;

// Standard OpenGL depth (1.20.1 - 1.21.11): near = 0.0, far = 1.0
float linearizeDepth(float d, float nearP, float farP) {
    if (d >= 0.99999) return farP;
    return (nearP * farP) / max(0.0001, farP - d * (farP - nearP));
}

float computeCoc(float rawDepth) {
    // Safety fallback if a shader pack clears depth to 0.0
    if (rawDepth <= 0.00001) {
        return 0.0;
    }
    if (rawDepth >= 0.99999) {
        return 1.0;
    }
    float dist = linearizeDepth(rawDepth, NearPlane, FarPlane);
    float farStart = FocusDist + FocalRange;
    float farEnd = farStart + 4.8;
    float farCoc = clamp(smoothstep(farStart, farEnd, dist), 0.0, 1.0);
    float nearStart = max(0.35, FocusDist - FocalRange * 0.95);
    float nearCoc = (1.0 - clamp(smoothstep(0.25, nearStart, dist), 0.0, 1.0)) * 0.85;
    return max(farCoc, nearCoc);
}

void main() {
    vec3 rgbSrgb = texture(DiffuseSampler, texCoord).rgb;
    float rawDepth = texture(MainDepthSampler, texCoord).r;
    float coc = computeCoc(rawDepth);
    fragColor = vec4(rgbSrgb, coc);
}
