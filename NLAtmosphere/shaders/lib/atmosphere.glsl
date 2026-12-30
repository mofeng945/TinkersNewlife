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

vec3 worldDirection(vec3 viewDirection) {
    return normalize(mat3(gbufferModelViewInverse) * viewDirection);
}

float stormCover() {
#if defined(NL_OVERWORLD)
    return clamp(rainStrength * 0.84 + thunderStrength * 0.16, 0.0, 1.0);
#else
    return 0.0;
#endif
}

float rainArea() {
#if defined(NL_OVERWORLD)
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

float daylight(float sunHeight) {
    return smoothstep(-0.16, 0.18, sunHeight);
}

vec3 airColor(vec3 direction, vec3 sunDir) {
    float day = daylight(sunDir.y);
    float cloud = stormCover();
    float horizon = 1.0 - smoothstep(-0.05, 0.65, direction.y);
    float twilight = (1.0 - smoothstep(0.0, 0.29, abs(sunDir.y))) * (1.0 - cloud);
    float facing = max(dot(direction, sunDir), 0.0);
    vec3 fog = linearColor(fogColor);
    vec3 zenith = mix(linearColor(vec3(0.029, 0.050, 0.105)), linearColor(vec3(0.21, 0.455, 0.78)), day);
    zenith = mix(zenith, linearColor(skyColor), 0.39);
    vec3 rim = mix(linearColor(vec3(0.077, 0.105, 0.165)), linearColor(vec3(0.79, 0.884, 0.936)), day);
    rim = mix(rim, fog, 0.44);
    vec3 air = mix(zenith, rim, horizon);
    air += vec3(0.43, 0.145, 0.032) * twilight * horizon * (0.24 + facing * facing);
    air += vec3(0.41, 0.335, 0.205) * pow(facing, 18.0) * day * (1.0 - cloud);
    vec3 overcast = mix(air * vec3(0.46, 0.55, 0.68), fog, 0.43);
    return mix(air, overcast, cloud) + lightning() * vec3(0.078, 0.101, 0.14);
}
