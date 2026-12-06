#version 120
// Dead Reckoning Abyssal Shader v2.5 — Deep glossy abyssal water & specular train window reflections

uniform sampler2D texture;
uniform sampler2D lightmap;
uniform float frameTimeCounter;
uniform float rainStrength;

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;
varying vec3 vNormalEye;
varying vec3 vPosEye;

void main() {
    vec4 base = texture2D(texture, texcoord) * glcolor;
    vec3 lm = texture2D(lightmap, lmcoord).rgb;
    vec3 viewDir = normalize(-vPosEye);
    float fresnel = pow(1.0 - max(dot(normalize(vNormalEye), viewDir), 0.0), 2.5);

    float wave = sin(texcoord.x * 90.0 + frameTimeCounter * 2.8) * cos(texcoord.y * 90.0 - frameTimeCounter * 2.2);
    vec3 reflColor = mix(vec3(0.18, 0.28, 0.42), vec3(0.45, 0.26, 0.58), 0.35 + 0.25 * wave);
    float bLight = clamp((lmcoord.x - 0.03125) / 0.9375, 0.0, 1.0);
    reflColor += vec3(0.85, 0.55, 0.28) * pow(bLight, 1.5) * 0.45;

    vec3 col = base.rgb * max(lm, vec3(0.10, 0.14, 0.20));
    col = mix(col, reflColor, clamp(fresnel * (0.45 + 0.20 * rainStrength) + 0.06, 0.0, 0.72));

    /* DRAWBUFFERS:0 */
    gl_FragData[0] = vec4(col, clamp(base.a + fresnel * 0.12, 0.0, 0.96));
}
