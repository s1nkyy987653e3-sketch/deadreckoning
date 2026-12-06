#version 120
// Dead Reckoning Abyssal Shader v2.5 — Entities & BlockEntities (crisp cab BER screens + glowing mob eyes!)

uniform sampler2D texture;
uniform sampler2D lightmap;
uniform vec4 entityColor;

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;

void main() {
    vec4 color = texture2D(texture, texcoord) * glcolor;
    if (color.a < 0.02) discard;

    float bLight = clamp((lmcoord.x - 0.03125) / 0.9375, 0.0, 1.0);
    vec3 lm = texture2D(lightmap, lmcoord).rgb;

    // Keep full-bright cab gauges, CRT monitor, bullet tracers & mob eyes crisp and vibrant!
    if (bLight > 0.92) {
        color.rgb *= vec3(1.12, 1.08, 1.04);
    } else {
        vec3 warmTint = mix(vec3(0.84, 0.90, 1.04), vec3(1.24, 0.96, 0.72), pow(bLight, 1.3));
        color.rgb *= max(lm * warmTint, vec3(0.08, 0.10, 0.14));
    }

    color.rgb = mix(color.rgb, entityColor.rgb, entityColor.a);

    /* DRAWBUFFERS:0 */
    gl_FragData[0] = color;
}
