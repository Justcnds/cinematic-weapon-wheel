#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlurDir {
    vec4 Direction; // xy = unit axis, z = pixel stride, w = unused
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// 11-tap continuous Gaussian weights (sum = 1.0)
const float W[6] = float[6](0.19648255, 0.17571314, 0.12098536, 0.06475880, 0.02699548, 0.01330594);

void main() {
    vec2 texel = (Direction.xy * Direction.z) / max(InSize, vec2(1.0));
    vec4 acc = texture(InSampler, texCoord) * W[0];
    for (int i = 1; i <= 5; i++) {
        vec2 off = texel * float(i);
        acc += (texture(InSampler, texCoord + off) + texture(InSampler, texCoord - off)) * W[i];
    }
    fragColor = acc;
}
