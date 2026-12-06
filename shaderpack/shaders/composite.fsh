#version 120

uniform sampler2D colortex0;
uniform sampler2D depthtex0;
uniform float near;
uniform float far;
uniform float viewWidth;
uniform float viewHeight;
uniform float frameTimeCounter;
uniform vec3 fogColor;

varying vec2 texcoord;

float linearizeDepth(float d) {
    return (2.0 * near * far) / max(0.0001, (far + near - (d * 2.0 - 1.0) * (far - near)));
}

/* DRAWBUFFERS:0 */
void main() {
    vec3 color = texture2D(colortex0, texcoord).rgb;
    float rawDepth = texture2D(depthtex0, texcoord).r;

    // Preserve sky dome gently while infusing distant canyon chasm with moody cold-slate & faint violet mist
    if (rawDepth < 0.9995) {
        float dist = linearizeDepth(rawDepth);
        float fogFactor = 1.0 - exp(-pow(dist * 0.0092, 1.38));
        fogFactor = clamp(fogFactor * 0.80, 0.0, 0.82);

        // Rich abyssal canyon haze blending cold obsidian-teal with faint rift violet on the horizon
        float horizonPulse = 0.5 + 0.5 * sin(frameTimeCounter * 0.45 + texcoord.x * 3.14159);
        vec3 abyssHaze = mix(vec3(0.045, 0.065, 0.095), vec3(0.095, 0.055, 0.130), horizonPulse * 0.45);
        abyssHaze = mix(abyssHaze, fogColor * 0.55, 0.25);

        color = mix(color, abyssHaze, fogFactor);
    } else {
        // Subtle gloomy vertical storm-gradient over deep canyon sky
        float skyGrad = clamp(texcoord.y, 0.0, 1.0);
        vec3 moodySky = mix(vec3(0.07, 0.06, 0.11), vec3(0.015, 0.025, 0.042), skyGrad);
        color = mix(color, moodySky, 0.52);
    }

    // Dual-ring warm emissive bloom around cab lamps, CRT screens, Void Wall rifts, headlights & lava!
    vec2 px = vec2(1.0 / max(1.0, viewWidth), 1.0 / max(1.0, viewHeight));
    vec3 bloom = vec3(0.0);
    float totalW = 0.0;

    for (int i = -2; i <= 2; i++) {
        for (int j = -2; j <= 2; j++) {
            if (i == 0 && j == 0) continue;
            vec2 off = vec2(float(i), float(j)) * px * 3.2;
            vec3 s = texture2D(colortex0, clamp(texcoord + off, vec2(0.001), vec2(0.999))).rgb;
            float luma = dot(s, vec3(0.299, 0.587, 0.114));
            float bright = smoothstep(0.66, 1.05, luma);
            float w = 1.0 / (1.0 + float(i * i + j * j));
            bloom += s * bright * w;
            totalW += w;
        }
    }
    bloom /= max(0.001, totalW);

    // Slight warm golden-violet tint preservation for emissive cab/wall glow
    color += bloom * 0.48;

    gl_FragData[0] = vec4(color, 1.0);
}
