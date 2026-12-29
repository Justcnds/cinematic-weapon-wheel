#version 330
#extension GL_ARB_separate_shader_objects : require

// Jorge Jimenez (SIGGRAPH 2014) 9-tap 3x3 Tent Filter progressive upsample.
// Combines the upsampled coarser mip (InSampler) with the finer mip (PrevSampler) in linear light
// to build the signature long-tailed optical lens falloff (bright tight core + vast silky outer veil).

uniform sampler2D InSampler;
uniform sampler2D PrevSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform UpsampleParams {
    vec4 Params; // x = tentRadius (in InSampler texels), y = coarseWeight, z = fineWeight, w = unused
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float ign(vec2 px) {
    vec3 magic = vec3(0.06711056, 0.00583715, 52.9829189);
    return fract(magic.z * fract(dot(px, magic.xy)));
}

vec3 decIn(vec2 uv) {
    return pow(max(texture(InSampler, uv).rgb, vec3(0.0)), vec3(2.2));
}

vec3 enc(vec3 lin) {
    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    return clamp(pow(clamp(lin, 0.0, 1.0), vec3(1.0 / 2.2)) + vec3(dither), 0.0, 1.0);
}

void main() {
    vec2 texel = Params.x / max(InSize, vec2(1.0));
    float x = texel.x;
    float y = texel.y;

    vec3 a = decIn(texCoord + vec2(-x,  y));
    vec3 b = decIn(texCoord + vec2( 0,  y));
    vec3 c = decIn(texCoord + vec2( x,  y));

    vec3 d = decIn(texCoord + vec2(-x,  0));
    vec3 e = decIn(texCoord);
    vec3 f = decIn(texCoord + vec2( x,  0));

    vec3 g = decIn(texCoord + vec2(-x, -y));
    vec3 h = decIn(texCoord + vec2( 0, -y));
    vec3 i = decIn(texCoord + vec2( x, -y));

    vec3 upsampled = e * 4.0;
    upsampled += (b + d + f + h) * 2.0;
    upsampled += (a + c + g + i);
    upsampled *= (1.0 / 16.0);

    vec3 fine = pow(max(texture(PrevSampler, texCoord).rgb, vec3(0.0)), vec3(2.2));
    vec3 combined = upsampled * Params.y + fine * Params.z;

    fragColor = vec4(enc(combined), 1.0);
}
