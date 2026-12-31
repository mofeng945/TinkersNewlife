#include "/lib/settings.glsl"
#if ANTIALIASING == 2
/* DRAWBUFFERS:6 */
/*
const int colortex6Format = RGBA16F;
*/
const bool colortex6Clear = false;
#else
/* DRAWBUFFERS:0 */
#endif
/*
const int colortex0Format = RGBA16F;
const int colortex1Format = RGBA8;
const int colortex2Format = RGBA8;
*/
const vec4 colortex1ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex2ClearColor = vec4(0.5, 0.5, 1.0, 1.0);

#include "/lib/atmosphere.glsl"
#include "/lib/screen.glsl"
#include "/lib/rain.glsl"
#if defined(NL_MINING)
#define NL_SKY_RESOLVE 1
#include "/lib/firmament.glsl"
#endif
#include "/lib/water.glsl"
#include "/lib/camera.glsl"
#ifdef NL_CLOUD_BANKS
#include "/lib/mountain_clouds.glsl"
#endif

uniform sampler2D colortex3;
uniform sampler2D colortex4;
uniform sampler2D colortex5;
uniform float fogStart;
uniform float fogEnd;
#if defined(NL_NATURAL_SKY) && AERIAL_PERSPECTIVE > 0
flat in vec4 aerialSun;
flat in vec4 aerialHorizon;
flat in vec3 aerialLight;
#endif
#if defined(NL_NETHER) && defined(LAVA_HEAT_HAZE)
uniform sampler2D noisetex;
#endif

vec3 localEffects(vec4 sampleData) {
#ifdef NL_LAMP_FIELD
    sampleData.r = (sampleData.r - 96.0 / 255.0) / 0.65;
#endif
#if defined(NL_OVERWORLD)
    sampleData.b = (sampleData.b - 128.0 / 255.0) * 0.25;
#endif
    return sampleData.rgb;
}

vec3 softenLight(float depth, vec4 center) {
    float encoded = edgeDepth(depth);
    float agreement = 1.0 - smoothstep(0.009, 0.045, abs(center.a - encoded));
#if SSAO > 0 || LIGHT_SHAFTS > 0
    if (agreement < 0.99) {
        ivec2 size = textureSize(colortex4, 0);
        ivec2 first = ivec2(floor(screenUV * vec2(size) - 0.5));
        vec3 sum = vec3(0.0);
        float total = 0.0;
        for (int sampleIndex = 0; sampleIndex < 4; ++sampleIndex) {
            ivec2 offset = ivec2(sampleIndex & 1, sampleIndex >> 1);
            vec4 tap = texelFetch(colortex4, clamp(first + offset, ivec2(0), size - 1), 0);
            float weight = 1.0 - smoothstep(0.008, 0.038, abs(tap.a - encoded));
            sum += localEffects(tap) * weight;
            total += weight;
        }
        return mix(sum / max(total, 0.01), localEffects(center), agreement);
    }
#endif
#if defined(NL_OVERWORLD) && defined(SHADOWS) && LIGHT_SHAFTS > 0
    if (center.g > 0.0) {
        vec2 offset = pixelSize() * vec2(1.83, 0.93);
        float sum = center.g;
        float total = 1.0;
        for (int index = 0; index < 4; ++index) {
            vec4 tap = textureLod(colortex4, screenUV + offset, 0.0);
            float weight = 1.0 - smoothstep(0.004, 0.023, abs(tap.a - encoded));
            sum += tap.g * weight;
            total += weight;
            offset = vec2(-offset.y, offset.x);
        }
        center.g = sum / total;
    }
#endif
    return localEffects(center) * agreement;
}

vec4 reflectionAt(float depth, int category, float sourceDepth) {
    vec4 reflected = textureLod(colortex3, screenUV, 0.0);
    if (reflected.a < 0.002) return vec4(0.0);
    float match = 1.0 - smoothstep(0.008, 0.041, abs(sourceDepth - edgeDepth(depth)));
#if WATER_REFLECTION >= 2
    if (category == LIQUID && reflected.a < 0.995) {
        vec2 across = vec2(pixelSize().x * 1.6, 0.0);
        vec4 sides = textureLod(colortex3, screenUV - across, 0.0) + textureLod(colortex3, screenUV + across, 0.0);
        reflected = 0.60 * reflected + 0.20 * sides;
    }
#endif
    return reflected * match;
}

vec3 mergeReflection(vec3 scene, vec4 reflected, float weight, int category) {
    if (reflected.a < 0.002) return scene;
    vec3 tint = vec3(1.0);
    if (category == ALLOY || category == PLATE || category == CLEAR_SOLID || category == ACTOR) {
        tint = mix(tint, scene / max(0.022, max(scene.r, max(scene.g, scene.b))), 0.55);
    }
    float factor = min(0.78, weight * 1.24);
    if (category == PLATE) {
        vec3 difference = reflected.rgb * tint - scene * reflected.a;
        vec3 change = abs(difference);
        float limit = (0.14 + 0.68 * max(scene.r, max(scene.g, scene.b))) * reflected.a;
        float response = limit / (limit + max(change.r, max(change.g, change.b)));
        return scene + difference * (0.74 * factor * response * smoothstep(0.02, 0.54, reflected.a));
    }
    if (category == GLAZING) factor = weight;
    if (category == RAIN_FILM) factor *= 0.74;
    if (category == LIQUID) factor = min(0.87, weight * 1.49);
    return scene * (1.0 - factor * reflected.a) + reflected.rgb * tint * factor;
}

#if defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY >= 2
vec3 refractGlass(vec3 scene, vec3 view, float tag) {
    vec3 geometry = textureLod(colortex2, screenUV, 0.0).rgb;
    float depth = -view.z;
    if (geometry.b > 0.14 || depth < 0.16 || depth > 28.0 || isEyeInWater != 0) return scene;
    vec3 normal = inView(unpackNormal(geometry.rg));
    vec3 bent = refract(normalize(view), normal, 0.665);
    vec2 shift = projectView(view + 0.115 * bent) - screenUV;
    float pixels = length(shift / pixelSize());
    shift *= min(1.0, 5.0 / max(pixels, 0.001));
    vec2 target = screenUV + shift;
    if (frameMargin(target) < 0.002 || abs(metadata(target).b - tag) > 0.001) return scene;
    vec3 other = textureLod(colortex2, target, 0.0).rgb;
    if (other.b > 0.14 || dot(normal, inView(unpackNormal(other.rg))) < 0.97) return scene;
    float front = eyeDepth(textureLod(depthtex0, target, 0.0).r);
    float back = eyeDepth(textureLod(depthtex1, target, 0.0).r);
    float cover = smoothstep(0.02, 0.36, back - front) * (1.0 - smoothstep(0.05, 0.19, abs(depth - front)));
    cover *= (1.0 - smoothstep(0.10, 0.14, max(geometry.b, other.b))) * (1.0 - smoothstep(15.0, 28.0, depth));
    return mix(scene, textureLod(colortex0, target, 0.0).rgb, 0.86 * cover);
}
#endif

vec3 heatShimmer(vec3 scene, float heat, float depth, int category) {
#if defined(NL_NETHER)
#ifdef LAVA_HEAT_HAZE
    if (heat > 0.012 && depth < 26.0 && (category == GROUND || category == MOLTEN || category == ALLOY) && isEyeInWater == 0) {
        vec2 flow = screenUV * vec2(64.0, 29.0) / vec2(textureSize(noisetex, 0));
        flow.y -= frameTimeCounter * (25.0 / 3600.0);
        vec2 noise = textureLod(noisetex, flow, 0.0).rg - 0.5;
        vec2 offset = noise * vec2(3.0, 1.65) * (heat * HEAT_STRENGTH) * pixelSize();
        vec2 shifted = screenUV + offset;
        float otherDepth = eyeDepth(textureLod(depthtex0, shifted, 0.0).r);
        if (frameMargin(shifted) > 0.0 && abs(otherDepth - depth) < 0.2 + depth * 0.035 && surfaceType(metadata(shifted)) == category) {
            scene = mix(scene, textureLod(colortex0, shifted, 0.0).rgb, heat);
        }
    }
#endif
#endif
    return scene;
}

#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
flat in vec3 hazeVault;
flat in vec3 hazeFloor;
flat in vec3 hazeBank;

vec3 netherMist(vec3 relativePos, out float low) {
    float altitude = cameraPosition.y + 0.62 * relativePos.y;
    low = 1.0 - smoothstep(29.0, 65.0, altitude);
    float bank = 1.0 - smoothstep(0.0, 12.0, abs(cameraPosition.y + relativePos.y - 32.0));
    return mix(hazeVault, hazeFloor, low) + hazeBank * bank;
}
#endif

vec3 airPerspective(vec3 scene, vec3 relativePos, float skylight, int category, float caustic) {
    float distanceToEye = max(0.001, length(relativePos));
    vec3 direction = relativePos / distanceToEye;
    vec3 fog = linearColor(fogColor);
    bool validFog = fogEnd > 0.01 && fogEnd < far * 1.5 && fogStart < fogEnd;
    float endDistance = validFog ? fogEnd : far;
    float startDistance = validFog ? fogStart : 0.74 * endDistance;
    float edgeDistance = distanceToEye;
#if defined(NL_OVERWORLD)
    float distantEdge = smoothstep(0.65, 0.88, endDistance / max(far, 1.0)) * smoothstep(40.0, 72.0, endDistance);
    if (isEyeInWater == 0) {
        edgeDistance = mix(distanceToEye, length(relativePos.xz), distantEdge);
        startDistance = mix(startDistance, max(startDistance, 0.85 * endDistance), distantEdge);
    }
#endif
    float edgeFog = smoothstep(startDistance, endDistance, edgeDistance);
    if (category == FIRST_PERSON) return scene;
    if (isEyeInWater > 1) return mix(scene, fog, edgeFog);
#if UNDERWATER_FOG > 0
    if (nlSubmersion > 0.001) {
        vec3 submerged = underwater(scene, direction, distanceToEye, caustic, category);
        scene = mix(scene, submerged, nlSubmersion);
        if (isEyeInWater == 1) return scene;
    }
#else
    if (isEyeInWater == 1) return mix(scene, fog, edgeFog);
#endif
    if (category == SKY_OR_FX || category == RADIANT) return scene;
#if defined(NL_NETHER)
#ifdef NETHER_ATMOSPHERE
    float low;
    fog = netherMist(relativePos, low);
    float path = max(0.0, distanceToEye - 8.0);
    float climate = 1.0 + NETHER_BIOME_TINT * (0.28 * nlValley * low + 0.13 * nlCrimson + 0.10 * nlDeltas);
    float density = 1.0 - exp2(-path * (0.009 + 0.005 * low) * NETHER_DENSITY * climate);
    density *= mix(0.26, 1.0, smoothstep(5.0, 52.0, path));
    if (category == MOLTEN) density *= 0.62;
    scene = mix(scene, fog, density);
#endif
#elif defined(NL_END)
#ifdef END_SKY
    fog = mix(fog, vec3(0.027, 0.013, 0.056), 0.81);
    scene = mix(scene, fog, 0.33 * smoothstep(14.0, 138.0, distanceToEye));
#endif
#elif defined(NL_OVERWORLD)
    float eyeSky = smoothstep(60.0, 218.0, float(eyeBrightnessSmooth.y));
#if defined(NL_NATURAL_SKY) && AERIAL_PERSPECTIVE > 0
    if (aerialSun.w > 0.0 && eyeSky > 0.10 && skylight > 0.035 && distanceToEye > 14.0 && isEyeInWater == 0 && category != MOLTEN) {
        float path = distanceToEye - 14.0;
        float openPath = smoothstep(0.10, 0.96, eyeSky) * smoothstep(0.035, 0.62, skylight) * (1.0 - nlSubmersion);
        float valley = 1.0 - smoothstep(64.0, 178.0, cameraPosition.y + relativePos.y * 0.52);
        float depth = min(path, 285.0) * smoothstep(0.0, 34.0, path) * aerialSun.w * openPath;
        depth *= (0.76 + 0.38 * valley) * (1.0 - smoothstep(0.10, 0.74, abs(direction.y)));
        float facing = clamp(dot(direction, aerialSun.xyz), 0.0, 1.0);
        float lobe = facing * facing / (1.0 + 9.0 * (1.0 - facing));
        float amount = depth / (1.0 + depth);
        vec3 scatter = aerialHorizon.rgb + aerialLight * (lobe * (1.0 + 0.57 * aerialHorizon.a));
        scene = mix(scene, scatter, amount);
    }
#endif
    float veil = 0.0;
#ifdef RAIN_FOG
    float storm = rainArea() * rainStrength * (0.78 + 0.22 * nlWetness) * smoothstep(0.32, 1.0, eyeSky);
    if (storm > 0.001 && skylight > 0.10 && distanceToEye > 9.0) {
        float lowAir = 1.0 - smoothstep(58.0, 153.0, cameraPosition.y + relativePos.y * 0.64);
        float rainPath = distanceToEye - 9.0;
        float openPath = smoothstep(0.0, 21.0, rainPath);
        float ground = exp2(-0.48 * abs(relativePos.y + 1.48));
        float banks = 0.5 + 0.5 * sin(dot(relativePos.xz + cameraPosition.xz, vec2(0.165, 0.218)) + frameTimeCounter * 0.091);
        float drizzle = rainPath * (0.00255 + 0.00145 * lowAir);
        float opticalDepth = storm * openPath * (drizzle + ground * (0.014 + 0.023 * banks));
        veil = smoothstep(0.10, 0.84, skylight) * (1.0 - exp2(-opticalDepth));
    }
#endif
    if (veil > 0.0001 || edgeFog > 0.0) {
        vec3 horizonSky = airColor(direction, worldDirection(sunPosition));
#ifdef RAIN_FOG
        vec3 mist = mix(fog, horizonSky, 0.68);
        const vec3 luma = vec3(0.2126, 0.7152, 0.0722);
        float mistLight = dot(mist, luma);
        float horizon = smoothstep(0.48, 0.96, edgeDistance / endDistance);
        float scattered = 0.021 + 1.15 * dot(scene, luma) + 0.064 * smoothstep(32.0, 112.0, distanceToEye);
        float gain = min(1.0, scattered / max(0.001, mistLight));
        vec3 closeMist = mix(vec3(mistLight), mist, 0.47) * gain;
        scene = mix(scene, mix(closeMist, mist, horizon), veil);
#endif
#if defined(NL_MINING)
        fog = mix(fog, horizonSky, distantEdge);
#else
        fog = mix(fog, horizonSky, eyeSky * distantEdge);
#endif
    }
#elif MODDED_SKY == 1
    if (edgeFog > 0.0 && isEyeInWater == 0) {
        float distantEdge = smoothstep(0.65, 0.88, endDistance / max(far, 1.0)) * smoothstep(40.0, 72.0, endDistance);
        fog = mix(fog, airColor(direction, worldDirection(sunPosition)), distantEdge);
    }
#endif
    return mix(scene, fog, edgeFog);
}

vec3 bloomAt(vec2 uv) {
    vec3 light = textureLod(colortex5, uv, 0.0).rgb;
    return light * light;
}

vec3 bloom(int category, vec3 relativePos) {
    vec3 radiance = vec3(0.0);
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE) && (BLOOM > 0 || NETHER_PARTICLES > 0)
    vec4 center = textureLod(colortex5, screenUV, 0.0);
#if NETHER_PARTICLES > 0
    if (center.a > 0.002 && isEyeInWater == 0) {
        float rangeSq = dot(relativePos, relativePos);
        if (category == MOLTEN && rangeSq > 20.25 && rangeSq < 676.0) {
            radiance = vec3(1.80, 0.93, 0.22) * center.a;
        } else if ((category == GROUND || category == ALLOY) && rangeSq > 49.0) {
            vec3 spores = vec3(0.35, 0.034, 0.047) * nlCrimson + vec3(0.019, 0.31, 0.244) * nlWarped;
            vec3 ash = vec3(0.13, 0.109, 0.124) * nlDeltas + vec3(0.053, 0.21, 0.38) * nlValley;
            radiance = (spores + ash) * center.a;
        }
    }
#endif
#endif
#if BLOOM > 0
    vec2 radius = pixelSize() * clamp(0.00094 / pixelSize().y, 0.90, 1.35);
#ifdef NL_NATURAL_SKY
    if (category == GROUND || category == SKY_OR_FX) {
        radius *= 1.0 + 0.46 * smoothstep(94.0, 235.0, float(eyeBrightnessSmooth.y)) * daylight(worldDirection(sunPosition).y) * (1.0 - nlSubmersion);
    }
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    radius *= 1.32;
#endif
    vec2 axis = radius * vec2(1.36, 0.56);
    vec2 perpendicular = radius * vec2(-0.56, 1.36);
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 blur = center.rgb * center.rgb + bloomAt(screenUV + axis);
    blur += bloomAt(screenUV - 0.5 * axis + 0.866 * perpendicular);
    blur += bloomAt(screenUV - 0.5 * axis - 0.866 * perpendicular);
#else
    vec3 blur = bloomAt(screenUV + axis) + bloomAt(screenUV - axis);
    blur += bloomAt(screenUV + perpendicular) + bloomAt(screenUV - perpendicular);
#endif
#if BLOOM == 2
    blur *= 0.78;
    axis = radius * vec2(3.46, -1.43);
    perpendicular = radius * vec2(1.43, 3.46);
    blur += 0.22 * (bloomAt(screenUV + axis) + bloomAt(screenUV - axis) + bloomAt(screenUV + perpendicular) + bloomAt(screenUV - perpendicular));
#endif
    radiance += blur * 0.086;
#endif
    return radiance;
}

void main() {
    vec3 scene = textureLod(colortex0, screenUV, 0.0).rgb;
    vec4 record = surfaceRecord(screenUV);
    vec3 surface = record.rgb;
    int category = surfaceType(surface);
    float depth = textureLod(depthtex0, screenUV, 0.0).r;
    vec3 view = viewAt(screenUV, depth);
    vec3 relativePos = (gbufferModelViewInverse * vec4(view, 1.0)).xyz;
#if defined(NL_MINING) || (MODDED_SKY == 1 && !defined(NL_OVERWORLD) && !defined(NL_END) && !defined(NL_NETHER))
    if (depth >= 1.0 && category == SKY_OR_FX && isEyeInWater == 0) {
        vec3 tolerance = vec3(0.001);
        if (all(lessThan(abs(scene - fogColor), tolerance)) || all(lessThan(abs(scene - linearColor(fogColor)), tolerance))) {
            vec3 direction = worldDirection(view);
            vec3 sun = worldDirection(sunPosition);
            scene = airColor(direction, sun);
#if defined(NL_MINING)
            scene = overworldSky(scene, direction, sun);
#endif
        }
    }
#endif
    vec4 fieldSample = vec4(0.0);
#if SSAO == 0 && !defined(NL_LAMP_FIELD) && !defined(NL_CLOUD_BANKS) && !(defined(NL_OVERWORLD) && defined(SHADOWS) && LIGHT_SHAFTS > 0) && !(defined(NL_NETHER) && (defined(LAVA_HEAT_HAZE) || (defined(NETHER_ATMOSPHERE) && defined(LAVA_BOUNCE))))
    vec3 effects = vec3(0.0);
    if (depth < 1.0 && (surface.g >= 0.022 || category == MEADOW)) fieldSample = textureLod(colortex4, screenUV, 0.0);
#ifdef NL_OVERWORLD
    if (category == MEADOW) effects.b = softenLight(-view.z, fieldSample).b;
#endif
#elif defined(NL_NETHER)
    vec3 effects = vec3(0.0);
    if (depth < 1.0 && category != SKY_OR_FX && category != FIRST_PERSON && category != RADIANT && (category != MOLTEN || -view.z < 26.0)) {
        fieldSample = textureLod(colortex4, screenUV, 0.0);
        effects = softenLight(-view.z, fieldSample);
    }
#else
    fieldSample = textureLod(colortex4, screenUV, 0.0);
    vec3 effects = softenLight(-view.z, fieldSample);
#endif
    if (depth < 1.0 && category != FIRST_PERSON && category != SKY_OR_FX) {
#ifdef NL_LAMP_FIELD
        if (record.a > 0.98 || record.a < 0.125) effects.r = max(0.0, effects.r);
#endif
#if defined(NL_OVERWORLD)
        if (category == MEADOW) {
            const vec3 luma = vec3(0.2126, 0.7152, 0.0722);
            vec3 balanced = scene * (1.0 + vec3(2.40, -0.32, -0.85) * effects.b);
            scene = balanced * (dot(scene, luma) / max(0.000001, dot(balanced, luma)));
            category = GROUND;
            surface.g = 0.0;
        }
#endif
        scene = heatShimmer(scene, effects.b, -view.z, category);
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE) && defined(LAVA_BOUNCE)
        if (isEyeInWater == 0 && effects.g > 0.0) {
            if (category == MOLTEN) scene *= 1.0 - 0.43 * effects.g;
            if (category == GROUND || category == ALLOY) {
                vec3 glow = min(scene * vec3(0.94, 0.55, 0.17) + vec3(0.024, 0.005, 0.0007), vec3(0.34, 0.094, 0.028));
                scene += glow * (effects.g * LAVA_INTENSITY);
            }
        }
#endif
        vec4 reflected = surface.g >= 0.022 ? reflectionAt(-view.z, category, fieldSample.a) : vec4(0.0);
        if (category == LIQUID) {
            vec3 normal = unpackNormal(textureLod(colortex2, screenUV, 0.0).rg);
            scene = refractWater(scene, normal, relativePos, -view.z, surface.r, reflected.a);
        }
#if defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY > 0
        if (category == GLAZING) {
#if REFLECTION_QUALITY >= 2
            scene = refractGlass(scene, view, surface.b);
#endif
            scene *= glassTransmission(surface.b);
        }
#endif
        if (category != LIQUID && category != RADIANT && category != MOLTEN && category != GLAZING) scene *= 1.0 - effects.r;
        scene = mergeReflection(scene, reflected, surface.g, category);
    }
    scene = lensEffects(scene, relativePos, -view.z, category);
    float caustic = 0.0;
#if CAUSTICS > 0 && UNDERWATER_FOG > 0
    if (isEyeInWater == 1 && category != RADIANT && category != SKY_OR_FX) caustic = textureLod(colortex5, screenUV, 0.0).a;
#endif
    if (depth < 1.0 || isEyeInWater != 0) scene = airPerspective(scene, relativePos, surface.r, category, caustic);
#ifdef NL_CLOUD_BANKS
    bool backdrop = depth >= 1.0 && category == SKY_OR_FX;
    if (isEyeInWater == 0 && (backdrop || category == GROUND || category == ALLOY || category == CLEAR_SOLID || category == RAIN_FILM)) {
        scene = mountainClouds(scene, relativePos, backdrop ? 1.0 : surface.r, backdrop);
    }
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    else if (category == SKY_OR_FX && (all(lessThan(abs(scene - fogColor), vec3(0.002))) || all(lessThan(abs(scene - linearColor(fogColor)), vec3(0.002))))) {
        float low;
        scene = netherMist(normalize(relativePos) * far, low);
    }
#endif
#if defined(NL_OVERWORLD) && defined(SHADOWS) && LIGHT_SHAFTS > 0
    if (effects.g > 0.0 && category != FIRST_PERSON && category != RADIANT && category != MOLTEN && (category != SKY_OR_FX || depth >= 1.0)) {
        float height = worldDirection(sunPosition).y;
        float day = smoothstep(-0.07, 0.12, height);
        vec3 sunlight = sunTint(height) * (0.185 + 0.24 * goldenHour(height));
#ifdef NL_NATURAL_SKY
        float twilight = goldenHour(height) * (1.0 - nlSubmersion);
        sunlight = mix(sunlight, vec3(0.59, 0.343, 0.236), twilight);
#endif
        vec3 shaft = mix(vec3(0.013, 0.022, 0.042), sunlight, day);
        float shelter = 1.0 - smoothstep(68.0, 210.0, float(eyeBrightnessSmooth.y));
        vec3 scatter = effects.g * shaft * (1.0 + shelter * 0.88 * day);
        float limit = 0.008 + 0.048 * day + 0.32 * dot(scene, vec3(0.2126, 0.7152, 0.0722));
        scatter *= limit / (limit + max(scatter.r, scatter.b));
        scene += mix(scatter, effects.g * vec3(0.026, 0.097, 0.115), nlSubmersion);
    }
#endif
    scene += bloom(category, relativePos);
#if ANTIALIASING == 2
    gl_FragData[0] = temporalResolve(scene, relativePos, -view.z, category, surface.g);
#else
    gl_FragData[0] = vec4(scene, 1.0);
#endif
}
