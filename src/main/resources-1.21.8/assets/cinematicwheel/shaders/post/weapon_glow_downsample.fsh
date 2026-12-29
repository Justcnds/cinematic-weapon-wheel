#version 330
#extension GL_ARB_separate_shader_objects : require

// Jorge Jimenez (SIGGRAPH 2014, Call of Duty: Advanced Warfare) / LearnOpenGL Physically Based Bloom
// 13-tap overlapping box downsample filter (covers 36 texels, zero shimmering / firefly aliasing).
// Decodes perceptual gamma -> filters in linear light -> re-encodes perceptual gamma for 8-bit precision.

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

vec3 dec(vec2 uv) {
    return pow(max(texture(InSampler, uv).rgb, vec3(0.0)), vec3(2.2));
}

vec3 enc(vec3 lin) {
    return pow(clamp(lin, 0.0, 1.0), vec3(1.0 / 2.2));
}

void main() {
    vec2 texel = 1.0 / max(InSize, vec2(1.0));
    float x = texel.x;
    float y = texel.y;

    vec3 a = dec(texCoord + vec2(-2.0 * x,  2.0 * y));
    vec3 b = dec(texCoord + vec2(     0.0,  2.0 * y));
    vec3 c = dec(texCoord + vec2( 2.0 * x,  2.0 * y));

    vec3 d = dec(texCoord + vec2(-2.0 * x,      0.0));
    vec3 e = dec(texCoord);
    vec3 f = dec(texCoord + vec2( 2.0 * x,      0.0));

    vec3 g = dec(texCoord + vec2(-2.0 * x, -2.0 * y));
    vec3 h = dec(texCoord + vec2(     0.0, -2.0 * y));
    vec3 i = dec(texCoord + vec2( 2.0 * x, -2.0 * y));

    vec3 j = dec(texCoord + vec2(-x,  y));
    vec3 k = dec(texCoord + vec2( x,  y));
    vec3 l = dec(texCoord + vec2(-x, -y));
    vec3 m = dec(texCoord + vec2( x, -y));

    vec3 downsample = e * 0.125;
    downsample += (a + c + g + i) * 0.03125;
    downsample += (b + d + f + h) * 0.0625;
    downsample += (j + k + l + m) * 0.125;

    fragColor = vec4(enc(downsample), 1.0);
}
