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
#define NL_NATURAL_SKY 1
#ifdef LANDSCAPE_LIGHT
#define NL_LANDSCAPE 1
#endif
#if CLOUDS > 0 && MOUNTAIN_CLOUDS > 0
#define NL_CLOUD_BANKS 1
#endif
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

#ifdef NL_NATURAL_SKY
float clearWeather() {
    return 1.0 - smoothstep(0.0, 0.82, stormCover());
}
#endif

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
#ifdef NL_NATURAL_SKY
    return mix(vec3(1.0, 0.547, 0.377), vec3(1.0, 0.895, 0.765), smoothstep(0.015, 0.50, sunHeight));
#else
    return mix(vec3(1.0, 0.345, 0.105), vec3(1.0, 0.89, 0.73), smoothstep(0.01, 0.58, sunHeight));
#endif
}

vec3 airColor(vec3 direction, vec3 sunDir) {
    float day = daylight(sunDir.y);
    float cloud = stormCover();
    float height = 0.5 * (direction.y + sqrt(direction.y * direction.y + 0.0036));
    float horizon = exp2(-height * 5.6);
    float twilight = goldenHour(sunDir.y);
    float facing = clamp(dot(direction, sunDir), 0.0, 1.0);
    float forward = facing * facing;
#ifdef NL_NATURAL_SKY
    vec3 zenith = mix(vec3(0.0021, 0.0042, 0.014), vec3(0.026, 0.143, 0.433), day);
    zenith = mix(zenith, linearColor(skyColor), 0.082);
    vec3 rim = mix(vec3(0.014, 0.027, 0.060), vec3(0.58, 0.784, 1.03), day);
    rim = mix(rim, linearColor(fogColor), 0.125);
    float afterglow = twilight * smoothstep(-0.20, -0.018, sunDir.y);
    zenith = mix(zenith, vec3(0.037, 0.084, 0.216), afterglow * 0.77);
    vec3 rose = mix(vec3(0.455, 0.408, 0.62), vec3(0.946, 0.607, 0.541), forward);
    rim = mix(rim, rose, afterglow);
    vec3 air = mix(zenith, rim, horizon);
    air += mix(vec3(0.005, 0.074, 0.129), vec3(0.081, 0.074, 0.127), twilight) * (4.0 * horizon * (1.0 - horizon) * day);
#ifdef NL_LANDSCAPE
    float clearDay = day * (1.0 - twilight);
    air *= 1.0 - vec3(0.31, 0.25, 0.21) * (clearDay * (1.0 - horizon));
    air += vec3(0.155, 0.108, 0.052) * (clearDay * horizon * (0.44 + 0.56 * forward));
#endif
    float separation = 1.0 - facing;
    float halo = forward / (1.0 + 22.0 * separation);
    float glow = halo * (0.31 + 1.18 * afterglow) + halo * halo * 0.57;
    air += mix(vec3(0.92, 0.92, 0.97), vec3(1.0, 0.754, 0.64), twilight) * (SUN_GLOW * glow * smoothstep(-0.12, 0.075, sunDir.y));
#else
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
#endif
    vec3 overcast = mix(vec3(0.008, 0.015, 0.031), vec3(0.133, 0.209, 0.285), day);
    overcast *= 0.78 + 1.22 * horizon + 0.40 * forward;
    air = mix(air, overcast, cloud) + lightning() * vec3(0.125, 0.166, 0.23);
    float below = smoothstep(-0.025, 0.46, -direction.y);
    vec3 lowerSky = mix(vec3(0.004, 0.009, 0.023), vec3(0.105, 0.206, 0.319), day);
    lowerSky = mix(lowerSky, vec3(0.095, 0.089, 0.165), twilight * 0.67);
    return mix(air, lowerSky, below * 0.74);
}
