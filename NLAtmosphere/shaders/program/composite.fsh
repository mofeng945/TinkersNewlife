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
#include "/lib/water.glsl"
#include "/lib/camera.glsl"

uniform sampler2D colortex3;
uniform sampler2D colortex4;
uniform sampler2D colortex5;
uniform float fogStart;
uniform float fogEnd;

vec3 softenLight(float depth) {
    vec4 center = textureLod(colortex4, screenUV, 0.0);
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
            sum += tap.rgb * weight;
            total += weight;
        }
        return mix(sum / max(total, 0.01), center.rgb, agreement);
    }
#endif
    return center.rgb * agreement;
}

vec3 mergeReflection(vec3 scene, vec3 surface, float depth, int category) {
    if (surface.g < 0.022 || category == FIRST_PERSON || category == SKY_OR_FX) return scene;
    vec4 reflected = textureLod(colortex3, screenUV, 0.0);
    if (reflected.a < 0.002) return scene;
    float sourceDepth = textureLod(colortex4, screenUV, 0.0).a;
    float match = 1.0 - smoothstep(0.008, 0.041, abs(sourceDepth - edgeDepth(depth)));
    vec3 tint = vec3(1.0);
    if (category == ALLOY || category == PLATE || category == CLEAR_SOLID || category == ACTOR) {
        tint = mix(tint, scene / max(0.022, max(scene.r, max(scene.g, scene.b))), 0.55);
    }
    float factor = min(0.79, surface.g * 1.34) * match;
    return scene * (1.0 - factor * reflected.a) + reflected.rgb * tint * factor;
}

vec3 heatShimmer(vec3 scene, float heat, float depth, int category) {
#if defined(NL_NETHER)
#ifdef LAVA_HEAT_HAZE
    if (heat > 0.012 && depth < 26.0 && (category == GROUND || category == MOLTEN || category == ALLOY) && isEyeInWater == 0) {
        vec2 flow = screenUV * vec2(93.0, 48.0) - vec2(0.0, frameTimeCounter * 1.9);
        vec2 noise = vec2(field(flow), field(flow * 0.68 + 8.4)) - 0.5;
        vec2 offset = noise * vec2(4.3, 2.7) * heat * pixelSize();
        vec2 shifted = screenUV + offset;
        float otherDepth = eyeDepth(textureLod(depthtex0, shifted, 0.0).r);
        if (frameMargin(shifted) > 0.0 && abs(otherDepth - depth) < 0.2 + depth * 0.035 && surfaceType(metadata(shifted)) == category) {
            scene = mix(scene, textureLod(colortex0, shifted, 0.0).rgb, heat);
        }
        scene += vec3(0.048, 0.012, 0.001) * heat;
    }
#endif
#endif
    return scene;
}

vec3 airPerspective(vec3 scene, vec3 relativePos, float exposed, vec3 normal, int category, float caustic) {
    float distanceToEye = max(0.001, length(relativePos));
    vec3 direction = relativePos / distanceToEye;
    vec3 fog = linearColor(fogColor);
    float endDistance = fogEnd > 0.01 ? fogEnd : far;
    float edgeFog = smoothstep(min(fogStart, endDistance - 0.01), endDistance, distanceToEye);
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
    vec3 amber = mix(vec3(0.098, 0.016, 0.008), vec3(0.31, 0.071, 0.013), 1.0 - smoothstep(23.0, 82.0, relativePos.y + cameraPosition.y));
    fog = mix(fog, amber, 0.69);
    float density = 1.0 - exp2(-max(0.0, distanceToEye - 2.6) * 0.019);
    if (category == MOLTEN) density *= 0.54;
    scene = mix(scene, fog, density);
#endif
#elif defined(NL_END)
#ifdef END_SKY
    fog = mix(fog, vec3(0.027, 0.013, 0.056), 0.81);
    scene = mix(scene, fog, 0.33 * smoothstep(14.0, 138.0, distanceToEye));
#endif
#elif defined(NL_OVERWORLD)
    vec3 toSun = worldDirection(sunPosition);
    float lowAir = 1.0 - smoothstep(57.0, 142.0, cameraPosition.y + relativePos.y);
    float outside = exposed * smoothstep(60.0, 218.0, float(eyeBrightnessSmooth.y));
    float path = max(0.0, distanceToEye - 4.0);
    float opticalDepth = path * (0.00065 + 0.00077 * lowAir);
#ifdef RAIN_FOG
    float storm = rainArea() * (0.78 * rainStrength + 0.22 * nlWetness);
    float ground = max(normal.y, 0.0) * exp2(-0.23 * abs(relativePos.y + 1.55));
    opticalDepth += storm * (path * (0.0046 + 0.0025 * lowAir) + ground * 0.138 * smoothstep(4.0, 31.0, path));
#endif
    float veil = outside * (1.0 - nlSubmersion) * (1.0 - exp2(-opticalDepth));
    vec3 mist = mix(fog, airColor(direction, toSun), 0.66);
    scene = mix(scene, mist, veil);
#endif
    return mix(scene, fog, edgeFog);
}

vec3 bloomAt(vec2 uv) {
    vec3 light = textureLod(colortex5, uv, 0.0).rgb;
    return light * light;
}

vec3 bloom() {
#if BLOOM > 0
    vec2 axis = pixelSize() * vec2(4.4, 2.1);
    vec2 perpendicular = vec2(-axis.y, axis.x);
    vec3 blur = bloomAt(screenUV + axis) + bloomAt(screenUV - axis);
    blur += bloomAt(screenUV + perpendicular) + bloomAt(screenUV - perpendicular);
#if BLOOM == 2
    blur *= 0.76;
    axis = pixelSize() * vec2(-4.3, 9.4);
    perpendicular = vec2(-axis.y, axis.x);
    blur += 0.24 * (bloomAt(screenUV + axis) + bloomAt(screenUV - axis) + bloomAt(screenUV + perpendicular) + bloomAt(screenUV - perpendicular));
#endif
    return blur * 0.089;
#else
    return vec3(0.0);
#endif
}

void main() {
    vec3 scene = textureLod(colortex0, screenUV, 0.0).rgb;
    vec3 surface = metadata(screenUV);
    int category = surfaceType(surface);
    float depth = textureLod(depthtex0, screenUV, 0.0).r;
    vec3 view = viewAt(screenUV, depth);
    vec3 relativePos = (gbufferModelViewInverse * vec4(view, 1.0)).xyz;
    vec3 normal = unpackNormal(textureLod(colortex2, screenUV, 0.0).rg);
    vec3 effects = softenLight(-view.z);
    if (depth < 1.0 && category != FIRST_PERSON && category != SKY_OR_FX) {
        scene = heatShimmer(scene, effects.b, -view.z, category);
        if (category == LIQUID) scene = refractWater(scene, normal, -view.z);
        if (category != LIQUID && category != RADIANT && category != MOLTEN) scene *= 1.0 - effects.r;
        scene = mergeReflection(scene, surface, -view.z, category);
    }
    scene = lensEffects(scene, relativePos, -view.z, category);
    float caustic = 0.0;
#if CAUSTICS > 0 && UNDERWATER_FOG > 0
    if (isEyeInWater == 1 && category != RADIANT && category != SKY_OR_FX) caustic = textureLod(colortex5, screenUV, 0.0).a;
#endif
    if (depth < 1.0 || isEyeInWater != 0) scene = airPerspective(scene, relativePos, surface.r, normal, category, caustic);
#if defined(NL_OVERWORLD) && LIGHT_SHAFTS > 0
    if (category != FIRST_PERSON && (category != SKY_OR_FX || depth >= 1.0)) {
        float day = daylight(worldDirection(sunPosition).y);
        vec3 shaft = mix(vec3(0.013, 0.018, 0.037), vec3(0.108, 0.089, 0.054), day);
        scene += effects.g * mix(shaft, vec3(0.026, 0.097, 0.115), nlSubmersion);
    }
#endif
    scene += bloom();
#if ANTIALIASING == 2
    gl_FragData[0] = temporalResolve(scene, relativePos, -view.z, category, surface.g);
#else
    gl_FragData[0] = vec4(scene, 1.0);
#endif
}
