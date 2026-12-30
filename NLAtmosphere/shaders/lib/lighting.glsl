uniform float nightVision;
uniform float darknessLightFactor;

#if defined(NL_OVERWORLD)
const float sunPathRotation = -28.0;
const float ambientOcclusionLevel = 0.78;
#endif

vec3 blockLight(float level) {
    float falloff = level * level * (0.17 + 0.83 * level * level);
    vec3 flame = mix(vec3(1.0, 0.36, 0.115), vec3(1.0, 0.668, 0.325), falloff);
    return flame * (1.72 * falloff);
}

vec3 surfaceLight(vec3 lightmapRGB, vec2 level, vec3 normal, vec3 toEye, vec3 toLight,
                  float sunHeight, float visibility, bool foliage, out float direct) {
    float sky = level.y * level.y;
    float upward = clamp(0.5 + normal.y * 0.5, 0.0, 1.0);
    float incidence = dot(normal, toLight);
    float lit = max(incidence, 0.0) * visibility;
    vec3 lamp = blockLight(level.x);
    vec3 result;
#if defined(NL_OVERWORLD)
    float day = daylight(sunHeight);
    float dusk = goldenHour(sunHeight);
    float storm = stormCover();
    float sunUp = smoothstep(-0.035, 0.24, sunHeight);
    float moonUp = 1.0 - smoothstep(-0.31, -0.01, sunHeight);
    float access = smoothstep(0.47, 0.99, level.y);
    vec3 vault = mix(vec3(0.039, 0.065, 0.127), vec3(0.345, 0.485, 0.705), day);
    vault = mix(vault, vec3(0.235, 0.271, 0.403), 0.61 * dusk);
    vec3 bounce = mix(vec3(0.021, 0.026, 0.044), vec3(0.235, 0.201, 0.174), day);
    vec3 ambient = mix(bounce, vault, upward * (0.68 + 0.32 * upward));
    ambient *= 0.93 + 0.07 * normal.z;
    vec3 overcast = mix(vec3(0.033, 0.055, 0.087), vec3(0.48, 0.575, 0.665), day);
    ambient = mix(ambient, overcast * (0.47 + upward * 0.53), storm);
    float beam = access * (1.0 - 0.91 * storm);
    vec3 sunlight = sunTint(sunHeight) * sunUp * (1.39 + 0.53 * dusk);
    vec3 moonlight = vec3(0.078, 0.125, 0.206) * moonUp;
    direct = lit * beam * (sunUp + 0.21 * moonUp);
    if (foliage) {
        float backlit = max(0.0, dot(-toEye, toLight));
        float transmission = 0.19 + 0.54 * backlit * backlit;
        lit = mix(lit, visibility * transmission, 0.47) + 0.16 * lit;
        ambient *= vec3(1.04, 1.065, 0.93);
    }
    vec3 outdoors = ambient * sky + (sunlight + moonlight) * (lit * beam);
    outdoors += lightning() * sky * vec3(0.48, 0.60, 0.84);
    result = outdoors + lamp * (1.0 - 0.43 * day * sky);
    result += (vec3(0.018, 0.022, 0.03) + 0.135 * lightmapRGB) * (1.0 - sky);
#elif defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    direct = 0.27 * lit;
    vec3 coals = mix(vec3(0.25, 0.073, 0.031), vec3(0.113, 0.098, 0.133), upward);
    result = coals + lightmapRGB * 0.24 + lamp * vec3(0.94, 0.69, 0.52);
    result *= 0.83 + 0.32 * lit + 0.08 * normal.z;
#elif defined(NL_END) && defined(END_SKY)
    direct = 0.48 * lit;
    result = vec3(0.235, 0.19, 0.327) + vec3(0.41, 0.44, 0.63) * lit;
    result = (result + lightmapRGB * 0.19) * (0.69 + 0.31 * upward) + lamp * 0.72;
#else
    direct = lit * smoothstep(0.38, 0.98, level.y);
    result = lightmapRGB * (0.69 + 0.31 * upward + 0.37 * direct) * (1.0 - 0.20 * (1.0 - visibility));
#endif
    result = mix(result, max(result, lightmapRGB), clamp(nightVision, 0.0, 1.0));
    return mix(result, min(result, lightmapRGB), clamp(darknessLightFactor * 2.0, 0.0, 1.0));
}
