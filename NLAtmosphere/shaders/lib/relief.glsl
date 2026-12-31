#if defined(NL_TERRAIN) && SURFACE_DETAIL > 0
uniform sampler2D noisetex;

#if SURFACE_DETAIL == 2
flat in vec4 tileBounds;

float reliefHeight(vec3 color) {
    return dot(color, vec3(0.26, 0.61, 0.13));
}

float neighborHeight(ivec2 pixel, float center) {
    vec4 adjacent = texelFetch(gtexture, pixel, 0);
    return adjacent.a > 0.075 ? reliefHeight(adjacent.rgb) : center;
}

vec3 textureSlope(vec4 texel, vec2 texSize, vec2 texDx, vec2 texDy, vec3 posDx, vec3 posDy,
                  float amount, inout float cavity, inout float roughness) {
    vec2 coord = baseUV * texSize;
    vec2 low = tileBounds.xy * texSize;
    vec2 high = tileBounds.zw * texSize;
    float coverage = max(length(texDx), length(texDy));
    float lodFade = 1.0 - smoothstep(0.38, 1.04, coverage);
    if (lodFade <= 0.0 || any(lessThan(low, vec2(-0.25))) || any(greaterThan(high, texSize + 0.25)) ||
        any(lessThan(high - low, vec2(2.75))) || any(lessThan(coord, low)) || any(greaterThan(coord, high))) return vec3(0.0);
    ivec2 first = max(ivec2(floor(low + 0.25)), ivec2(0));
    ivec2 last = min(ivec2(ceil(high - 0.25)), ivec2(texSize)) - 1;
    ivec2 pixel = clamp(ivec2(floor(coord)), first, last);
    float center = reliefHeight(texel.rgb);
    vec2 local = fract(coord) - 0.5;
    vec2 edge = smoothstep(vec2(0.13), vec2(0.50), abs(local));
#if REFLECTION_QUALITY >= 3
    vec2 negative = vec2(neighborHeight(max(first, pixel - ivec2(1, 0)), center),
                         neighborHeight(max(first, pixel - ivec2(0, 1)), center));
    vec2 positive = vec2(neighborHeight(min(last, pixel + ivec2(1, 0)), center),
                         neighborHeight(min(last, pixel + ivec2(0, 1)), center));
    vec2 slope = (mix(negative, positive, greaterThan(local, vec2(0.0))) - center) * sign(local) * edge;
    float hollow = dot(negative + positive - 2.0 * center, vec2(0.25));
#else
    ivec2 stepUV = ivec2(sign(local));
    vec2 adjacent = vec2(neighborHeight(clamp(pixel + ivec2(stepUV.x, 0), first, last), center),
                         neighborHeight(clamp(pixel + ivec2(0, stepUV.y), first, last), center));
    vec2 heightDelta = (adjacent - center) * edge;
    vec2 slope = heightDelta * vec2(stepUV);
    float hollow = dot(heightDelta, vec2(0.59));
#endif
    float relief = amount * lodFade;
    cavity *= 1.0 - clamp(hollow * 0.88, -0.060, 0.21) * relief;
    roughness += clamp(hollow * 0.49, -0.042, 0.084) * relief;
    float handed = sign(texDx.x * texDy.y - texDy.x * texDx.y);
    vec3 tangent = posDx * texDy.y - posDy * texDx.y;
    vec3 bitangent = posDy * texDx.x - posDx * texDy.x;
    tangent *= inversesqrt(max(1e-20, dot(tangent, tangent)));
    bitangent *= inversesqrt(max(1e-20, dot(bitangent, bitangent)));
    slope = clamp(slope * 2.15, vec2(-0.34), vec2(0.34));
    return -handed * relief * (tangent * slope.x + bitangent * slope.y);
}
#endif

void surfaceRelief(int kind, vec4 texel, vec3 world, bool authored, inout vec3 normal,
                   inout Response response, inout float cavity) {
    vec3 posDx = dFdx(relativePos);
    vec3 posDy = dFdy(relativePos);
#if SURFACE_DETAIL == 2
    vec2 texSize = vec2(textureSize(gtexture, 0));
    vec2 texDx = dFdx(baseUV) * texSize;
    vec2 texDy = dFdy(baseUV) * texSize;
#endif
    float footprint = max(length(posDx), length(posDy));
    float nearFade = (1.0 - smoothstep(0.026, 0.078, footprint)) * (1.0 - smoothstep(256.0, 576.0, dot(relativePos, relativePos)));
    if (authored || nearFade <= 0.0) return;
    bool metal = metalSurface(kind);
    bool ice = iceSurface(kind);
    bool porous = kind == SOIL || kind == SAND || kind == MUD;
    if (!metal && !ice && !porous && kind != STONE && kind != WOOD && kind != CRYSTAL) return;
    float intensity = metal ? 0.37 : (ice || kind == CRYSTAL ? 0.24 : 1.0);
    if (kind == WOOD || kind == PATINA) intensity = 0.63;
    if (kind == SAND) intensity = 0.56;
    vec3 slope = vec3(0.0);
#if SURFACE_DETAIL == 2
    slope = textureSlope(texel, texSize, texDx, texDy, posDx, posDy, intensity * nearFade, cavity, response.roughness);
#endif
    vec3 axis = abs(normal.y) > 0.70 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);
    vec3 across = normalize(cross(normal, axis));
    vec3 along = cross(across, normal);
    vec2 plane = vec2(dot(world, across), dot(world, along));
    vec2 noiseSize = vec2(textureSize(noisetex, 0));
    if (ice || kind == MUD) {
        vec3 veins = textureLod(noisetex, (mat2(3.8, 1.7, -1.7, 3.8) * plane + 0.5) / noiseSize, 0.0).rgb;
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
    float resolved = nearFade * (1.0 - smoothstep(0.34, 1.06, footprint * max(scale.x, scale.y)));
    if (resolved > 0.0) {
        vec2 noiseUV = (plane * scale + 0.5) / noiseSize;
        vec3 grain = textureLod(noisetex, noiseUV, 0.0).rgb - 0.5;
        float grit = porous ? 0.46 : 0.25;
        if (kind == MUD) grit = 0.24;
        if (metal || ice || kind == CRYSTAL) grit = kind == PATINA ? 0.12 : 0.038;
        slope += (across * grain.x + along * grain.y) * grit * resolved;
        float contrast = porous ? 0.33 : 0.16;
        if (kind == SAND) contrast = 0.77;
        if (metal) contrast = 0.28;
        cavity *= 1.0 + grain.z * contrast * resolved * intensity;
        response.roughness += grain.z * (metal ? 0.16 : 0.096) * resolved;
        if (kind == SAND) cavity *= 1.0 - 0.26 * smoothstep(0.19, 0.47, grain.x) * resolved;
    }
    response.roughness = clamp(response.roughness, 0.07, 0.99);
    normal = normalize(normal + slope);
}
#endif
