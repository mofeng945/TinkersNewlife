#version 330 compatibility
#define NL_OVERWORLD 1
#include "/lib/settings.glsl"
#if AERIAL_PERSPECTIVE > 0
#define NL_AERIAL_PASS 1
#include "/lib/atmosphere.glsl"
flat out vec4 aerialSun;
flat out vec4 aerialHorizon;
flat out vec3 aerialLight;
#endif
#include "/program/fullscreen.vsh"
