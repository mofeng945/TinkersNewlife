#if (defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)) && SURFACE_DETAIL > 0
uniform sampler2D noisetex;

float reliefGain(int kind) {
    if (kind == WATER || kind == GLASS) return 0.075;
    if (kind == GLOW || kind == LAVA) return 0.29;
    if (kind == FOLIAGE) return 0.16;
    if (kind == SNOW) return 0.46;
    if (kind == CLOTH || kind == FIXTURE) return 0.50;
    if (kind == PATINA) return 0.63;
    if (metalSurface(kind)) return 0.37;
    if (iceSurface(kind) || kind == CRYSTAL) return 0.24;
    if (kind == WOOD) return 0.63 * RELIEF_STRENGTH;
    if (kind == SAND) return 0.56 * RELIEF_STRENGTH;
    return RELIEF_STRENGTH;
}

float reliefHeight(vec3 color) {
    return dot(color, vec3(0.26, 0.61, 0.13));
}

vec3 orientedSlope(vec2 slope, vec2 texDx, vec2 texDy, vec3 posDx, vec3 posDy) {
    float handed = sign(texDx.x * texDy.y - texDy.x * texDx.y);
    vec3 tangent = posDx * texDy.y - posDy * texDx.y;
    vec3 bitangent = posDy * texDx.x - posDx * texDy.x;
    tangent *= inversesqrt(max(1e-20, dot(tangent, tangent)));
    bitangent *= inversesqrt(max(1e-20, dot(bitangent, bitangent)));
    return -handed * (tangent * slope.x + bitangent * slope.y);
}

vec2 texelBevel(vec2 coord, vec3 color, float amount, inout float cavity) {
    vec2 local = fract(coord) - 0.5;
    vec2 bevel = smoothstep(vec2(0.18), vec2(0.50), abs(local));
    float height = reliefHeight(color);
    cavity *= 1.0 - max(bevel.x, bevel.y) * (0.12 - 0.072 * height) * amount;
    return -sign(local) * bevel * (0.035 + 0.16 * height) * amount;
}

#if defined(NL_BLOCK_ENTITY)
void surfaceRelief(int materialId, int kind, vec4 texel, bool authored, inout vec3 normal,
                   inout Response response, inout float cavity) {
    vec2 coord = baseUV * vec2(textureSize(gtexture, 0));
    vec2 texDx = dFdx(coord);
    vec2 texDy = dFdy(coord);
    vec3 posDx = dFdx(relativePos);
    vec3 posDy = dFdy(relativePos);
    float footprint = max(length(texDx), length(texDy));
    float fade = (1.0 - smoothstep(0.18, 0.72, footprint)) * (1.0 - smoothstep(144.0, 576.0, dot(relativePos, relativePos)));
    if (authored || materialId == QUARTZ_MASONRY || texel.a < 0.025 || fade <= 0.0 || footprint < 0.00001) return;
    float amount = reliefGain(kind) * fade * smoothstep(0.025, 0.54, texel.a);
    vec3 grain = textureLod(noisetex, (coord * 2.0 + 0.5) / vec2(textureSize(noisetex, 0)), 0.0).rgb - 0.5;
    vec2 slope = grain.xy * (0.18 * amount);
    cavity *= 1.0 + 0.13 * grain.z * amount;
#if SURFACE_DETAIL == 2
    slope += texelBevel(coord, texel.rgb, amount, cavity);
#endif
    normal = normalize(normal + orientedSlope(slope, texDx, texDy, posDx, posDy));
    response.roughness = clamp(response.roughness + 0.065 * grain.z * amount, 0.07, 0.99);
}
#else
#if SURFACE_DETAIL == 2
flat in vec4 tileBounds;

float neighborHeight(ivec2 pixel, float center) {
    vec4 adjacent = texelFetch(gtexture, pixel, 0);
    return adjacent.a > 0.075 ? reliefHeight(adjacent.rgb) : center;
}

vec3 textureSlope(vec4 texel, vec2 texSize, vec2 texDx, vec2 texDy, vec3 posDx, vec3 posDy,
                  float amount, bool chiseled, inout float cavity, inout float roughness) {
    vec2 coord = baseUV * texSize;
    vec2 low = tileBounds.xy * texSize;
    vec2 high = tileBounds.zw * texSize;
    float coverage = max(length(texDx), length(texDy));
#if defined(NL_END)
    float lodFade = 1.0 - smoothstep(0.20, 0.69, coverage);
#else
    float lodFade = 1.0 - smoothstep(0.46, 1.12, coverage);
#endif
    if (lodFade <= 0.0 || coverage < 0.00001) return vec3(0.0);
    if (any(lessThan(low, vec2(-0.25))) || any(greaterThan(high, texSize + 0.25)) ||
        any(lessThan(high - low, vec2(2.75))) || any(lessThan(coord, low)) || any(greaterThan(coord, high))) {
        vec2 bevel = texelBevel(coord, texel.rgb, amount * lodFade, cavity);
        return orientedSlope(bevel, texDx, texDy, posDx, posDy);
    }
    ivec2 first = max(ivec2(floor(low + 0.25)), ivec2(0));
    ivec2 last = min(ivec2(ceil(high - 0.25)), ivec2(texSize)) - 1;
    ivec2 pixel = clamp(ivec2(floor(coord)), first, last);
    float center = reliefHeight(texel.rgb);
    vec2 local = fract(coord) - 0.5;
    vec2 edge = smoothstep(vec2(0.035), vec2(0.48), abs(local));
#if REFLECTION_QUALITY >= 3
    vec2 negative = vec2(neighborHeight(max(first, pixel - ivec2(1, 0)), center),
                         neighborHeight(max(first, pixel - ivec2(0, 1)), center));
    vec2 positive = vec2(neighborHeight(min(last, pixel + ivec2(1, 0)), center),
                         neighborHeight(min(last, pixel + ivec2(0, 1)), center));
    vec2 stepHeight = mix(negative, positive, greaterThan(local, vec2(0.0))) - center;
    vec2 bevel = stepHeight * sign(local);
    vec2 slope = mix(0.23 * (positive - negative), bevel, edge);
    float hollow = dot(negative + positive - 2.0 * center, vec2(0.25));
#else
    ivec2 stepUV = ivec2(sign(local));
    vec2 adjacent = vec2(neighborHeight(clamp(pixel + ivec2(stepUV.x, 0), first, last), center),
                         neighborHeight(clamp(pixel + ivec2(0, stepUV.y), first, last), center));
    vec2 stepHeight = adjacent - center;
    vec2 heightDelta = stepHeight * edge;
    vec2 slope = heightDelta * vec2(stepUV);
    float hollow = dot(heightDelta, vec2(0.59));
#endif
    float relief = amount * lodFade;
    if (chiseled) {
#if defined(NL_END)
        float resolved = 1.0 - smoothstep(0.085, 0.32, coverage);
#else
        float resolved = 1.0 - smoothstep(0.10, 0.48, coverage);
#endif
        vec2 shoulder = edge * edge;
        vec2 cut = clamp(stepHeight * 4.5, vec2(-1.0), vec2(1.0)) * shoulder;
        float groove = max(0.0, max(cut.x, cut.y));
        float lip = max(0.0, -min(cut.x, cut.y));
        float contrast = 0.30 * lip - 0.46 * groove;
        cavity *= 1.0 + clamp(contrast * relief * resolved, -0.61, 0.45);
        slope = mix(slope, stepHeight * sign(local) * shoulder * 1.64, 0.74 * resolved);
        hollow *= 1.0 - 0.63 * resolved;
    }
    cavity *= 1.0 - clamp(hollow * 1.34, -0.073, 0.27) * relief;
    roughness += clamp(hollow * 0.49, -0.042, 0.084) * relief;
    slope = clamp(slope * 2.65, vec2(-0.39), vec2(0.39));
    return relief * orientedSlope(slope, texDx, texDy, posDx, posDy);
}

vec3 grainRelief(vec2 point, ivec2 dimensions) {
    ivec2 first = ivec2(mod(floor(point), vec2(dimensions)));
    ivec2 last = first + 1;
    last -= dimensions * ivec2(greaterThanEqual(last, dimensions));
    vec2 local = fract(point);
    vec2 blend = local * local * (3.0 - 2.0 * local);
    float lowerLeft = texelFetch(noisetex, first, 0).r;
    float lowerRight = texelFetch(noisetex, ivec2(last.x, first.y), 0).r;
    float upperLeft = texelFetch(noisetex, ivec2(first.x, last.y), 0).r;
    float upperRight = texelFetch(noisetex, last, 0).r;
    vec2 rows = mix(vec2(lowerLeft, upperLeft), vec2(lowerRight, upperRight), blend.x);
    vec2 gradient = vec2(mix(lowerRight - lowerLeft, upperRight - upperLeft, blend.y), rows.y - rows.x);
    return vec3(gradient * (6.0 * local * (1.0 - local)), mix(rows.x, rows.y, blend.y) - 0.5);
}
#endif

void surfaceRelief(int materialId, int kind, vec4 texel, bool authored, inout vec3 normal,
                   inout Response response, inout float cavity) {
    vec3 posDx = dFdx(relativePos);
    vec3 posDy = dFdy(relativePos);
    vec2 texSize = vec2(textureSize(gtexture, 0));
    vec2 texDx = dFdx(baseUV) * texSize;
    vec2 texDy = dFdy(baseUV) * texSize;
    float footprint = max(length(posDx), length(posDy));
    float nearFade = (1.0 - smoothstep(0.034, 0.080, footprint)) * (1.0 - smoothstep(361.0, 1024.0, dot(relativePos, relativePos)));
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    if (kind == LAVA) return;
#endif
    if (authored || materialId == QUARTZ_MASONRY || nearFade <= 0.0 || texel.a < 0.001) return;
    bool metal = metalSurface(kind);
    bool ice = iceSurface(kind);
    bool porous = kind == SOIL || kind == SAND || kind == MUD;
    bool rugged = porous || kind == STONE || kind == WOOD;
    bool lawn = materialId == TURF && normal.y > 0.95;
    float reliefScale = rugged && !lawn ? RELIEF_STRENGTH : 1.0;
    float intensity = lawn ? 1.0 : reliefGain(kind);
    if (rugged && !lawn) intensity *= 1.22;
    if (materialId == DRESSED_STONE) {
        intensity *= 0.76;
        reliefScale *= 0.61;
    }
    vec3 slope = vec3(0.0);
#ifdef NL_NETHER_SURFACES
    if (materialId >= NETHER_ROCK && materialId <= SOUL_RUBY) {
        if (kind == GLOW || kind == FOLIAGE || kind == FIXTURE) return;
        float height = reliefHeight(texel.rgb);
        bool porousRock = materialId == NETHER_ROCK || materialId == SOUL_EARTH;
        bool cut = materialId == CUT_BASALT || materialId == CUT_BLACKSTONE || materialId == WEEPING_GLASS;
        float amount = nearFade * (cut ? 0.42 : (metal ? 0.30 : RELIEF_STRENGTH));
        if (porousRock) {
            float hollow = 1.0 - smoothstep(0.12, 0.30, height);
            cavity *= 1.0 + (0.063 - 0.28 * hollow) * amount;
        }
        if (materialId == BASALT) {
            cavity *= 1.0 + (smoothstep(0.14, 0.37, height) - 0.5) * 0.34 * amount;
            amount *= 1.44;
        }
#if SURFACE_DETAIL == 2
        slope = textureSlope(texel, texSize, texDx, texDy, posDx, posDy, amount, false, cavity, response.roughness);
        if (materialId == BASALT) slope.y *= 0.44;
#endif
        if (porousRock || metal) {
            vec2 scale = metal ? vec2(0.5, 5.0) : (materialId == SOUL_EARTH ? vec2(4.0) : vec2(2.0));
            float coverage = max(length(texDx * scale), length(texDy * scale));
            float resolved = amount * (1.0 - smoothstep(0.35, 1.06, coverage));
            if (resolved > 0.0) {
                vec2 coord = (baseUV * texSize * scale + 0.5) / vec2(textureSize(noisetex, 0));
                vec3 grain = textureLod(noisetex, coord, 0.0).rgb - 0.5;
                if (metal) {
                    slope += orientedSlope(grain.xy * vec2(0.022, 0.14) * resolved, texDx, texDy, posDx, posDy);
                    response.roughness += grain.y * 0.30 * resolved;
                } else {
                    slope += (grain - normal * dot(normal, grain)) * (0.32 * resolved);
                }
                cavity *= 1.0 + grain.z * (materialId == SOUL_EARTH ? 0.78 : 0.42) * resolved;
            }
        }
        normal = normalize(normal + slope);
        response.roughness = clamp(response.roughness, 0.08, 0.98);
        return;
    }
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    if (materialId == FORTRESS_BRICK) {
#if SURFACE_DETAIL == 2
        slope = textureSlope(texel, texSize, texDx, texDy, posDx, posDy, 1.52 * intensity * nearFade, false, cavity, response.roughness);
        normal = normalize(normal + slope);
#else
        float mortar = 1.0 - smoothstep(0.060, 0.116, reliefHeight(texel.rgb));
        cavity *= 1.0 + (0.038 - 0.20 * mortar) * intensity * nearFade;
#endif
        return;
    }
#endif
#if SURFACE_DETAIL == 2
    bool chiseled = rugged && !lawn && texel.a > 0.98;
#if defined(NL_TRANSLUCENT)
    chiseled = false;
#endif
    slope = textureSlope(texel, texSize, texDx, texDy, posDx, posDy, intensity * nearFade, chiseled, cavity, response.roughness);
#endif
    if (kind == GLASS || kind == WATER || kind == LAVA || kind == GLOW) {
#if SURFACE_DETAIL == 1
        float coverage = max(length(texDx), length(texDy));
        float resolved = nearFade * (1.0 - smoothstep(0.18, 0.55, coverage));
        vec2 bevel = texelBevel(baseUV * texSize, texel.rgb, intensity * resolved, cavity);
        slope = orientedSlope(bevel, texDx, texDy, posDx, posDy);
#endif
        normal = normalize(normal + slope);
        return;
    }
    vec3 axis = abs(normal.y) > 0.70 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);
    vec3 across = normalize(cross(normal, axis));
    vec3 along = cross(across, normal);
    vec2 noiseSize = vec2(textureSize(noisetex, 0));
    vec2 origin = vec2(dot(cameraPosition, across), dot(cameraPosition, along));
    vec2 offset = vec2(dot(relativePos, across), dot(relativePos, along));
    vec2 plane = mod(origin, noiseSize) + offset;
#if SURFACE_DETAIL == 2
    if (rugged && !lawn) {
        vec2 cells = kind == WOOD ? vec2(9.0, 23.0) : vec2(19.0, 21.0);
        if (kind == SAND) cells = vec2(27.0, 29.0);
        float scaleFade = 1.0 - smoothstep(0.35, 0.97, footprint * max(cells.x, cells.y));
#if defined(NL_END)
        scaleFade *= 1.0 - smoothstep(0.15, 0.57, footprint * max(cells.x, cells.y));
#endif
        if (scaleFade > 0.0) {
            vec3 aggregate = grainRelief(plane * cells, ivec2(noiseSize));
            float depth = kind == STONE ? 0.32 : (kind == WOOD || kind == MUD ? 0.17 : 0.36);
            depth *= reliefScale * nearFade * scaleFade;
            slope -= (across * aggregate.x + along * aggregate.y) * depth;
            cavity *= 1.0 + depth * (1.04 * aggregate.z - 0.34 * max(0.0, -aggregate.z));
            response.roughness += 0.23 * depth * aggregate.z;
        }
    }
#endif
    if (ice || kind == MUD) {
        mat2 pattern = mat2(3.8, 1.7, -1.7, 3.8);
        vec2 veinsUV = mod(pattern * origin, noiseSize) + pattern * offset;
        vec3 veins = textureLod(noisetex, (veinsUV + 0.5) / noiseSize, 0.0).rgb;
        float cloud = smoothstep(0.26, 0.77, 0.71 * veins.r + 0.29 * veins.g) - 0.5;
        float coarse = kind == ICE ? 0.34 : 1.0;
        cavity *= 1.0 + (ice ? 0.22 : 0.15) * coarse * cloud * nearFade;
        response.roughness += (ice ? 0.155 : 0.23) * coarse * cloud * nearFade;
        slope += (across * (veins.g - 0.5) + along * (veins.b - 0.5)) * (ice ? 0.052 : 0.13) * coarse * nearFade;
    }
    vec2 scale = kind == SAND ? vec2(99.0, 85.0) : vec2(57.0, 63.0);
    if (metal && kind != PATINA) scale = vec2(7.0, 94.0);
    if (kind == WOOD) scale = vec2(11.0, 53.0);
    if (kind == MUD || ice) scale = vec2(21.0, 26.0);
#if SURFACE_DETAIL == 1
    if (rugged && !lawn) scale = floor(scale * 0.5);
#endif
    float resolved = nearFade * (1.0 - smoothstep(0.34, 1.06, footprint * max(scale.x, scale.y)));
#if defined(NL_END)
    resolved *= 1.0 - smoothstep(0.14, 0.51, footprint * max(scale.x, scale.y));
#endif
    if (resolved > 0.0) {
        vec2 noiseUV = (plane * scale + 0.5) / noiseSize;
        vec3 grain = textureLod(noisetex, noiseUV, 0.0).rgb - 0.5;
        float grit = porous ? 0.46 : 0.25;
        if (!rugged) grit *= intensity;
        if (kind == MUD) grit = 0.24;
        if (metal || ice || kind == CRYSTAL) grit = kind == PATINA ? 0.12 : 0.038;
        slope += (across * grain.x + along * grain.y) * grit * resolved * reliefScale;
        float contrast = porous ? 0.33 : 0.16;
        if (kind == SAND) contrast = 0.77;
        if (metal) contrast = 0.28;
#if !defined(NL_TRANSLUCENT)
        if (rugged && !lawn) {
            float pore = smoothstep(0.095, 0.39, -grain.z);
            contrast += kind == STONE ? 0.28 : 0.11;
            cavity *= 1.0 + (0.028 - 0.19 * pore) * resolved * intensity;
        }
#endif
        cavity *= 1.0 + grain.z * contrast * resolved * intensity;
        response.roughness += grain.z * (metal ? 0.16 : 0.096) * resolved;
        if (kind == SAND) cavity *= 1.0 - 0.26 * smoothstep(0.19, 0.47, grain.x) * resolved;
    }
    response.roughness = clamp(response.roughness, 0.07, 0.99);
    normal = normalize(normal + slope);
}
#endif
#endif
