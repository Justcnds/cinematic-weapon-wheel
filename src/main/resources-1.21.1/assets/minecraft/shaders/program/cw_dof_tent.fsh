#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 t = 1.0 / max(vec2(1.0), InSize);
    vec4 sum = texture(DiffuseSampler, texCoord) * 4.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2(-t.x, -t.y), vec2(0.001), vec2(0.999))) * 1.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2( 0.0, -t.y), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2( t.x, -t.y), vec2(0.001), vec2(0.999))) * 1.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2(-t.x,  0.0), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2( t.x,  0.0), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2(-t.x,  t.y), vec2(0.001), vec2(0.999))) * 1.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2( 0.0,  t.y), vec2(0.001), vec2(0.999))) * 2.0;
    sum += texture(DiffuseSampler, clamp(texCoord + vec2( t.x,  t.y), vec2(0.001), vec2(0.999))) * 1.0;
    fragColor = sum * (1.0 / 16.0);
}
