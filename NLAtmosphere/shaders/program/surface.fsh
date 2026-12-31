/* DRAWBUFFERS:012 */
#include "/lib/settings.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/shadow.glsl"
#include "/lib/material.glsl"
#include "/lib/lighting.glsl"
#include "/lib/rain.glsl"
#include "/lib/buffers.glsl"
#include "/lib/pbr.glsl"

uniform sampler2D gtexture;
uniform sampler2D lightmap;
uniform vec3 cameraPosition;
in vec4 vertexTint;
in vec2 baseUV;
in vec2 lightUV;
in vec2 lightLevel;
in vec3 relativePos;
in vec3 worldNormal;
#if defined(NL_TERRAIN)
flat in int blockKind;
#else
uniform int currentRenderedItemId;
uniform int blockEntityId;
uniform vec4 entityColor;
#endif
#include "/lib/relief.glsl"
#if defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT) && defined(PUDDLES)
#ifdef FURROW_WATER
#define NL_FURROWS 1
#include "/lib/furrows.glsl"
#endif
#endif
#if defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
#ifdef FOOTPRINTS
#define NL_PRINT_RECEIVER 1
#endif
#elif defined(NL_TERRAIN) && WATER_QUALITY > 0
#ifdef SWIM_WAKES
#define NL_WAKE_RECEIVER 1
#endif
#endif
#if defined(NL_PRINT_RECEIVER) || defined(NL_WAKE_RECEIVER)
#include "/lib/trail_surface.glsl"
#endif
#if defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT) && SURFACE_DETAIL > 0
#ifdef DISCOVERY_MARKS
#define NL_DISCOVERY_MARKS 1
#include "/lib/discovery.glsl"
#endif
#endif
#if defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)
#ifdef ORE_GLOW
#define NL_ORE_GLOW 1
#include "/lib/ore_glow.glsl"
#endif
#endif
#ifdef NL_NETHER_SURFACES
#include "/lib/nether_surface.glsl"
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE) && defined(NL_TERRAIN)
#include "/lib/molten.glsl"
#endif
#if defined(NL_TRANSLUCENT) && defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY > 0
#include "/lib/glass.glsl"
#endif

void shadeSurface() {
    vec4 texel = texture(gtexture, baseUV);
    vec4 surfaceTint = vertexTint;
#if defined(NL_TERRAIN)
    surfaceTint.a = 1.0;
#endif
#if defined(NL_TERRAIN)
    vec4 base = vec4(linearColor(texel.rgb), texel.a);
    if (any(notEqual(surfaceTint.rgb, vec3(1.0)))) base.rgb *= linearColor(surfaceTint.rgb);
#else
    vec4 base = vec4(linearColor(texel.rgb) * linearColor(surfaceTint.rgb), texel.a * surfaceTint.a);
#endif
#if defined(NL_TERRAIN)
    int materialId = blockKind;
#else
#if defined(NL_BLOCK_ENTITY)
    int materialId = blockEntityId;
#else
    int materialId = currentRenderedItemId;
#if defined(NL_ENTITY_BODY)
    bool equipment = (materialId >= 201 && materialId <= 204) || (materialId >= 211 && materialId <= 213);
    if (!equipment) materialId = 0;
#else
    if (materialId == 65535) materialId = 0;
    if (materialId <= 0 && blockEntityId >= METAL && blockEntityId <= FORTRESS_BRICK) materialId = blockEntityId;
#endif
#endif
    base.rgb = mix(base.rgb, linearColor(entityColor.rgb), entityColor.a);
#endif
#if defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)
    int sourceId = materialId;
    materialId = substrate(sourceId);
#endif
    int kind = identifyMaterial(materialId, texel * surfaceTint);
    bool armor = materialId >= 201 && materialId <= 204;
    bool emissive = kind == GLOW || kind == LAVA;
#if !defined(NL_TERRAIN) && !defined(NL_ENTITY_BODY) && !defined(NL_BLOCK_ENTITY)
    emissive = emissive || (materialId <= 0 && lightLevel.x > 0.99 && lightLevel.y > 0.99);
#endif
    bool missingNormal = dot(worldNormal, worldNormal) < 0.0001;
    vec3 geometric = missingNormal ? vec3(0.0, 1.0, 0.0) : normalize(worldNormal);
#if defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)
    vec3 face = cross(dFdx(relativePos), dFdy(relativePos));
    if (missingNormal && dot(face, face) > 1e-24) {
        geometric = normalize(face);
        missingNormal = false;
    }
#elif defined(NL_ENTITY_BODY)
    vec3 face = cross(dFdx(relativePos), dFdy(relativePos));
    if (!equipment && missingNormal) {
        if (dot(face, face) > 1e-24) geometric = normalize(face) * (gl_FrontFacing ? 1.0 : -1.0);
        missingNormal = false;
    }
#endif
#if defined(NL_END) || defined(NL_OVERWORLD) || (defined(NL_NETHER) && defined(NETHER_ATMOSPHERE))
    vec3 light = vec3(0.0);
    bool needsLightmap = missingNormal || nightVision > 0.0 || darknessLightFactor > 0.0;
#if defined(NL_OVERWORLD) && !defined(NL_MINING)
    needsLightmap = needsLightmap || lightLevel.y < 1.0;
#endif
    if (needsLightmap) {
        light = linearColor(textureLod(lightmap, clamp(lightUV, 0.03125, 0.96875), 0.0).rgb);
    }
#else
    vec3 light = lightAt(lightmap, lightUV);
#endif
    vec3 normal = geometric;
    Response response = materialResponse(kind);
#if defined(NL_TERRAIN) && defined(MATERIAL_REFLECTION)
    if (materialId == DRESSED_STONE) response = Response(0.70, 0.051, 0.34, 0.055, 0.94);
    if (materialId == QUARTZ_MASONRY) response = Response(0.68, 0.046, 0.25, 0.04, 0.80);
#endif
    float cavity = 1.0;
    float glow = 0.0;
    bool authored = false;
    vec3 world = cameraPosition + relativePos;
#if PBR_SUPPORT == 2 || (PBR_SUPPORT == 1 && defined(MC_TEXTURE_FORMAT_LAB_PBR))
    authored = readMaterial(baseUV, relativePos, normal, response, cavity, glow);
#endif
#if defined(NL_ACTOR) && defined(ARMOR_REFLECTION) && defined(MATERIAL_REFLECTION)
    if (armor && kind == METAL && !authored) response.roughness = 0.335;
#endif
#ifdef NL_NETHER_SURFACES
    if (!authored && materialId >= NETHER_ROCK && materialId <= SOUL_RUBY) {
        netherSurface(materialId, texel.rgb, response, glow);
    }
#endif
#if (defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)) && SURFACE_DETAIL > 0
    surfaceRelief(materialId, kind, texel, authored, normal, response, cavity);
#ifdef NL_DISCOVERY_MARKS
    float footprint = max(length(dFdx(relativePos)), length(dFdy(relativePos)));
    if (sourceId >= INFESTED_ROCK && sourceId <= BRUSH_PURPUR && !authored && texel.a > 0.98) {
        discoveryMarks(sourceId, geometric, footprint, base.rgb, normal);
    }
#endif
#if defined(NL_END)
    if (!authored) {
        float attenuation = 1.0 - smoothstep(36.0, 400.0, dot(relativePos, relativePos));
        normal = normalize(mix(geometric, normal, 0.64 * attenuation));
        if (kind == STONE || kind == WOOD || kind == SOIL || kind == SAND || kind == MUD) {
            float sideLight = dot(normal - geometric, vec3(-0.62, 0.28, 0.51));
            cavity = mix(1.0, cavity, 0.85 * attenuation) * (1.0 + 0.49 * sideLight);
        } else {
            cavity = mix(1.0, cavity, 0.60 * attenuation);
        }
    }
#endif
#endif
#ifdef NL_PRINT_RECEIVER
    if (!authored && texel.a > 0.98) bootPrint(sourceId, geometric.y, base.rgb, normal);
#endif
    float lampWeight = 1.0;
#if defined(NL_TERRAIN) && defined(NL_OVERWORLD)
    vec3 lampGradient;
    lampWeight = lampResponse(relativePos, lightLevel.x, geometric, normal, lampGradient);
#endif
#if defined(NL_ENTITY_BODY) && defined(NL_OVERWORLD)
    if (!equipment) {
        float localPower = lightLevel.x * lightLevel.x;
        lampWeight /= 1.0 + 1.60 * localPower * localPower;
    }
#endif
    if (kind == FIXTURE) {
        lampWeight *= 0.24;
        if (glow == 0.0) glow = smoothstep(0.60, 0.93, peak(texel.rgb)) * smoothstep(0.30, 0.55, texel.g);
    }
#if defined(NL_TERRAIN) && defined(NL_TRANSLUCENT) && defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY > 0
    if (materialId == CLEAR_GLASS && base.a < 0.12) {
        float pane = 1.0 - smoothstep(0.0, 0.12, base.a);
        base.rgb = mix(base.rgb, vec3(0.15, 0.205, 0.245), pane);
        base.a = mix(base.a, 0.115, pane);
    }
#endif
    if (base.a < 0.001) discard;
    if (emissive || missingNormal) {
        vec3 energy = emissive ? vec3(1.0) : light;
        if (kind == GLOW) energy *= 1.0 + 1.48 * smoothstep(0.22, 0.92, peak(base.rgb));
        if (kind == LAVA) energy = vec3(2.42, 1.85, 1.27);
#if defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)
        if (emissive && !authored) energy *= mix(1.0, cavity, 0.44);
#endif
        vec3 emission = base.rgb * energy;
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE) && defined(NL_TERRAIN)
        if (kind == LAVA && !authored) emission = moltenSurface(base.rgb, texel.rgb, geometric);
#ifdef NL_NETHER_SURFACES
        if (kind == GLOW && !authored) emission = netherEmission(materialId, base.rgb, emission);
#endif
#endif
        gl_FragData[0] = vec4(emission, base.a);
        gl_FragData[1] = surfaceData(0.0, 0.0, kind == LAVA ? MOLTEN : RADIANT);
        gl_FragData[2] = vec4(0.5, 0.5, 1.0, 1.0);
        return;
    }

    float distanceToEye = max(0.001, length(relativePos));
    vec3 toEye = -relativePos / distanceToEye;
#if defined(NL_END)
    vec3 toLight = vec3(0.0, 1.0, 0.0);
    vec3 toSun = toLight;
#elif defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 toLight = vec3(0.0, -1.0, 0.0);
    vec3 toSun = toLight;
#else
    vec3 toLight = worldDirection(shadowLightPosition);
    vec3 toSun = worldDirection(sunPosition);
#endif
    float exposed = smoothstep(0.957, 0.997, lightLevel.y);
    float openAir = smoothstep(0.38, 0.98, lightLevel.y);
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    openAir = lightLevel.x;
#endif
    float ripple = 0.0;
#ifdef NL_WAKE_RECEIVER
    float wake = 0.0;
#endif
    if (kind == WATER) {
        normal = waveNormal(normal, world, distanceToEye, exposed, ripple);
#ifdef NL_WAKE_RECEIVER
        wake = swimmingWake(normal);
#endif
        if (dot(normal, toEye) < 0.0) normal = -normal;
    }
    float direct;
    float sunlit = 1.0;
    bool blades = materialId == GRASS_BLADES && !authored;
#if !defined(NL_HAND)
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    if (geometric.y > 0.05) {
        vec3 shadowAxis = transpose(mat3(shadowModelView))[2];
        float incidence = max(0.0, dot(geometric, shadowAxis));
        float shadow = visibility(relativePos, geometric, incidence, distanceToEye);
        sunlit = mix(1.0, shadow, smoothstep(0.02, 0.32, incidence));
    }
#else
    vec3 receiver = kind == FOLIAGE && dot(geometric, toLight) < 0.0 ? -geometric : geometric;
#if defined(NL_TERRAIN) && defined(NL_OVERWORLD)
    if (blades) receiver = vec3(0.0, 1.0, 0.0);
#endif
#if !defined(NL_NETHER) && !defined(NL_END)
    if (openAir > 0.0)
#endif
        sunlit = visibility(relativePos, receiver, max(dot(receiver, toLight), 0.0), distanceToEye);
#if defined(NL_END)
    sunlit = mix(1.0, sunlit, smoothstep(0.025, 0.33, receiver.y));
#endif
#endif
#endif
    vec3 lamp = blockLight(lightLevel.x) * lampWeight;
#if defined(NL_ENTITY_BODY) && defined(NL_NATURAL_SKY)
    if (!equipment && !authored) {
        float nightSky = (1.0 - smoothstep(-0.19, 0.11, toSun.y)) * smoothstep(0.52, 1.0, lightLevel.y);
        lamp /= 1.0 + 6.0 * nightSky * lamp.r;
        sunlit *= 1.0 - 0.54 * nightSky;
    }
#endif
    vec3 irradiance = surfaceLight(light, lightLevel, normal, toEye, toLight, toSun.y, sunlit, kind, blades, lamp, direct);
#if defined(NL_TERRAIN)
    float occlusion = 1.0 - clamp(vertexTint.a, 0.0, 1.0);
#if defined(NL_OVERWORLD)
    float skyFill = smoothstep(0.12, 0.87, lightLevel.y) * daylight(toSun.y);
    occlusion *= 1.0 - (kind == FOLIAGE ? 0.42 : 0.23) * skyFill;
#if defined(NL_LANDSCAPE) && !defined(NL_TRANSLUCENT)
    if (kind == SNOW || kind == STONE || kind == WOOD) occlusion = min(1.0, occlusion * (1.0 + 0.48 * skyFill * (1.0 - stormCover()) * smoothstep(0.55, 0.96, lightLevel.y)));
#endif
#endif
    irradiance *= 1.0 - 0.90 * occlusion;
#endif
    vec3 diffuse = base.rgb * irradiance * cavity;
#if defined(NL_NATURAL_SKY) && defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
    if (kind == SNOW && !authored) {
        float glint = smoothstep(0.77, 0.993, dot(reflect(-toEye, normal), toLight));
#if SURFACE_DETAIL == 2
        float facet = smoothstep(0.0005, 0.006, dot(normal - geometric, normal - geometric));
#else
        float facet = 0.0;
#endif
        diffuse += vec3(1.0, 0.95, 0.91) * (direct * daylight(toSun.y) * (0.084 + 0.38 * facet) * glint * glint);
    }
#endif
#ifdef NL_NETHER_SURFACES
    if (materialId == NETHER_CANOPY && !authored) diffuse += base.rgb * (0.046 + 0.19 * lightLevel.x);
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE) && defined(NL_TERRAIN)
    if (materialId == FORTRESS_BRICK && !authored) {
        float dark = 1.0 - smoothstep(0.055, 0.22, peak(base.rgb));
        diffuse *= 1.0 + vec3(0.53, 1.54, 1.06) * dark;
    }
#endif
    bool glazing = false;
#if defined(NL_TRANSLUCENT) && defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY > 0
    glazing = kind == GLASS && !authored;
#endif
#if defined(NL_TERRAIN) && defined(MATERIAL_REFLECTION)
    if (!authored && !glazing && (kind == GLASS || iceSurface(kind))) {
        float grazing = 1.0 - clamp(abs(dot(toEye, normal)), 0.0, 1.0);
        float rim = grazing * grazing;
        if (kind == GLASS) {
            diffuse += irradiance * vec3(0.018, 0.031, 0.042) * rim;
#if defined(NL_TRANSLUCENT)
            base.a = mix(base.a, 1.0, 0.22 * rim);
#endif
        } else {
            float frost = kind == PACKED_ICE ? 0.26 : 0.095;
            float vein = smoothstep(0.62, 0.94, texel.g);
            vec3 interior = vec3(0.19, 0.48, 0.67) * (0.72 + 0.53 * vein);
            diffuse = mix(diffuse, irradiance * interior, frost);
            diffuse += irradiance * vec3(0.046, 0.087, 0.106) * rim;
            response.roughness += (vein - 0.5) * frost * 0.46;
        }
    }
#endif
    float wet = filmAmount() * exposed * response.absorb * smoothstep(-0.5, -0.04, geometric.y);
    float pool = 0.0;
    bool irrigated = false;
#if defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
#ifdef PUDDLES
    bool farmland = sourceId >= DRY_FIELD && sourceId <= WET_FIELD;
    bool collects = kind == STONE || metalSurface(kind) || (kind == SOIL && !farmland) || kind == MUD;
#ifdef NL_FURROWS
    irrigated = farmland && sourceId > DRY_FIELD && !authored && geometric.y > 0.97 && isEyeInWater == 0;
    if (irrigated && distanceToEye < 28.0) {
        pool = furrowPockets(sourceId, texel.rgb, distanceToEye, wet, normal);
    }
#endif
    if (collects && glow < 0.02 && wet > 0.025 && geometric.y > 0.965 && base.a > 0.98 && distanceToEye < 76.0) {
        float lowSpot = clamp((1.0 - peak(vertexTint.rgb) * vertexTint.a) * 1.75 + (1.0 - cavity) * 1.4, 0.0, 1.0);
        float drainage = kind == SOIL ? 0.083 : (kind == MUD ? -0.033 : 0.0);
        pool = puddleCover(world, filmAmount() * exposed, lowSpot, drainage);
        pool *= smoothstep(0.965, 0.995, geometric.y) * (1.0 - smoothstep(50.0, 76.0, distanceToEye));
        if (kind == SOIL) pool *= 0.71;
    }
#endif
#endif
    diffuse *= 1.0 - 0.205 * wet - 0.042 * pool;
#if defined(NL_SOFT_LAMP) && defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
    if (wet > 0.01 && lightLevel.x > 0.32 && !authored) {
        float sheen = smoothstep(0.32, 0.97, lightLevel.x);
        float local = sheen * sheen * (0.036 * wet + 0.078 * pool);
        diffuse += vec3(1.0, 0.50, 0.16) * local * (1.0 - daylight(toSun.y));
    }
#endif
    bool allowReflection = kind == WATER ? WATER_REFLECTION > 0 : REFLECTION_QUALITY > 0;
#if defined(NL_ENTITY_BODY)
    allowReflection = allowReflection && (equipment || authored);
#endif
#ifndef ARMOR_REFLECTION
    allowReflection = allowReflection && !armor;
#endif
    float strength = 0.0;
    float rough = response.roughness;
#if defined(NL_TERRAIN)
    if (kind == FOLIAGE) wet = 0.0;
#ifndef WALL_REFLECTION
    wet *= smoothstep(0.25, 0.80, geometric.y);
#endif
    if (wet > 0.01 && (allowReflection || pool > 0.02)) {
        float runoff;
        if (!authored && !irrigated) normal = normalize(mix(normal, geometric, 0.52 * wet));
        normal = waterFilmNormal(normal, world, wet, pool, distanceToEye, irrigated, exposed, runoff, ripple);
        float glancing = 1.0 - abs(dot(toEye, normal));
        diffuse += linearColor(fogColor) * runoff * (0.018 + 0.119 * glancing * glancing);
        wet *= mix(0.58 + 0.42 * runoff, 1.0, smoothstep(0.0, 0.48, abs(geometric.y)));
    }
    if (pool > 0.001 && !irrigated) {
        float rim = smoothstep(0.04, 0.23, pool) * (1.0 - smoothstep(0.23, 0.53, pool));
        vec3 waterLight = mix(vec3(0.023, 0.046, 0.082), vec3(0.185, 0.295, 0.39), daylight(toSun.y));
        diffuse = mix(diffuse, waterLight, pool * 0.21);
        diffuse *= 1.0 - rim * 0.145;
    }
#endif
#if defined(NL_TRANSLUCENT) && defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY > 0
    if (glazing) {
        shadeGlass(materialId, texel, irradiance, toEye, distanceToEye, wet, normal, diffuse, base.a, rough, strength);
    }
#endif
    if (!glazing && allowReflection && response.strength > 0.0) {
        rough = coatedRoughness(response, wet, pool);
#ifdef NL_FURROWS
        if (irrigated) {
            diffuse = furrowLight(diffuse, normal, toEye, toLight, openAir, direct, pool, strength);
        } else
#endif
#if defined(NL_OVERWORLD) && WATER_QUALITY > 0
        if (kind == WATER && isEyeInWater == 0) {
            vec3 reflected = reflect(-toEye, normal);
            float glint = pow(max(0.0, dot(reflected, toLight)), 480.0);
            vec3 tint = mix(vec3(0.24, 0.44, 0.85), sunTint(toSun.y), daylight(toSun.y));
            diffuse += tint * (glint * direct * 6.0);
        } else
#endif
        {
            diffuse = reflectSurface(diffuse, base.rgb, response, normal, toEye, toLight, toSun, openAir, direct, wet, pool, rough, strength);
#if defined(NL_TERRAIN) && defined(MATERIAL_REFLECTION) && (defined(NL_END) || defined(NL_OVERWORLD))
            if (!authored && (kind == STONE || metalSurface(kind) || iceSurface(kind) || kind == CRYSTAL)) {
                float gloss = facetGloss(normal, toEye, toLight, rough, response.strength);
                diffuse += irradiance * gloss * mix(vec3(1.0), base.rgb, response.tint) * (1.0 - 0.55 * pool);
            }
#endif
        }
        if (kind == WATER) {
            float edge = 1.0 - max(0.0, dot(normal, toEye));
            strength = 0.085 + 0.62 * edge * edge * edge;
        }
    }
    if (abs(ripple) > 0.0001) {
        diffuse = rainHighlight(diffuse, ripple, toSun.y, lightLevel.x);
        strength *= 1.0 - 0.33 * min(1.0, abs(ripple));
    }
    int category = GROUND;
    if (wet > 0.045) category = RAIN_FILM;
    if (kind == GLASS || kind == CRYSTAL || iceSurface(kind)) category = CLEAR_SOLID;
    if (glazing) category = materialId == GLASS ? glassTag(base.rgb) : GLAZING;
    if (metalSurface(kind) || response.baseReflectance > 0.45) category = ALLOY;
    if (pool > 0.04) category = BASIN;
    if (kind == WATER) category = LIQUID;
#if defined(NL_ACTOR)
    category = armor ? PLATE : ACTOR;
#endif
#if defined(NL_ENTITY_BODY)
    if (!equipment && !authored) {
        float brightest = peak(diffuse);
        float excess = max(0.0, brightest - 0.67);
        float bounded = min(brightest, 0.67) + 0.33 * excess / (0.33 + excess);
        diffuse *= bounded / max(brightest, 0.000001);
        float overlay = (1.0 - smoothstep(0.80, 1.0, vertexTint.a)) * smoothstep(0.86, 1.0, min(lightLevel.x, lightLevel.y));
        diffuse = mix(diffuse, base.rgb, overlay);
    }
#endif
#if defined(NL_HAND)
    category = FIRST_PERSON;
#endif
#if defined(NL_TRANSLUCENT) && WATER_QUALITY > 0
    if (kind == WATER) base.a = clamp(base.a * 0.34, 0.13, 0.32);
#endif
#ifdef NL_WAKE_RECEIVER
    if (wake != 0.0) {
        float crest = max(0.0, wake);
        float light = 0.028 + lightLevel.y * (0.11 + 0.84 * daylight(toSun.y)) + 0.34 * lightLevel.x;
        diffuse = diffuse * (1.0 + 0.52 * min(wake, 0.0)) + vec3(0.34, 0.67, 0.79) * (crest * light);
        base.a += 0.085 * crest;
    }
#endif
    if (glow > 0.85) category = RADIANT;
#if defined(NL_NETHER_SURFACES) && REFLECTION_QUALITY == 1
    if (materialId >= NETHER_ROCK && materialId <= SOUL_RUBY && materialId != NETHER_ALLOY && !authored) strength = 0.0;
#endif
    if (rough > 0.56 || category == FIRST_PERSON || category == RADIANT) strength = 0.0;
    float surfaceValue = strength;
#if defined(NL_OVERWORLD) && defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
    bool turf = materialId == TURF && geometric.y > 0.95;
    if ((turf || blades) && !authored && category == GROUND && strength == 0.0 && vertexTint.g > vertexTint.b + 0.045) {
        category = MEADOW;
        surfaceValue = clamp(0.5 + vertexTint.r - vertexTint.g, 0.0, 1.0);
    }
#endif
    vec3 radiance = kind == FIXTURE ? mix(diffuse, base.rgb * 2.68, glow) : diffuse + base.rgb * glow * 1.5;
#ifdef NL_ORE_GLOW
    if (!authored && texel.a > 0.98) radiance = mineralLight(sourceId, texel.rgb, base.rgb, irradiance, radiance);
#endif
    gl_FragData[0] = vec4(radiance, base.a);
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    gl_FragData[1] = surfaceData(lightLevel.x, surfaceValue, category);
#else
    gl_FragData[1] = surfaceData(lightLevel.y, surfaceValue, category);
#endif
#if defined(NL_END) || (defined(NL_NETHER) && defined(NETHER_ATMOSPHERE))
    if (strength == 0.0 && kind != WATER) normal = geometric;
#endif
    gl_FragData[2] = vec4(packNormal(normal), rough, 1.0);
#if defined(NL_LAMP_FIELD) && defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
    if (lightLevel.x > 0.06 && (category == GROUND || category == MEADOW || category == RAIN_FILM || category == BASIN) && kind != FIXTURE && glow < 0.02 && !authored) {
        gl_FragData[1].a = (8.0 + lightLevel.x * 240.0) / 255.0;
        gl_FragData[2].a = lampPlane(geometric, lampGradient, lamp.r, irradiance.r);
    }
#endif
}

void main() {
    shadeSurface();
}
