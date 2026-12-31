const int METAL = 101;
const int WOOD = 102;
const int CLOTH = 103;
const int GLASS = 104;
const int STONE = 105;
const int SOIL = 106;
const int FOLIAGE = 107;
const int SNOW = 108;
const int WATER = 109;
const int GLOW = 110;
const int CRYSTAL = 111;
const int MACHINE = 112;
const int SAND = 113;
const int LAVA = 114;
const int ICE = 115;
const int PACKED_ICE = 116;
const int MUD = 117;
const int COPPER = 118;
const int PATINA = 119;
const int CLEAR_GLASS = 120;
const int FIXTURE = 121;
const int GRASS_BLADES = 122;
const int TURF = 123;
const int END_MASONRY = 124;
const int FORTRESS_BRICK = 125;
const int NETHER_ROCK = 126;
const int BASALT = 127;
const int CUT_BASALT = 128;
const int BLACKSTONE = 129;
const int CUT_BLACKSTONE = 130;
const int SOUL_EARTH = 131;
const int DEBRIS = 132;
const int GILDED = 133;
const int QUARTZ_VEIN = 134;
const int MAGMA_CRUST = 135;
const int WEEPING_GLASS = 136;
const int NETHER_ALLOY = 137;
const int SOUL_LAMP = 138;
const int SOUL_FLAME = 139;
const int LUMINOUS_FUNGUS = 140;
const int GLOWSTONE = 141;
const int NETHER_CANOPY = 142;
const int SOUL_MAGMA = 143;
const int SOUL_RUBY = 144;
const int FUNGAL_STEM = 145;
const int DRESSED_STONE = 146;
const int QUARTZ_MASONRY = 147;
const int NETHER_GOLD = 149;
const int INFESTED_ROCK = 163;
const int INFESTED_WOOD = 164;
const int BRUSH_SAND = 165;
const int BRUSH_SOIL = 166;
const int BRUSH_SOUL = 167;
const int BRUSH_ROCK = 168;
const int BRUSH_PURPUR = 169;
const int FIRM_SAND = 170;
const int FIRM_MUD = 171;
const int DRY_FIELD = 172;
const int WET_FIELD = 179;
const int LEATHER = 202;
const int SHELL = 204;

#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE) && defined(NL_TERRAIN)
#ifdef NETHER_MATERIALS
#define NL_NETHER_SURFACES 1
#endif
#endif

float peak(vec3 color) {
    return max(color.r, max(color.g, color.b));
}

bool woodenGrip(vec3 color) {
    return color.r > color.g * 1.22 && color.g > color.b * 1.19 && color.g < 0.49;
}

bool metalSurface(int kind) {
    return kind == METAL || kind == COPPER || kind == PATINA;
}

bool iceSurface(int kind) {
    return kind == ICE || kind == PACKED_ICE;
}

#if defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)
int substrate(int sourceId) {
    if (sourceId < NETHER_GOLD) return sourceId;
    if (sourceId == 182 || sourceId == 183) return GRASS_BLADES;
    if (sourceId >= 180 && sourceId <= 186) return FOLIAGE;
    if (sourceId >= DRY_FIELD && sourceId <= WET_FIELD) return SOIL;
    if (sourceId == FIRM_SAND) return SAND;
    if (sourceId == FIRM_MUD) return MUD;
    if (sourceId == NETHER_GOLD) return GILDED;
    if (sourceId < INFESTED_ROCK || sourceId > BRUSH_PURPUR) return sourceId;
    if (sourceId == INFESTED_WOOD) return WOOD;
    if (sourceId == BRUSH_SAND) return SAND;
    if (sourceId == BRUSH_SOIL) return SOIL;
    if (sourceId == BRUSH_SOUL) return SOUL_EARTH;
    if (sourceId == BRUSH_PURPUR) return DRESSED_STONE;
    return STONE;
}
#endif

int identifyMaterial(int materialId, vec4 texel) {
#if defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)
    if (materialId == GRASS_BLADES) return FOLIAGE;
    if (materialId == TURF) return SOIL;
    if (materialId == END_MASONRY || materialId == FORTRESS_BRICK || materialId == DRESSED_STONE || materialId == QUARTZ_MASONRY) return STONE;
    if (materialId >= NETHER_ROCK && materialId <= FUNGAL_STEM) {
        if (materialId == SOUL_EARTH) return SAND;
        if (materialId == NETHER_ALLOY) return METAL;
        if (materialId == SOUL_LAMP) return FIXTURE;
        if (materialId >= SOUL_FLAME && materialId <= GLOWSTONE) return GLOW;
        if (materialId == NETHER_CANOPY) return FOLIAGE;
        if (materialId == FUNGAL_STEM) return WOOD;
#ifndef NL_NETHER_SURFACES
        if (materialId == MAGMA_CRUST || materialId == SOUL_MAGMA) return GLOW;
#endif
        return STONE;
    }
#else
    if (materialId == 201 || materialId == 213) return METAL;
    if (materialId == 203) return CLOTH;
    if (materialId == 211) return woodenGrip(texel.rgb) ? WOOD : METAL;
    if (materialId == 212) return WOOD;
    if (materialId == LEATHER || materialId == SHELL) return materialId;
#endif
    if (materialId == CLEAR_GLASS) return GLASS;
    if (materialId == FIXTURE) return FIXTURE;
    if (materialId == MACHINE) return woodenGrip(texel.rgb) ? WOOD : METAL;
    if (materialId >= METAL && materialId <= PATINA) return materialId;
#if defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)
#if defined(NL_TRANSLUCENT) || defined(NL_BLOCK_ENTITY)
    if (texel.a < 0.80) return GLASS;
#else
    if (texel.a < 0.98) return FOLIAGE;
#endif
    if (texel.g > max(texel.r, texel.b) * 1.32) return FOLIAGE;
    if (woodenGrip(texel.rgb)) return WOOD;
    return STONE;
#else
    return CLOTH;
#endif
}

struct Response {
    float roughness;
    float baseReflectance;
    float strength;
    float tint;
    float absorb;
};

Response materialResponse(int kind) {
    if (kind == GLOW) return Response(1.0, 0.0, 0.0, 0.0, 0.0);
    if (kind == FIXTURE) return Response(0.63, 0.053, 0.17, 0.26, 0.0);
    if (kind == WATER) return Response(0.115, 0.027, 0.72, 0.05, 0.0);
#ifdef MATERIAL_REFLECTION
    if (kind == METAL) return Response(0.26, 0.71, 0.76, 0.86, 0.47);
    if (kind == COPPER) return Response(0.315, 0.64, 0.71, 0.93, 0.54);
    if (kind == PATINA) return Response(0.49, 0.285, 0.49, 0.64, 0.64);
    if (kind == GLASS) return Response(0.105, 0.066, 0.82, 0.13, 0.23);
    if (kind == ICE) return Response(0.205, 0.101, 0.77, 0.41, 0.13);
    if (kind == PACKED_ICE) return Response(0.365, 0.126, 0.64, 0.48, 0.14);
    if (kind == CRYSTAL) return Response(0.18, 0.14, 0.61, 0.59, 0.19);
    if (kind == LEATHER) return Response(0.72, 0.036, 0.16, 0.20, 0.40);
    if (kind == SHELL) return Response(0.61, 0.05, 0.21, 0.27, 0.45);
    if (kind == WOOD) return Response(0.77, 0.034, 0.18, 0.15, 0.48);
    if (kind == SOIL) return Response(0.88, 0.023, 0.12, 0.08, 0.48);
    if (kind == MUD) return Response(0.62, 0.049, 0.29, 0.095, 0.82);
    if (kind == STONE) return Response(0.81, 0.041, 0.20, 0.05, 1.0);
    if (kind == SAND) return Response(0.935, 0.024, 0.067, 0.0, 0.27);
    if (kind == SNOW) return Response(0.96, 0.021, 0.04, 0.0, 0.08);
    if (kind == FOLIAGE) return Response(0.76, 0.03, 0.12, 0.11, 0.26);
    return Response(0.93, 0.022, 0.066, 0.07, 0.17);
#else
    return Response(0.76, 0.038, 0.18, 0.04, 0.62);
#endif
}

float coatedRoughness(Response response, float wet, float pool) {
    float sheen = max(wet, pool);
    float rough = mix(response.roughness, min(response.roughness, 0.395), sheen);
    return mix(rough, 0.165, pool);
}

#if defined(NL_TERRAIN) && defined(MATERIAL_REFLECTION) && (defined(NL_END) || defined(NL_OVERWORLD))
float facetGloss(vec3 normal, vec3 toEye, vec3 toLight, float rough, float strength) {
#if defined(NL_END) || defined(NL_MINING)
    vec3 axis = vec3(-0.418, 0.820, 0.390);
#else
    vec3 axis = normalize(vec3(toLight.x * 0.53, 1.0, toLight.z * 0.53));
#endif
    vec3 reflected = reflect(-toEye, normal);
    float focus = max(0.0, dot(reflected, axis));
    float gloss = 1.0 - rough;
    float lobe = smoothstep(0.28 + 0.63 * gloss, 1.0, focus);
    if (strength > 0.42) {
        float band = abs(dot(reflected.xz, vec2(0.84, -0.54)) + 0.125);
        float vault = 1.0 - smoothstep(0.0, 0.18 + 0.48 * rough, band);
        lobe = 0.32 * lobe + 0.68 * vault * max(0.0, reflected.y);
    }
    return lobe * min(0.27, 0.58 * strength * gloss);
}
#endif

vec3 reflectSurface(vec3 diffuse, vec3 albedo, Response response, vec3 normal, vec3 toEye,
                    vec3 toLight, vec3 toSun, float skylight, float direct, float wet, float pool,
                    float rough, out float reflectionMask) {
    vec3 reflected = reflect(-toEye, normal);
    float grazing = 1.0 - clamp(dot(normal, toEye), 0.0, 1.0);
    float fresnel = mix(response.baseReflectance, 1.0, grazing * grazing * grazing * grazing * grazing);
    float strength = min(0.94, response.strength + 0.23 * wet + 0.54 * pool);
    float gloss = 1.0 - rough;
    float sheen = max(0.0, dot(reflected, toLight));
    vec3 matte = diffuse + vec3(1.0, 0.90, 0.76) * (0.087 * direct * strength * gloss * sheen * sheen);
    reflectionMask = 0.0;
    if (rough >= 0.68) return matte;
    float conductor = smoothstep(0.23, 0.64, response.baseReflectance);
    vec3 hue = albedo / max(0.092, peak(albedo));
    vec3 tint = mix(vec3(1.0), hue, response.tint * (1.0 - 0.55 * pool));
    tint = mix(tint, vec3(1.0), grazing * grazing * (0.23 + 0.44 * wet));
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 environment = netherReflection(reflected.y, skylight);
    skylight = 0.88;
#elif defined(NL_END) && defined(END_SKY)
    vec3 environment = mix(vec3(0.038, 0.018, 0.082), vec3(0.085, 0.07, 0.155), abs(reflected.y));
    skylight = 0.82;
#elif REFLECTION_QUALITY >= 2 && (defined(NL_OVERWORLD) || MODDED_SKY == 1)
    vec3 environment = airColor(reflected, toSun);
#else
    vec3 environment = mix(linearColor(fogColor), linearColor(skyColor), smoothstep(-0.12, 0.78, reflected.y));
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    float skyShare = 0.86;
#else
    float skyShare = smoothstep(-0.18 - rough * 0.35, 0.09 + rough * 0.35, reflected.y);
#endif
    vec3 ambient = diffuse * 0.57 + vec3(0.004, 0.005, 0.008) * skylight;
#if defined(NL_OVERWORLD)
    float rim = exp2(-abs(reflected.y) * 10.0);
    vec3 horizon = mix(vec3(0.035, 0.062, 0.107), vec3(0.83, 0.79, 0.67), daylight(toSun.y));
    ambient += horizon * (0.075 + 0.48 * rim) * skylight * response.tint;
#endif
    environment = mix(ambient, environment, skyShare * skylight);
    float highlight = pow(sheen, 6.0 + 462.0 * gloss * gloss * gloss * gloss);
    if (conductor > 0.0) {
        float broad = pow(sheen, 4.0 + 36.0 * gloss * gloss);
        highlight = mix(highlight, 0.78 * highlight + 0.24 * broad, conductor);
    }
    float coating = (0.026 * wet + 0.205 * pool) * skyShare;
    float skyWeight = (fresnel + coating) * strength * (0.14 + 0.82 * gloss);
    reflectionMask = clamp((fresnel + 0.12 * wet + 0.16 * pool + 0.03) * strength * gloss, 0.0, 0.69);
    vec3 surface = mix(diffuse * (1.0 - 0.24 * conductor), environment * tint, min(0.78, skyWeight));
#if defined(NL_END)
    vec3 lamp = vec3(0.66, 0.69, 0.91);
#elif defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 lamp = vec3(1.0, 0.38, 0.085);
#else
    vec3 lamp = mix(vec3(0.24, 0.44, 0.85), sunTint(toSun.y), daylight(toSun.y));
#endif
    surface += lamp * tint * (direct * highlight * strength * (0.065 + 1.84 * gloss * gloss));
    return mix(matte, surface, smoothstep(0.32, 0.56, gloss));
}
