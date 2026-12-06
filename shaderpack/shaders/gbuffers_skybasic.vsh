#version 120
// Dead Reckoning Abyssal Shader v2.5 — Atmospheric Sky Vertex

varying vec3 vPosEye;
varying vec4 glcolor;

void main() {
    gl_Position = ftransform();
    vPosEye = (gl_ModelViewMatrix * gl_Vertex).xyz;
    glcolor = gl_Color;
}
