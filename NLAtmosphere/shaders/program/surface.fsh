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

void shadeSurface() {
    vec4 texel = texture(gtexture, baseUV);
    vec4 base = vec4(linearColor(texel.rgb) * linearColor(vertexTint.rgb), texel.a * vertexTint.a);
    vec3 light = lightAt(lightmap, lightUV);
#if defined(NL_TERRAIN)
    int materialId = blockKind;
#else
    int materialId = currentRenderedItemId;
    if (materialId == 65535) materialId = 0;
    if (materialId <= 0 && blockEntityId >= METAL && blockEntityId <= LAVA) materialId = blockEntityId;
    base.rgb = mix(base.rgb, linearColor(entityColor.rgb), entityColor.a);
#endif
    int kind = identifyMaterial(materialId, texel * vertexTint);
    bool armor = materialId >= 201 && materialId <= 204;
    bool emissive = kind == GLOW || kind == LAVA;
#if !defined(NL_TERRAIN)
    emissive = emissive || (materialId <= 0 && lightLevel.x > 0.99 && lightLevel.y > 0.99);
#endif
    bool missingNormal = dot(worldNormal, worldNormal) < 0.0001;
    vec3 geometric = missingNormal ? vec3(0.0, 1.0, 0.0) : normalize(worldNormal);
    vec3 normal = geometric;
    Response response = materialResponse(kind);
    float cavity = 1.0;
    float glow = 0.0;
#if PBR_SUPPORT == 2 || (PBR_SUPPORT == 1 && defined(MC_TEXTURE_FORMAT_LAB_PBR))
    readMaterial(baseUV, relativePos, normal, response, cavity, glow);
#endif
    if (base.a < 0.001) discard;
    if (emissive || missingNormal) {
        vec3 energy = emissive ? vec3(1.0) : light;
        if (kind == GLOW) energy *= 1.0 + 1.48 * smoothstep(0.22, 0.92, peak(base.rgb));
        if (kind == LAVA) energy = vec3(2.42, 1.85, 1.27);
        gl_FragData[0] = vec4(base.rgb * energy, base.a);
        gl_FragData[1] = surfaceData(0.0, 0.0, kind == LAVA ? MOLTEN : RADIANT);
        gl_FragData[2] = vec4(0.5, 0.5, 1.0, 1.0);
        return;
    }

    float distanceToEye = max(0.001, length(relativePos));
    vec3 toEye = -relativePos / distanceToEye;
    vec3 toLight = worldDirection(shadowLightPosition);
    vec3 toSun = worldDirection(sunPosition);
    float exposed = smoothstep(0.957, 0.997, lightLevel.y);
    float openAir = smoothstep(0.38, 0.98, lightLevel.y);
    vec3 world = cameraPosition + relativePos;
    if (kind == WATER) {
        normal = waveNormal(normal, world, distanceToEye, exposed);
        if (dot(normal, toEye) < 0.0) normal = -normal;
    }
    float direct;
    float sunlit = 1.0;
#if !defined(NL_HAND)
    vec3 receiver = kind == FOLIAGE && dot(geometric, toLight) < 0.0 ? -geometric : geometric;
#if !defined(NL_NETHER) && !defined(NL_END)
    if (openAir > 0.0)
#endif
        sunlit = visibility(relativePos, receiver, max(dot(receiver, toLight), 0.0), distanceToEye);
#endif
    vec3 irradiance = surfaceLight(light, lightLevel, normal, toEye, toLight, toSun.y, sunlit, kind == FOLIAGE, direct);
    vec3 diffuse = base.rgb * irradiance * cavity;
    float wet = filmAmount() * exposed * response.absorb * smoothstep(-0.5, -0.04, geometric.y);
    float pool = 0.0;
#if defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
#ifdef PUDDLES
    bool collects = kind == STONE || kind == METAL || kind == SOIL;
    if (collects && glow < 0.02 && wet > 0.025 && geometric.y > 0.965 && base.a > 0.98 && distanceToEye < 76.0) {
        float lowSpot = clamp((1.0 - peak(vertexTint.rgb)) * 2.2, 0.0, 1.0);
        pool = puddleCover(world, filmAmount() * exposed, lowSpot);
        pool *= smoothstep(0.965, 0.995, geometric.y) * (1.0 - smoothstep(50.0, 76.0, distanceToEye));
        if (kind == SOIL) pool *= 0.32;
    }
#endif
#endif
    diffuse *= 1.0 - 0.205 * wet - 0.042 * pool;
    bool allowReflection = kind == WATER ? WATER_REFLECTION > 0 : REFLECTION_QUALITY > 0;
#ifndef ARMOR_REFLECTION
    allowReflection = allowReflection && !armor;
#endif
    float strength = 0.0;
    float rough = response.roughness;
    if (allowReflection && response.strength > 0.0) {
#if defined(NL_TERRAIN)
#ifndef WALL_REFLECTION
        wet *= smoothstep(0.25, 0.80, geometric.y);
#endif
        if (wet > 0.01) {
            float runoff;
            normal = waterFilmNormal(normal, world, wet, pool, distanceToEye, runoff);
            float glancing = 1.0 - abs(dot(toEye, normal));
            diffuse += linearColor(fogColor) * runoff * (0.018 + 0.119 * glancing * glancing);
            wet *= mix(0.58 + 0.42 * runoff, 1.0, smoothstep(0.0, 0.48, abs(geometric.y)));
        }
#endif
        rough = coatedRoughness(response, wet, pool);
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
        }
        if (kind == WATER) {
            float edge = 1.0 - max(0.0, dot(normal, toEye));
            strength = 0.085 + 0.62 * edge * edge * edge;
        }
    }
    int category = GROUND;
    if (wet > 0.045) category = RAIN_FILM;
    if (pool > 0.04) category = BASIN;
    if (kind == GLASS || kind == CRYSTAL) category = CLEAR_SOLID;
    if (kind == METAL || response.baseReflectance > 0.45) category = ALLOY;
    if (kind == WATER) category = LIQUID;
#if defined(NL_ACTOR)
    category = armor ? PLATE : ACTOR;
#endif
#if defined(NL_HAND)
    category = FIRST_PERSON;
#endif
#if defined(NL_TRANSLUCENT) && WATER_QUALITY > 0
    if (kind == WATER) base.a = clamp(base.a * 0.34, 0.13, 0.32);
#endif
    if (glow > 0.85) category = RADIANT;
    if (rough > 0.56 || category == FIRST_PERSON || category == RADIANT) strength = 0.0;
    gl_FragData[0] = vec4(diffuse + base.rgb * glow * 1.5, base.a);
    gl_FragData[1] = surfaceData(lightLevel.y, strength, category);
    gl_FragData[2] = vec4(packNormal(normal), rough, 1.0);
}

void main() {
    shadeSurface();
}
