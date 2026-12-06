#version 120
uniform sampler2D texture;
uniform sampler2D lightmap;
varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;
void main() {
    vec4 color = texture2D(texture, texcoord) * glcolor;
    if (color.a < 0.05) discard;
    float b = clamp((lmcoord.x - 0.03125) / 0.9375, 0.0, 1.0);
    vec3 lm = texture2D(lightmap, lmcoord).rgb;
    vec3 tint = mix(vec3(0.86, 0.92, 1.05), vec3(1.25, 0.96, 0.72), pow(b, 1.3));
    color.rgb *= max(lm * tint, vec3(0.11, 0.13, 0.17));
    /* DRAWBUFFERS:0 */
    gl_FragData[0] = color;
}
