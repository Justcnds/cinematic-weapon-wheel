#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// Jimenez 3x3 Tent Post-Filter: removes residual stipple for creamy DSLR bokeh
void main() {
    vec2 t = 1.0 / max(vec2(1.0), InSize);
    vec4 sum = texture(InSampler, texCoord) * 4.0;
    sum += texture(InSampler, clamp(texCoord + vec2(-t.x, -t.y), vec2(0.001), vec2(0.999))) * 1.0;
    sum += texture(InSampler, clamp(texCoord + vec2( 0.0, -t.y), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(InSampler, clamp(texCoord + vec2( t.x, -t.y), vec2(0.001), vec2(0.999))) * 1.0;
    sum += texture(InSampler, clamp(texCoord + vec2(-t.x,  0.0), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(InSampler, clamp(texCoord + vec2( t.x,  0.0), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(InSampler, clamp(texCoord + vec2(-t.x,  t.y), vec2(0.001), vec2(0.999))) * 1.0;
    sum += texture(InSampler, clamp(texCoord + vec2( 0.0,  t.y), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(InSampler, clamp(texCoord + vec2( t.x,  t.y), vec2(0.001), vec2(0.999))) * 1.0;
    fragColor = sum * (1.0 / 16.0);
}
