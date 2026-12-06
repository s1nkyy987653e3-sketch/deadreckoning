#version 120
// Dead Reckoning Abyssal Shader v2.5 — Pass 1: Volumetric Abyssal Canyon Haze + Horizontal Emissive Bloom

uniform sampler2D colortex0;
uniform sampler2D depthtex0;
uniform float near;
uniform float far;
uniform float viewWidth;
uniform float viewHeight;
uniform float rainStrength;
uniform float frameTimeCounter;
uniform int isEyeInWater;

#define FOG_STRENGTH 1.05      // [0.0 0.45 0.75 0.85 1.05 1.25 1.45 1.80]
#define BLOOM_STRENGTH 1.15    // [0.0 0.40 0.70 1.00 1.15 1.35 1.70]

varying vec2 texcoord;

float linearDepth(float d) {
    float z = d * 2.0 - 1.0;
    return (2.0 * near * far) / max(0.0001, (far + near - z * (far - near)));
}

vec3 brightExtract(vec3 c) {
    float l = dot(c, vec3(0.299, 0.587, 0.114));
    float w = smoothstep(0.48, 1.15, l);
    return c * w;
}

void main() {
    vec3 color = texture2D(colortex0, texcoord).rgb;
    float rawDepth = texture2D(depthtex0, texcoord).r;

    // 1. Horizontal wide separable bloom pass for glowing headlights, lanterns, magma, plasma & CRT screens
    if (BLOOM_STRENGTH > 0.01) {
        vec2 px = vec2(2.6 / max(1.0, viewWidth), 0.0);
        vec3 b = brightExtract(color) * 0.22;
        b += brightExtract(texture2D(colortex0, texcoord + px * 1.0).rgb) * 0.18;
        b += brightExtract(texture2D(colortex0, texcoord - px * 1.0).rgb) * 0.18;
        b += brightExtract(texture2D(colortex0, texcoord + px * 2.5).rgb) * 0.13;
        b += brightExtract(texture2D(colortex0, texcoord - px * 2.5).rgb) * 0.13;
        b += brightExtract(texture2D(colortex0, texcoord + px * 4.5).rgb) * 0.08;
        b += brightExtract(texture2D(colortex0, texcoord - px * 4.5).rgb) * 0.08;
        color += b * (0.28 * BLOOM_STRENGTH);
    }

    // 2. Layered atmospheric canyon haze (clearly visible even at 16–90m inside the Abyssal Canyon!)
    if (rawDepth < 0.9994 && FOG_STRENGTH > 0.01) {
        float dist = linearDepth(rawDepth);
        float density = (0.0095 + rainStrength * 0.0065) * FOG_STRENGTH;
        float fogAmt = 1.0 - exp(-max(0.0, dist - 12.0) * density);
        fogAmt = clamp(fogAmt * 0.88, 0.0, 0.88);

        // Moody indigo-slate mist with subtle breathing violet Void-Rift scatter
        float pulse = 0.5 + 0.5 * sin(frameTimeCounter * 0.55 + texcoord.x * 3.1);
        vec3 nearMist = mix(vec3(0.065, 0.088, 0.125), vec3(0.11, 0.085, 0.145), pulse * 0.45);
        vec3 farMist  = mix(vec3(0.12, 0.095, 0.175), vec3(0.085, 0.105, 0.145), rainStrength);
        vec3 fogColor = mix(nearMist, farMist, smoothstep(20.0, 120.0, dist));

        // Underwater tint override if submerged
        if (isEyeInWater == 1) {
            fogColor = vec3(0.04, 0.16, 0.24);
            fogAmt = clamp(1.0 - exp(-dist * 0.065), 0.0, 0.92);
        }

        color = mix(color, fogColor, fogAmt);
    }

    /* DRAWBUFFERS:0 */
    gl_FragData[0] = vec4(color, 1.0);
}
