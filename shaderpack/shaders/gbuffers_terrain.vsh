#version 120
// Dead Reckoning Abyssal Shader v2.5 — Terrain / Blocks (VS2-safe via ftransform!)

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;
varying vec3 vNormalWorld;
varying float vDist;

void main() {
    gl_Position = ftransform();
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmcoord  = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    glcolor  = gl_Color;

    // Eye-space normal converted safely for directional relief shading & rain wetness
    vec3 nEye = normalize(gl_NormalMatrix * gl_Normal);
    vNormalWorld = nEye;
    vec4 mvPos = gl_ModelViewMatrix * gl_Vertex;
    vDist = length(mvPos.xyz);
}
