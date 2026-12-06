#version 120
// Dead Reckoning Abyssal Shader v2.5 — Dramatic Stormy Indigo-Violet Abyssal Sky Gradient

uniform vec3 upPosition;
uniform float frameTimeCounter;
uniform float rainStrength;

varying vec3 vPosEye;
varying vec4 glcolor;

void main() {
    vec3 dir = normalize(vPosEye);
    vec3 upEye = length(upPosition) > 0.001 ? normalize(upPosition) : vec3(0.0, 1.0, 0.0);
    float h = clamp(dot(dir, upEye) * 0.5 + 0.5, 0.0, 1.0);

    vec3 horizon = mix(vec3(0.14, 0.11, 0.19), vec3(0.09, 0.10, 0.14), rainStrength);
    vec3 midSky  = vec3(0.055, 0.068, 0.115);
    vec3 zenith  = vec3(0.018, 0.022, 0.045);

    vec3 col = mix(horizon, midSky, smoothstep(0.45, 0.72, h));
    col = mix(col, zenith, smoothstep(0.68, 0.98, h));

    // Faint drifting violet-teal rift aurora glow high above the canyon
    float band = sin(dir.x * 5.0 + frameTimeCounter * 0.18) * cos(dir.z * 4.2 - frameTimeCounter * 0.12);
    float riftGlow = smoothstep(0.42, 0.64, h) * (1.0 - smoothstep(0.64, 0.86, h)) * max(0.0, band);
    col += vec3(0.18, 0.08, 0.28) * riftGlow * 0.55;

    // Blend slightly with vanilla star/sky color so stars & sunset glow stay intact
    col = mix(col, glcolor.rgb, 0.18);

    /* DRAWBUFFERS:0 */
    gl_FragData[0] = vec4(col, 1.0);
}
