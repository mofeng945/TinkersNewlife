/* DRAWBUFFERS:0 */
#include "/lib/settings.glsl"
#include "/lib/atmosphere.glsl"

/*
const int colortex0Format = RGBA16F;
const int colortex1Format = RGBA8;
*/
const vec4 colortex1ClearColor = vec4(0.0, 0.0, 0.0, 0.0);

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D depthtex0;
uniform mat4 gbufferProjectionInverse;
uniform vec3 cameraPosition;
uniform ivec2 eyeBrightnessSmooth;
uniform float fogStart;
uniform float fogEnd;
uniform float far;
in vec2 screenUV;

vec3 applyFog(vec3 scene, float depth, vec3 surface) {
    if (depth >= 1.0 || surface.b < 0.002) return scene;
    vec4 view = gbufferProjectionInverse * vec4(vec3(screenUV, depth) * 2.0 - 1.0, 1.0);
    vec3 relativePos = (gbufferModelViewInverse * vec4(view.xyz / view.w, 1.0)).xyz;
    float distanceToEye = max(0.001, length(relativePos));
    float endDistance = fogEnd > 0.01 ? fogEnd : far;
    float startDistance = min(fogStart, endDistance - 0.01);
    float edgeFog = smoothstep(startDistance, endDistance, distanceToEye);
    vec3 fog = linearColor(fogColor);
    if (isEyeInWater > 1) return mix(scene, fog, edgeFog * surface.b);
    if (isEyeInWater == 1) {
        float farHaze = smoothstep(0.75 * far, far, distanceToEye);
        edgeFog = mix(farHaze, edgeFog, nlSubmersion);
    }
    vec3 mist = fog;
    float veil = 0.0;
#if defined(NL_OVERWORLD)
    vec3 direction = relativePos / distanceToEye;
    vec3 toSun = worldDirection(sunPosition);
    float altitude = cameraPosition.y + relativePos.y;
    float lowAir = 1.0 - smoothstep(57.0, 142.0, altitude);
    float outside = surface.r * smoothstep(60.0, 218.0, float(eyeBrightnessSmooth.y));
    float path = max(0.0, distanceToEye - 4.0);
    float opticalDepth = path * (0.00065 + 0.00077 * lowAir);
#ifdef RAIN_FOG
    float storm = rainArea() * (0.78 * rainStrength + 0.22 * nlWetness);
    float ground = surface.g * exp2(-0.23 * abs(relativePos.y + 1.55));
    opticalDepth += storm * (path * (0.0046 + 0.0025 * lowAir) + ground * 0.138 * smoothstep(4.0, 31.0, path));
#endif
    veil = outside * (1.0 - nlSubmersion) * (1.0 - exp2(-opticalDepth));
    mist = mix(fog, airColor(direction, toSun), 0.66);
#endif
    vec3 air = mix(scene, mist, veil * surface.b);
    return mix(air, fog, edgeFog * surface.b);
}

void main() {
    vec3 scene = texture(colortex0, screenUV).rgb;
    vec3 surface = texture(colortex1, screenUV).rgb;
    float depth = texture(depthtex0, screenUV).r;
    gl_FragData[0] = vec4(applyFog(scene, depth, surface), 1.0);
}
