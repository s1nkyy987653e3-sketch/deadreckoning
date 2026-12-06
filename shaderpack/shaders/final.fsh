#version 120

uniform sampler2D colortex0;
uniform float frameTimeCounter;
uniform float viewWidth;
uniform float viewHeight;

varying vec2 texcoord;

// Fast ACES-inspired filmic curve for deep industrial contrast without crushing cab details
vec3 acesToneMap(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    // Very subtle radial chromatic aberration only near screen corners (helmet visor / CRT feel)
    vec2 centered = texcoord - 0.5;
    float edgeDist = dot(centered, centered);
    vec2 caShift = centered * edgeDist * 0.0042;

    float r = texture2D(colortex0, clamp(texcoord + caShift, vec2(0.0), vec2(1.0))).r;
    float g = texture2D(colortex0, texcoord).g;
    float b = texture2D(colortex0, clamp(texcoord - caShift, vec2(0.0), vec2(1.0))).b;
    vec3 col = vec3(r, g, b);

    // Slight exposure boost & split-toning: cool steel-teal shadows, warm amber highlights (Metro / Stalker mood)
    col *= 1.12;
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    vec3 shadowTint = vec3(0.86, 0.94, 1.08);
    vec3 highlightTint = vec3(1.08, 1.01, 0.91);
    col *= mix(shadowTint, highlightTint, smoothstep(0.08, 0.78, luma));

    // Gentle saturation punch so phosphor CRT green, red signals & purple Void Wall pop crisply
    vec3 gray = vec3(dot(col, vec3(0.299, 0.587, 0.114)));
    col = mix(gray, col, 1.14);

    // Filmic ACES tonemap blended softly to preserve readable dark dungeons
    vec3 mapped = acesToneMap(col * 1.18);
    col = mix(col, mapped, 0.72);
    col = pow(clamp(col, 0.0, 1.0), vec3(0.95));

    // Subtle cinematic vignette (keeps center cab HUD crystal clear)
    float vig = 1.0 - smoothstep(0.26, 0.88, edgeDist * 1.95);
    col *= mix(0.64, 1.0, vig);

    // Ultra-fine analog film grain
    vec2 pixelPos = texcoord * vec2(viewWidth, viewHeight);
    float grain = (hash12(pixelPos + fract(frameTimeCounter) * 256.0) - 0.5) * 0.018;
    col = clamp(col + vec3(grain), 0.0, 1.0);

    gl_FragColor = vec4(col, 1.0);
}
