#include "/lib/color.glsl"

uniform mat4 gbufferModelViewInverse;
uniform vec3 sunPosition;
uniform vec3 shadowLightPosition;
uniform vec3 skyColor;
uniform vec3 fogColor;
uniform float rainStrength;
uniform float thunderStrength;
uniform vec4 lightningBoltPosition;
uniform int biome_precipitation;
uniform int isEyeInWater;
uniform float nlWetness;
uniform float nlSubmersion;

#if defined(NL_OVERWORLD) && !defined(NL_MINING)
#ifdef ROUND_BLOCK_LIGHT
#define NL_SOFT_LAMP 1
#if SHADOW_QUALITY > 1
#define NL_LAMP_FIELD 1
#endif
#endif
#endif

vec3 worldDirection(vec3 viewDirection) {
    return normalize(mat3(gbufferModelViewInverse) * viewDirection);
}

float stormCover() {
#if defined(NL_OVERWORLD) && !defined(NL_MINING)
    return clamp(rainStrength * 0.84 + thunderStrength * 0.16, 0.0, 1.0);
#else
    return 0.0;
#endif
}

float rainArea() {
#if defined(NL_OVERWORLD) && !defined(NL_MINING)
    return float(biome_precipitation == 1 && isEyeInWater == 0) * (1.0 - nlSubmersion);
#else
    return 0.0;
#endif
}

float filmAmount() {
    return rainArea() * smoothstep(0.04, 0.97, nlWetness);
}

float lightning() {
    return stormCover() * lightningBoltPosition.w;
}

#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
#include "/lib/nether_climate.glsl"

vec3 netherReflection(float elevation, float localLight) {
    float underside = 1.0 - smoothstep(-0.64, 0.37, elevation);
    vec3 tint = netherTint();
    vec3 vault = vec3(0.066, 0.030, 0.044) * tint * NETHER_AMBIENT;
    vec3 ember = vec3(0.17, 0.042, 0.014) * tint + vec3(0.53, 0.14, 0.021) * (localLight * localLight * LAVA_INTENSITY);
    return mix(vault, ember, underside);
}
#endif

float daylight(float sunHeight) {
    return smoothstep(-0.16, 0.34, sunHeight);
}

float goldenHour(float sunHeight) {
    return smoothstep(-0.20, 0.04, sunHeight) * (1.0 - smoothstep(0.07, 0.48, sunHeight));
}

vec3 sunTint(float sunHeight) {
    return mix(vec3(1.0, 0.345, 0.105), vec3(1.0, 0.89, 0.73), smoothstep(0.01, 0.58, sunHeight));
}

vec3 airColor(vec3 direction, vec3 sunDir) {
    float day = daylight(sunDir.y);
    float cloud = stormCover();
    float height = 0.5 * (direction.y + sqrt(direction.y * direction.y + 0.0036));
    float horizon = exp2(-height * 5.6);
    float twilight = goldenHour(sunDir.y);
    float facing = clamp(dot(direction, sunDir), 0.0, 1.0);
    float forward = facing * facing;
    vec3 zenith = mix(vec3(0.0021, 0.0042, 0.014), vec3(0.035, 0.205, 0.535), day);
    zenith = mix(zenith, linearColor(skyColor), 0.115);
    vec3 rim = mix(vec3(0.014, 0.027, 0.060), vec3(0.54, 0.755, 0.94), day);
#if defined(NL_MINING)
    rim = mix(rim, linearColor(skyColor), 0.10);
#else
    rim = mix(rim, linearColor(fogColor), 0.18);
#endif
    vec3 air = mix(zenith, rim, horizon);
    air += vec3(0.025, 0.112, 0.162) * (4.0 * horizon * (1.0 - horizon) * day);
    vec3 dusk = mix(vec3(0.083, 0.105, 0.265), vec3(0.86, 0.29, 0.116), horizon);
    dusk += vec3(1.12, 0.44, 0.074) * forward * exp2(-height * 3.3);
    air = mix(air, dusk, twilight * (0.39 + 0.61 * forward) * exp2(-height * 1.24));
    float aureole = 1.0 / (1.0 + 37.0 * (1.0 - facing));
    air += sunTint(sunDir.y) * (0.55 + 1.50 * twilight) * aureole * aureole * smoothstep(-0.10, 0.10, sunDir.y);
    vec3 overcast = mix(vec3(0.008, 0.015, 0.031), vec3(0.133, 0.209, 0.285), day);
    overcast *= 0.78 + 1.22 * horizon + 0.40 * forward;
    air = mix(air, overcast, cloud) + lightning() * vec3(0.125, 0.166, 0.23);
    float below = smoothstep(-0.025, 0.46, -direction.y);
    vec3 lowerSky = mix(vec3(0.004, 0.009, 0.023), vec3(0.105, 0.206, 0.319), day);
    lowerSky = mix(lowerSky, vec3(0.095, 0.089, 0.165), twilight * 0.67);
    return mix(air, lowerSky, below * 0.74);
}
