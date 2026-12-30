#if SHADOW_QUALITY == 1
const int shadowMapResolution = 1024;
#elif SHADOW_QUALITY == 2
const int shadowMapResolution = 2048;
#else
const int shadowMapResolution = 3072;
#endif
const float shadowDistance = SHADOW_DISTANCE;
const float shadowDistanceRenderMul = 1.0;
const float entityShadowDistanceMul = 1.0;
const float shadowIntervalSize = 2.0;
const bool shadowHardwareFiltering0 = true;
const bool shadowtex0Nearest = false;

uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
uniform sampler2DShadow shadowtex0;

float visibility(vec3 relativePos, vec3 normal, float incidence, float distanceToEye) {
#ifdef SHADOWS
    if (incidence <= 0.0 || distanceToEye >= shadowDistance) return 1.0;
    float footprint = 2.0 * shadowDistance / float(shadowMapResolution);
    vec3 receiver = relativePos + normal * footprint * (0.35 + 0.96 * (1.0 - incidence));
    vec4 clip = shadowProjection * (shadowModelView * vec4(receiver, 1.0));
    vec3 coord = clip.xyz / clip.w * 0.5 + 0.5;
    if (any(lessThanEqual(coord, vec3(0.0))) || any(greaterThanEqual(coord, vec3(1.0)))) return 1.0;
    float bias = footprint * abs(shadowProjection[2].z) * 0.105;
    coord.z -= bias;
#if SHADOW_QUALITY == 1
    float lit = textureLod(shadowtex0, coord, 0.0);
#else
    float radius = mix(0.68, 1.02, smoothstep(1.0, 28.0, distanceToEye));
#ifdef CONTACT_HARDENING
    float blocker = textureLod(shadowtex0, coord - vec3(0.0, 0.0, 0.12 * abs(shadowProjection[2].z)), 0.0);
    float farBlocker = textureLod(shadowtex0, coord - vec3(0.0, 0.0, 0.85 * abs(shadowProjection[2].z)), 0.0);
    radius *= 0.70 + (1.0 - blocker) * 0.43 + (1.0 - farBlocker) * 0.46;
#endif
    vec2 disk = vec2(0.77, 0.37) * radius / float(shadowMapResolution);
    vec2 crossDisk = vec2(-disk.y, disk.x);
    float lit = textureLod(shadowtex0, coord + vec3(disk, 0.0), 0.0);
    lit += textureLod(shadowtex0, coord - vec3(disk, 0.0), 0.0);
    lit += textureLod(shadowtex0, coord + vec3(crossDisk, 0.0), 0.0);
    lit += textureLod(shadowtex0, coord - vec3(crossDisk, 0.0), 0.0);
#if SHADOW_QUALITY == 3
    vec2 outer = (disk + crossDisk) * 1.14;
    vec2 other = (disk - crossDisk) * 1.14;
    lit += textureLod(shadowtex0, coord + vec3(outer, 0.0), 0.0);
    lit += textureLod(shadowtex0, coord - vec3(outer, 0.0), 0.0);
    lit += textureLod(shadowtex0, coord + vec3(other, 0.0), 0.0);
    lit += textureLod(shadowtex0, coord - vec3(other, 0.0), 0.0);
    lit *= 0.125;
#else
    lit *= 0.25;
#endif
#endif
    float fade = smoothstep(0.80, 0.99, distanceToEye / shadowDistance);
    return mix(lit, 1.0, fade);
#else
    return 1.0;
#endif
}
