#version 120
// Dead Reckoning Abyssal Shader v2.5 — Pass 2: Vertical Wide Emissive Bloom

uniform sampler2D colortex0;
uniform float viewHeight;

#define BLOOM_STRENGTH 1.15    // [0.0 0.40 0.70 1.00 1.15 1.35 1.70]

varying vec2 texcoord;

vec3 brightExtract(vec3 c) {
    float l = dot(c, vec3(0.299, 0.587, 0.114));
    float w = smoothstep(0.54, 1.25, l);
    return c * w;
}

void main() {
    vec3 color = texture2D(colortex0, texcoord).rgb;

    if (BLOOM_STRENGTH > 0.01) {
        vec2 py = vec2(0.0, 2.6 / max(1.0, viewHeight));
        vec3 b = brightExtract(color) * 0.22;
        b += brightExtract(texture2D(colortex0, texcoord + py * 1.0).rgb) * 0.18;
        b += brightExtract(texture2D(colortex0, texcoord - py * 1.0).rgb) * 0.18;
        b += brightExtract(texture2D(colortex0, texcoord + py * 2.5).rgb) * 0.13;
        b += brightExtract(texture2D(colortex0, texcoord - py * 2.5).rgb) * 0.13;
        b += brightExtract(texture2D(colortex0, texcoord + py * 4.5).rgb) * 0.08;
        b += brightExtract(texture2D(colortex0, texcoord - py * 4.5).rgb) * 0.08;
        color += b * (0.26 * BLOOM_STRENGTH);
    }

    /* DRAWBUFFERS:0 */
    gl_FragData[0] = vec4(color, 1.0);
}
