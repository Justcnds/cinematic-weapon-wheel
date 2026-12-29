#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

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

float ign(vec2 px) {
    vec3 magic = vec3(0.06711056, 0.00583715, 52.9829189);
    return fract(magic.z * fract(dot(px, magic.xy)));
}

vec3 srgbToLinear(vec3 c) {
    return pow(max(c, vec3(0.0)), vec3(2.2));
}

vec3 linearToSrgb(vec3 c) {
    return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
}

// 3-ring concentric circular aperture gather (1 + 6 + 12 + 18 = 37 taps)
// inspired by OtisFX CinematicDOF, Jorge Jimenez CoD:AW 2014, and mc-cn-camera CameraPostProcessor:
// - Strictly blocks sharp foreground pixels from bleeding into background bokeh!
// - Specular highlight energy boost produces creamy glowing DSLR bokeh orbs!
// - Interleaved Gradient Noise (IGN) eliminates concentric ring banding.
void main() {
    vec4 center = texture(InSampler, texCoord);
    float cCoc = center.a;
    if (cCoc <= 0.01) {
        fragColor = center;
        return;
    }

    vec2 oneTexel = 1.0 / max(vec2(1.0), InSize);
    float jitter = ign(gl_FragCoord.xy) * 6.2831853;
    float maxRadPx = MaxBokehPx * BlendAmount * cCoc;

    vec3 centerLin = srgbToLinear(center.rgb);
    vec3 acc = centerLin * cCoc;
    float wSum = cCoc;

    int ringCounts[3] = int[3](6, 12, 18);
    float ringRadii[3] = float[3](0.33, 0.67, 1.00);

    vec2 cornerVec = (texCoord - 0.5) * 2.0;
    float cornerDist = clamp(length(cornerVec), 0.0, 1.4);
    vec2 cornerDir = normalize(cornerVec + vec2(0.0001));

    for (int r = 0; r < 3; r++) {
        int cnt = ringCounts[r];
        float rad = ringRadii[r] * maxRadPx;
        float stepA = 6.2831853 / float(cnt);
        for (int k = 0; k < cnt; k++) {
            float ang = jitter + float(k) * stepA + float(r) * 0.41;
            vec2 dir = vec2(cos(ang), sin(ang));
            vec2 suv = clamp(texCoord + dir * rad * oneTexel, vec2(0.001), vec2(0.999));
            vec4 s = texture(InSampler, suv);
            float sCoc = s.a;
            if (sCoc > 0.02) {
                vec3 sLin = srgbToLinear(s.rgb);
                // Reject sharp foreground bleed
                float cocMatch = clamp(sCoc / max(0.02, cCoc), 0.0, 1.0);
                // Luminous highlight Bokeh Ball energy boost (sky gaps & sunlit blocks bloom into orbs)
                float luma = dot(sLin, vec3(0.2126, 0.7152, 0.0722));
                float orbBoost = 1.0 + 2.2 * pow(smoothstep(0.50, 1.0, luma), 2.0) * smoothstep(0.15, 0.65, sCoc);
                // Subtle optical Cat's-Eye corner squeeze
                float catsEye = 1.0 - 0.16 * cornerDist * abs(dot(dir, cornerDir));
                float w = cocMatch * orbBoost * catsEye;
                acc += sLin * w;
                wSum += w;
            }
        }
    }

    vec3 outLin = (wSum > 0.0001) ? (acc / wSum) : centerLin;
    // Re-encode to perceptual sRGB + triangular IGN dither before storing into 8-bit RGBA8 target
    float dither = (ign(gl_FragCoord.xy) + ign(gl_FragCoord.xy + vec2(17.0, 31.0)) - 1.0) / 255.0;
    vec3 outSrgb = clamp(linearToSrgb(outLin) + vec3(dither), 0.0, 1.0);
    fragColor = vec4(outSrgb, cCoc);
}
