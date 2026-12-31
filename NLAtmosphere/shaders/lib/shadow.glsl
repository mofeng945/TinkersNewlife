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

#if SHADOW_QUALITY > 1
float shadowRing(vec3 coord, vec2 offset, vec2 slope) {
    vec2 across = vec2(-offset.y, offset.x);
    vec3 first = vec3(offset, dot(offset, slope));
    vec3 second = vec3(across, dot(across, slope));
    float lit = textureLod(shadowtex0, coord + first, 0.0) + textureLod(shadowtex0, coord - first, 0.0);
    lit += textureLod(shadowtex0, coord + second, 0.0) + textureLod(shadowtex0, coord - second, 0.0);
    return lit * 0.25;
}
#endif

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
    float radius = mix(1.03, 1.72, smoothstep(1.0, 32.0, distanceToEye));
#if defined(NL_OVERWORLD)
    radius *= 1.0 + 0.16 * smoothstep(2.0, 19.0, distanceToEye) * smoothstep(0.18, 0.55, incidence);
#endif
#ifdef CONTACT_HARDENING
    float blocker = textureLod(shadowtex0, coord - vec3(0.0, 0.0, 0.12 * abs(shadowProjection[2].z)), 0.0);
    float farBlocker = textureLod(shadowtex0, coord - vec3(0.0, 0.0, 0.85 * abs(shadowProjection[2].z)), 0.0);
    radius *= 0.70 + (1.0 - blocker) * 0.43 + (1.0 - farBlocker) * 0.46;
#endif
    vec3 lightNormal = mat3(shadowModelView) * normal;
    vec2 projection = vec2(shadowProjection[0].x, shadowProjection[1].y);
    vec2 slope = -lightNormal.xy * sign(lightNormal.z) / max(0.12, abs(lightNormal.z));
    slope *= shadowProjection[2].z / projection;
    float spread = radius * mix(0.55, 1.0, smoothstep(0.0, 0.35, incidence)) / float(shadowMapResolution);
#if SHADOW_QUALITY == 3
    float inner = shadowRing(coord, vec2(0.62, 0.24) * spread, slope);
    float outer = shadowRing(coord, vec2(1.37, -0.57) * spread, slope);
    float lit = mix(inner, outer, 0.43);
#else
    float lit = shadowRing(coord, vec2(0.81, 0.31) * spread, slope);
#endif
#endif
    vec2 margin = min(coord.xy, 1.0 - coord.xy) * float(shadowMapResolution);
    float coverage = smoothstep(0.0, 5.0, min(margin.x, margin.y));
    float fade = smoothstep(0.70, 0.99, distanceToEye / shadowDistance);
    return mix(1.0, lit, coverage * (1.0 - fade));
#else
    return 1.0;
#endif
}
