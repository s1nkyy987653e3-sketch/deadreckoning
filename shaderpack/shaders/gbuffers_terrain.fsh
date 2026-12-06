#version 120
// Dead Reckoning Abyssal Shader v2.5 — Rich warm tungsten lights, cold shadows, relief & rain wetness!

uniform sampler2D texture;
uniform sampler2D lightmap;
uniform float rainStrength;
uniform float frameTimeCounter;
uniform vec3 upPosition;

#define WARM_LIGHT 1.20        // [0.50 0.75 1.00 1.20 1.35 1.60]
#define SHADOW_DEPTH 1.10      // [0.60 0.80 0.95 1.10 1.25 1.45]
#define RAIN_WETNESS 1.0       // [0.0 0.5 1.0 1.2 1.6]

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;
varying vec3 vNormalWorld;
varying float vDist;

void main() {
    vec4 albedo = texture2D(texture, texcoord) * glcolor;
    if (albedo.a < 0.1) discard;

    // Separate vanilla block-light (x) and sky-light (y) normalized nicely to 0..1
    float blockLight = clamp((lmcoord.x - 0.03125) / 0.9375, 0.0, 1.0);
    float skyLight   = clamp((lmcoord.y - 0.03125) / 0.9375, 0.0, 1.0);

    // Subtle organic industrial flicker on warm tungsten light sources
    float flicker = 1.0 + 0.025 * sin(frameTimeCounter * 7.3) * sin(frameTimeCounter * 19.1);
    float bCurve = pow(blockLight, 1.45) * WARM_LIGHT * flicker;

    // Warm amber-tungsten torch/lantern/headlight color
    vec3 warmTorch = vec3(1.42, 0.88, 0.46) * bCurve;

    // Cold stormy obsidian-teal ambient sky light (deepens unlit shadows dramatically!)
    vec3 coldSky = mix(vec3(0.08, 0.11, 0.17), vec3(0.56, 0.67, 0.84), pow(skyLight, 1.15 * SHADOW_DEPTH));
    vec3 baseFloor = vec3(0.055, 0.072, 0.105) / max(0.55, SHADOW_DEPTH * 0.85);

    // Crisp directional relief shading from normal vs up vector (makes viaduct masonry & train armor POP!)
    vec3 upEye = length(upPosition) > 0.001 ? normalize(upPosition) : vec3(0.0, 1.0, 0.0);
    float upDot = dot(normalize(vNormalWorld), upEye);
    float relief = mix(0.76, 1.12, upDot * 0.5 + 0.5);

    // Combine custom cinematic lighting with a touch of vanilla lightmap for compatibility (night vision, caves, etc.)
    vec3 vanillaLm = texture2D(lightmap, lmcoord).rgb;
    vec3 lit = (baseFloor + coldSky * (1.0 - rainStrength * 0.22) + warmTorch) * relief;
    lit = mix(lit, vanillaLm * 1.05, 0.18);

    // Wet rain surface darkening & glossy cyan-amber specular reflection sheen on upward faces
    if (rainStrength > 0.01 && RAIN_WETNESS > 0.01) {
        float wetness = clamp(rainStrength * RAIN_WETNESS * skyLight * smoothstep(0.25, 0.85, upDot), 0.0, 1.0);
        albedo.rgb *= mix(1.0, 0.72, wetness);
        float ripple = 0.5 + 0.5 * sin(texcoord.x * 240.0 + frameTimeCounter * 6.0) * cos(texcoord.y * 240.0 - frameTimeCounter * 5.2);
        float fresnel = pow(1.0 - abs(vNormalWorld.z), 2.2);
        vec3 wetSpec = mix(vec3(0.32, 0.48, 0.68), vec3(1.15, 0.78, 0.42), blockLight);
        lit += wetSpec * wetness * (0.14 + 0.28 * fresnel + 0.08 * ripple);
    }

    vec3 color = albedo.rgb * lit;

    // Strong emissive boost on luminous blocks (lanterns, headlights, shroomlights, magma, sea lanterns, portals)
    float luma = dot(albedo.rgb, vec3(0.299, 0.587, 0.114));
    if (blockLight > 0.86 && luma > 0.42) {
        float emit = smoothstep(0.86, 0.99, blockLight) * smoothstep(0.42, 0.85, luma);
        color += albedo.rgb * emit * (0.95 * WARM_LIGHT);
    }

    /* DRAWBUFFERS:0 */
    gl_FragData[0] = vec4(color, albedo.a);
}
