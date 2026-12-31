#version 330 compatibility
#define NL_NETHER 1
#include "/lib/settings.glsl"
#ifdef NETHER_ATMOSPHERE
#include "/lib/atmosphere.glsl"
flat out vec3 hazeVault;
flat out vec3 hazeFloor;
flat out vec3 hazeBank;
#endif
#include "/program/fullscreen.vsh"
