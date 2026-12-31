#if defined(BIOME_NETHER_WASTES) && defined(BIOME_CRIMSON_FOREST) && defined(BIOME_WARPED_FOREST) && defined(BIOME_SOUL_SAND_VALLEY) && defined(BIOME_BASALT_DELTAS)
uniform float nlWastes;
uniform float nlCrimson;
uniform float nlWarped;
uniform float nlValley;
uniform float nlDeltas;
#else
const float nlWastes = 0.0;
const float nlCrimson = 0.0;
const float nlWarped = 0.0;
const float nlValley = 0.0;
const float nlDeltas = 0.0;
#endif

float otherNetherBiome() {
    return clamp(1.0 - (nlWastes + nlCrimson + nlWarped + nlValley + nlDeltas), 0.0, 1.0);
}

vec3 netherTint() {
    vec3 shift = vec3(0.28, -0.16, 0.07) * nlCrimson + vec3(-0.45, 0.62, 0.43) * nlWarped;
    shift += vec3(-0.37, 0.32, 0.69) * nlValley + vec3(-0.11, -0.04, 0.14) * nlDeltas;
    vec3 nativeHue = fogColor - dot(fogColor, vec3(0.30, 0.58, 0.12));
    shift += clamp(nativeHue, vec3(-0.32), vec3(0.36)) * otherNetherBiome();
    return 1.0 + shift * NETHER_BIOME_TINT;
}

vec3 netherHaze(float low, float bank, vec3 nativeFog) {
    vec3 wastes = mix(vec3(0.070, 0.031, 0.061), vec3(0.225, 0.054, 0.024), low);
    wastes += vec3(0.109, 0.040, 0.006) * bank;
    vec3 vault = vec3(0.103, 0.017, 0.060) * nlCrimson + vec3(0.014, 0.046, 0.090) * nlWarped;
    vault += vec3(0.028, 0.063, 0.100) * nlValley + vec3(0.050, 0.039, 0.067) * nlDeltas;
    vec3 floorMist = vec3(0.216, 0.033, 0.044) * nlCrimson + vec3(0.013, 0.151, 0.146) * nlWarped;
    floorMist += vec3(0.041, 0.142, 0.205) * nlValley + vec3(0.110, 0.064, 0.070) * nlDeltas;
    vec3 regional = mix(vault, floorMist, low) + wastes * nlWastes;
    regional += bank * (vec3(0.088, 0.027, 0.004) * nlDeltas + vec3(0.015, 0.044, 0.054) * nlValley);
    regional += (nativeFog * 0.90 + vec3(0.012, 0.010, 0.016)) * otherNetherBiome();
    return mix(nativeFog, mix(wastes, regional, NETHER_BIOME_TINT), 0.72);
}
