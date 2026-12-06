#version 120
// Dead Reckoning Abyssal Shader v2.5 — Final: ACES Filmic Tonemap, Metro Teal/Amber Grading, Vignette & Grain

uniform sampler2D colortex0;
uniform float frameTimeCounter;
uniform float viewWidth;
uniform float viewHeight;

#define VIGNETTE_STRENGTH 0.42 // [0.0 0.20 0.30 0.42 0.55 0.62 0.80]
#define FILM_GRAIN 0.025       // [0.0 0.012 0.025 0.038 0.055]
#define CHROMATIC_AB 0.0014    // [0.0 0.0008 0.0014 0.0020 0.0032]

varying vec2 texcoord;

vec3 acesTonemap(vec3 x) {
    float a = 2.51;
    float b = 0.03;
    float c = 2.43;
    float d = 0.59;
    float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec2 centered = texcoord - 0.5;
    float radial2 = dot(centered, centered);

    // Subtle gas-mask / visor edge chromatic aberration
    vec3 color;
    if (CHROMATIC_AB > 0.0001) {
        vec2 off = centered * radial2 * CHROMATIC_AB * 6.0;
        color.r = texture2D(colortex0, texcoord + off).r;
        color.g = texture2D(colortex0, texcoord).g;
        color.b = texture2D(colortex0, texcoord - off).b;
    } else {
        color = texture2D(colortex0, texcoord).rgb;
    }

    // Exposure lift + ACES filmic tone curve
    color = acesTonemap(color * 1.18);

    // Unmistakable cinematic Metro / Abyssal split-toning:
    //   cool teal-blue deep shadows  +  warm golden-amber highlights!
    float luma = dot(color, vec3(0.299, 0.587, 0.114));
    vec3 shadowTint    = vec3(0.84, 0.94, 1.10);
    vec3 highlightTint = vec3(1.09, 1.00, 0.89);
    color *= mix(shadowTint, highlightTint, smoothstep(0.12, 0.78, luma));

    // Punchy contrast & rich controlled saturation
    color = clamp((color - 0.5) * 1.14 + 0.5, 0.0, 1.0);
    float luma2 = dot(color, vec3(0.299, 0.587, 0.114));
    color = mix(vec3(luma2), color, 1.12);

    // Moody visor / cinema vignette
    if (VIGNETTE_STRENGTH > 0.001) {
        float vig = 1.0 - smoothstep(0.14, 0.68, radial2 * 1.45) * VIGNETTE_STRENGTH;
        color *= vig;
    }

    // Subtle analog film grain (stronger in shadows like real 35mm film!)
    if (FILM_GRAIN > 0.001) {
        vec2 pixel = texcoord * vec2(max(1.0, viewWidth), max(1.0, viewHeight));
        float n = hash12(pixel + fract(frameTimeCounter * 17.3) * 512.0) - 0.5;
        color += n * FILM_GRAIN * mix(1.35, 0.45, luma2);
    }

    gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
