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
const int LEATHER = 202;
const int SHELL = 204;

float peak(vec3 color) {
    return max(color.r, max(color.g, color.b));
}

bool woodenGrip(vec3 color) {
    return color.r > color.g * 1.22 && color.g > color.b * 1.19 && color.g < 0.49;
}

int identifyMaterial(int materialId, vec4 texel) {
    if (materialId == 201 || materialId == 213) return METAL;
    if (materialId == 203) return CLOTH;
    if (materialId == 211 || materialId == MACHINE) return woodenGrip(texel.rgb) ? WOOD : METAL;
    if (materialId == 212) return WOOD;
    if (materialId >= METAL && materialId <= LAVA) return materialId;
    if (materialId == LEATHER || materialId == SHELL) return materialId;
#if defined(NL_TERRAIN)
    if (texel.a < 0.80) return GLASS;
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
    if (kind == WATER) return Response(0.115, 0.027, 0.72, 0.05, 0.0);
#ifdef MATERIAL_REFLECTION
    if (kind == METAL) return Response(0.235, 0.69, 0.79, 0.90, 0.70);
    if (kind == GLASS) return Response(0.10, 0.084, 0.75, 0.38, 0.28);
    if (kind == CRYSTAL) return Response(0.18, 0.14, 0.61, 0.59, 0.19);
    if (kind == LEATHER) return Response(0.72, 0.036, 0.16, 0.20, 0.40);
    if (kind == SHELL) return Response(0.61, 0.05, 0.21, 0.27, 0.45);
    if (kind == WOOD) return Response(0.77, 0.034, 0.18, 0.15, 0.48);
    if (kind == SOIL) return Response(0.91, 0.023, 0.11, 0.08, 0.38);
    if (kind == STONE) return Response(0.81, 0.041, 0.20, 0.05, 1.0);
    if (kind == SAND || kind == SNOW) return Response(0.96, 0.021, 0.04, 0.0, 0.08);
    if (kind == FOLIAGE) return Response(0.76, 0.03, 0.12, 0.11, 0.26);
    return Response(0.93, 0.022, 0.066, 0.07, 0.17);
#else
    return Response(0.76, 0.038, 0.18, 0.04, 0.62);
#endif
}

float coatedRoughness(Response response, float wet, float pool) {
    float sheen = max(wet, pool);
    float rough = mix(response.roughness, min(response.roughness, 0.32), sheen);
    return mix(rough, 0.075, pool);
}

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
    vec3 hue = albedo / max(0.11, peak(albedo));
    vec3 tint = mix(vec3(1.0), hue, response.tint);
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 environment = mix(vec3(0.39, 0.078, 0.017), vec3(0.072, 0.020, 0.025), smoothstep(-0.4, 0.85, reflected.y));
    skylight = 0.94;
#elif defined(NL_END) && defined(END_SKY)
    vec3 environment = mix(vec3(0.038, 0.018, 0.082), vec3(0.085, 0.07, 0.155), abs(reflected.y));
    skylight = 0.82;
#elif REFLECTION_QUALITY >= 2 && (defined(NL_OVERWORLD) || MODDED_SKY == 1)
    vec3 environment = airColor(reflected, toSun);
#else
    vec3 environment = mix(linearColor(fogColor), linearColor(skyColor), smoothstep(-0.12, 0.78, reflected.y));
#endif
    float skyShare = smoothstep(-0.18 - rough * 0.35, 0.09 + rough * 0.35, reflected.y);
    vec3 ambient = diffuse * 0.57 + vec3(0.004, 0.005, 0.008) * skylight;
#if defined(NL_OVERWORLD)
    float rim = exp2(-abs(reflected.y) * 10.0);
    vec3 horizon = mix(vec3(0.035, 0.062, 0.107), vec3(0.83, 0.79, 0.67), daylight(toSun.y));
    ambient += horizon * (0.075 + 0.48 * rim) * skylight * response.tint;
#endif
    environment = mix(ambient, environment, skyShare * skylight);
    float highlight = pow(sheen, 8.0 + 235.0 * gloss * gloss);
    float coating = (0.041 * wet + 0.117 * pool) * skyShare;
    float skyWeight = (fresnel + coating) * strength * (0.14 + 0.82 * gloss);
    reflectionMask = clamp((fresnel + 0.12 * wet + 0.16 * pool + 0.03) * strength * gloss, 0.0, 0.69);
    vec3 surface = mix(diffuse, environment * tint, min(0.78, skyWeight));
    vec3 lamp = mix(vec3(0.24, 0.44, 0.85), sunTint(toSun.y), daylight(toSun.y));
    surface += lamp * tint * (direct * highlight * strength * (0.065 + 2.15 * gloss * gloss));
    return mix(matte, surface, smoothstep(0.32, 0.56, gloss));
}
