#version 330 compatibility
#define NL_OVERWORLD 1
#include "/lib/settings.glsl"
#include "/lib/atmosphere.glsl"
#if AERIAL_PERSPECTIVE > 0
#define NL_AERIAL_PASS 1
flat out vec4 aerialSun;
flat out vec4 aerialHorizon;
flat out vec3 aerialLight;
#endif
#ifdef NL_CLOUD_BANKS
uniform vec3 cameraPosition;
uniform ivec2 eyeBrightnessSmooth;
flat out vec4 bankSun;
flat out vec3 bankBase;
flat out vec3 bankLight;
#endif
#include "/program/fullscreen.vsh"
