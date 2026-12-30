/* DRAWBUFFERS:01 */
#include "/lib/settings.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/shadow.glsl"
#include "/lib/material.glsl"
#include "/lib/rain.glsl"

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
    if (base.a < 0.001) discard;
#if defined(NL_TERRAIN)
    int materialId = blockKind;
#else
    int materialId = currentRenderedItemId;
    if (materialId == 65535) materialId = 0;
    if (materialId <= 0 && blockEntityId >= METAL && blockEntityId <= SAND) materialId = blockEntityId;
    base.rgb = mix(base.rgb, linearColor(entityColor.rgb), entityColor.a);
#endif
    int kind = identifyMaterial(materialId, texel * vertexTint);
    bool armor = materialId >= 201 && materialId <= 204;
    bool emissive = kind == GLOW;
#if !defined(NL_TERRAIN)
    emissive = emissive || (materialId <= 0 && lightLevel.x > 0.99 && lightLevel.y > 0.99);
#endif
    if (emissive || dot(worldNormal, worldNormal) < 0.0001) {
        gl_FragData[0] = vec4(base.rgb * (emissive ? vec3(1.0) : light), base.a);
        gl_FragData[1] = vec4(0.0, 0.0, 0.0, base.a);
        return;
    }

    vec3 normal = normalize(worldNormal);
    float distanceToEye = max(0.001, length(relativePos));
    vec3 toEye = -relativePos / distanceToEye;
    vec3 toLight = worldDirection(shadowLightPosition);
    vec3 toSun = worldDirection(sunPosition);
    float sky = lightLevel.y;
    float exposed = smoothstep(0.957, 0.997, sky);
    float openAir = smoothstep(0.38, 0.98, sky);
    float incidence = max(dot(normal, toLight), 0.0);
    float sunlit = 1.0;
#if !defined(NL_HAND)
    if (openAir > 0.0) sunlit = visibility(relativePos, normal, incidence, distanceToEye);
#endif
    float sunPower = mix(0.47, 1.0, daylight(toSun.y)) * (1.0 - 0.63 * stormCover());
    float direct = sunlit * incidence * openAir * sunPower;
    float indirect = 0.74 + 0.26 * clamp(0.5 + 0.5 * normal.y, 0.0, 1.0);
    float localLight = lightLevel.x * lightLevel.x;
    float shading = indirect + (0.65 * direct - 0.415 * openAir * sunPower) * (1.0 - 0.75 * localLight);
    vec3 diffuse = base.rgb * light * shading;
    diffuse += base.rgb * (0.065 * lightning() * openAir);
    Response response = materialResponse(kind);
    float wet = filmAmount() * exposed * response.absorb * smoothstep(-0.5, -0.04, normal.y);
    float pool = 0.0;
    vec3 world = cameraPosition + relativePos;
#if defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
#ifdef PUDDLES
    bool collects = kind == STONE || kind == METAL || kind == SOIL;
    if (collects && wet > 0.025 && normal.y > 0.965 && base.a > 0.98 && distanceToEye < 76.0) {
        float lowSpot = clamp((1.0 - peak(vertexTint.rgb)) * 2.2, 0.0, 1.0);
        pool = puddleCover(world, filmAmount() * exposed, lowSpot);
        pool *= smoothstep(0.965, 0.995, normal.y) * (1.0 - smoothstep(50.0, 76.0, distanceToEye));
        if (kind == SOIL) pool *= 0.32;
    }
#endif
#endif
    diffuse *= 1.0 - 0.21 * wet - 0.035 * pool;
    bool allowReflection = true;
#ifndef ARMOR_REFLECTION
    allowReflection = !armor;
#endif
#if REFLECTION_QUALITY > 0
    if (allowReflection && response.strength > 0.0) {
#if defined(NL_TERRAIN)
#ifndef WALL_REFLECTION
        wet *= smoothstep(0.25, 0.80, normal.y);
#endif
        if (wet > 0.01) {
            float runoff;
            normal = waterFilmNormal(normal, world, wet, pool, distanceToEye, runoff);
            diffuse += mix(linearColor(fogColor), linearColor(skyColor), 0.32) * runoff * (0.052 + 0.073 * (1.0 - abs(dot(toEye, normal))));
        }
#endif
        diffuse = reflectSurface(diffuse, base.rgb, response, normal, toEye, toLight, toSun, openAir, direct, wet, pool);
    }
#endif
    float fogWeight = 1.0;
#if defined(NL_HAND)
    fogWeight = 0.0;
#endif
    gl_FragData[0] = vec4(diffuse, base.a);
    gl_FragData[1] = vec4(exposed, max(0.0, normal.y), fogWeight, base.a);
}

void main() {
    shadeSurface();
}
