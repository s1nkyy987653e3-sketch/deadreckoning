#version 120
// Dead Reckoning Abyssal Shader v2.5 — Water & Train Armored Glass

varying vec2 texcoord;
varying vec2 lmcoord;
varying vec4 glcolor;
varying vec3 vNormalEye;
varying vec3 vPosEye;

void main() {
    gl_Position = ftransform();
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmcoord  = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    glcolor  = gl_Color;
    vNormalEye = normalize(gl_NormalMatrix * gl_Normal);
    vPosEye = (gl_ModelViewMatrix * gl_Vertex).xyz;
}
