#version 120
// Dead Reckoning Abyssal Shader v2.5 — BlockEntities fragment (preserves sharp CRT/gauge readability + warm cab feel)

uniform sampler2D texture;
uniform sampler2D lightmap;

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;

void main() {
    vec4 color = texture2D(texture, texcoord) * glcolor;
    if (color.a < 0.02) discard;

    float bLight = clamp((lmcoord.x - 0.03125) / 0.9375, 0.0, 1.0);
    vec3 lm = texture2D(lightmap, lmcoord).rgb;

    if (bLight > 0.92) {
        // Emissive HUD/CRT/LED glow!
        color.rgb *= 1.15;
    } else {
        vec3 tint = mix(vec3(0.86, 0.91, 1.02), vec3(1.22, 0.95, 0.72), pow(bLight, 1.25));
        color.rgb *= max(lm * tint, vec3(0.09, 0.11, 0.15));
    }

    /* DRAWBUFFERS:0 */
    gl_FragData[0] = color;
}
