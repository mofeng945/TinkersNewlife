#include "/lib/settings.glsl"
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE) && NETHER_PARTICLES > 0
#define NL_NETHER_MOTES 1
#endif
#if BLOOM > 0 || CAUSTICS > 0 || defined(NL_NETHER_MOTES)
/* DRAWBUFFERS:345 */
#else
/* DRAWBUFFERS:34 */
#endif
/*
const int colortex3Format = RGBA16F;
const int colortex4Format = RGBA8;
const int colortex5Format = RGBA8;
*/
#include "/lib/atmosphere.glsl"
#include "/lib/screen.glsl"
#include "/lib/shadow.glsl"
#if defined(NL_OVERWORLD) && defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY >= 2 && CLOUDS > 0
#include "/lib/rain.glsl"
#define NL_SKY_RESOLVE 1
#include "/lib/firmament.glsl"
#else
uniform float frameTimeCounter;
#ifdef NL_CLOUD_BANKS
#include "/lib/cloud_field.glsl"
#endif
#endif
#include "/lib/reflections.glsl"
#ifdef NL_LAMP_FIELD
#include "/lib/lamp_field.glsl"
#endif
#ifdef NL_NETHER_MOTES
#include "/lib/nether_motes.glsl"
#endif

#if defined(NL_OVERWORLD)
float meadowShift(vec2 uv, float distanceToEye, float warmth) {
    if (distanceToEye > 64.0) return 0.0;
    vec2 pixel = pixelSize();
    float radius = clamp(0.49 * gbufferProjection[1].y / (pixel.y * max(1.0, distanceToEye)), 1.0, 32.0);
    vec2 axis = vec2(0.94, 0.34);
    float difference = 0.0;
    for (int index = 0; index < 4; ++index) {
        vec2 target = uv + axis * pixel * vec2(radius, radius * 0.54);
        axis = vec2(-axis.y, axis.x);
        vec3 nearby = metadata(target);
        if (surfaceType(nearby) != MEADOW || frameMargin(target) <= 0.0) continue;
        float depth = eyeDepth(textureLod(depthtex0, target, 0.0).r);
        difference += (nearby.g - warmth) * (1.0 - smoothstep(0.60, 1.85, abs(depth - distanceToEye)));
    }
    return clamp(difference * 0.16, -0.11, 0.11) * (1.0 - smoothstep(40.0, 64.0, distanceToEye));
}
#endif

float ambientContact(vec2 uv, vec3 origin, vec3 normal) {
#if SSAO > 0
    if (-origin.z > 48.0) return 0.0;
    vec2 radius = pixelSize() * clamp(gbufferProjection[1].y / (pixelSize().y * max(1.0, -origin.z)) * 0.21, 2.0, 27.0);
    vec2 axis = vec2(0.85, 0.53);
    float contact = 0.0;
    const int taps = SSAO == 1 ? 5 : 8;
    for (int index = 0; index < taps; ++index) {
        vec2 target = uv + axis * radius * (0.29 + 0.71 * float(index) / float(taps));
        float depth = textureLod(depthtex0, target, 0.0).r;
        vec3 delta = viewAt(target, depth) - origin;
        float separation = max(0.001, length(delta));
        contact += max(0.0, dot(delta, normal) / separation - 0.11) * (1.0 - smoothstep(0.16, 0.95, separation));
        axis = mat2(-0.7374, 0.6755, -0.6755, -0.7374) * axis;
    }
    return min(0.39, contact * (1.08 / float(taps))) * (1.0 - smoothstep(30.0, 48.0, -origin.z));
#else
    return 0.0;
#endif
}

#if defined(NL_LANDSCAPE) && SSAO > 0
float ridgeContact(vec2 uv, vec3 origin, vec3 normal, vec3 sun) {
    float distance = length(origin);
    float fade = smoothstep(31.0, 49.0, -origin.z) * (1.0 - smoothstep(116.0, 164.0, distance));
    if (fade <= 0.0) return 0.0;
    vec2 radius = vec2(gbufferProjection[0].x, gbufferProjection[1].y) * (-0.5 / origin.z);
    vec2 axis = vec2(0.941, 0.339);
    const int taps = SSAO == 1 ? 3 : 4;
    float recess = 0.0;
    vec2 slope = vec2(0.0);
    for (int index = 0; index < taps; ++index) {
        float span = 0.78 + 0.63 * float(index);
        vec2 offset = axis;
        vec2 tap = uv + radius * offset * span;
#if SSAO == 1
        axis = mat2(-0.5, 0.866, -0.866, -0.5) * axis;
#else
        axis = vec2(-axis.y, axis.x);
#endif
        if (frameMargin(tap) <= 0.0) continue;
        float sampleDepth = textureLod(depthtex0, tap, 0.0).r;
        vec3 delta = viewAt(tap, sampleDepth) - origin;
        float gap = dot(delta, delta);
        float nearby = (1.0 - smoothstep(6.25, 49.0, gap)) * smoothstep(0.0, 0.024, frameMargin(tap));
        slope -= offset * clamp(delta.z / span, -1.8, 1.8) * nearby;
        vec3 direction = delta * inversesqrt(max(gap, 0.01));
        float rise = smoothstep(0.08, 0.85, dot(normal, direction));
        float towardLight = smoothstep(0.15, 0.96, dot(sun, direction));
        recess += rise * (0.89 + 1.21 * towardLight) * nearby;
    }
    slope *= 2.0 / float(taps);
    vec3 hillside = normalize(vec3(slope, 1.0 - dot(slope, origin.xy / origin.z)));
    float exposure = smoothstep(-0.24, 0.92, dot(hillside, sun));
    return fade * min(0.55, recess * ((1.55 - 0.94 * exposure) / float(taps)));
}
#endif

#ifdef NL_CLOUD_BANKS
float cloudShade(vec3 origin, vec3 normal, vec3 sun) {
    float light = max(dot(normal, sun), 0.0) * smoothstep(0.08, 0.35, sun.y) * clearWeather();
    if (light <= 0.0) return 0.0;
    vec3 position = cameraPosition + (gbufferModelViewInverse * vec4(origin, 1.0)).xyz;
    vec2 base = cloudPlane(position, sun) + cloudWind();
    vec3 broad = cloudMass(base);
    float cover = 0.42 * broad.r + 0.58 * vaporNoise(base).r;
    return 0.49 * light * smoothstep(0.49, 0.78, cover) * (1.0 - smoothstep(275.0, 337.0, position.y));
}
#endif

float airShaft(vec2 uv, vec3 origin, float depth, float skylight, int category) {
#if defined(NL_OVERWORLD) && defined(SHADOWS) && LIGHT_SHAFTS > 0
    if (isEyeInWater > 1 || category == FIRST_PERSON || category == RADIANT || category == MOLTEN) return 0.0;
    if (category == SKY_OR_FX && depth < 1.0) return 0.0;
#if CAUSTICS == 0
    if (isEyeInWater == 1) return 0.0;
#endif
    float distanceToEye = length(origin);
    float segment = min(distanceToEye - 0.21, min(48.0, shadowDistance * 0.84));
    if (segment <= 0.35) return 0.0;
    vec3 ray = origin / distanceToEye;
    vec3 light = normalize(shadowLightPosition);
    float alignment = clamp(dot(ray, light), 0.0, 1.0);
    float phase = smoothstep(mix(0.42, 0.25, nlSubmersion), 0.94, alignment);
    phase *= 0.32 + 0.68 / (1.0 + 6.5 * (1.0 - alignment));
    phase *= smoothstep(0.005, 0.125, (mat3(gbufferModelViewInverse) * light).y);
    float eyeSky = smoothstep(0.0, 184.0, float(eyeBrightnessSmooth.y));
    float access = max(eyeSky, (depth >= 1.0 ? 1.0 : skylight) * 0.71);
    if (phase * access < 0.001) return 0.0;
    if (depth >= 1.0) {
        vec2 pixel = pixelSize();
        float across = textureLod(depthtex0, uv - vec2(pixel.x, 0.0), 0.0).r;
        float below = textureLod(depthtex0, uv - vec2(0.0, pixel.y), 0.0).r;
        if (max(across, below) < 1.0) return 0.0;
    }

    mat4 toShadow = shadowProjection * shadowModelView;
    vec3 start = (toShadow * gbufferModelViewInverse[3]).xyz * 0.5 + 0.5;
    vec3 stepDir = mat3(toShadow) * (mat3(gbufferModelViewInverse) * ray) * 0.5;
    vec2 texelScale = 0.5 * vec2(shadowProjection[0].x, shadowProjection[1].y);
    float depthScale = 0.5 * abs(shadowProjection[2].z);
    start.z += depthScale * (1.6 * shadowDistance / float(shadowMapResolution));
    vec2 cell = floor(gl_FragCoord.xy * 0.5);
    vec2 parity = mod(floor(gl_FragCoord.xy), 2.0);
    float rotation = fract(41.67 * fract(dot(cell, vec2(0.2187, 0.3391))));
    float jitter = fract(rotation + dot(parity, vec2(0.50, 0.25)));
    vec2 side = vec2(0.93, 0.37);
    float opticalPath = segment / (22.0 + segment);
    float lit = 0.0;
    float shelter = 0.0;
    float coverage = 0.0;
    const int taps = LIGHT_SHAFTS == 1 ? 6 : 10;
    for (int index = 0; index < taps; ++index) {
        float fraction = opticalPath * (float(index) + jitter) / float(taps);
        float along = 22.0 * fraction / (1.0 - fraction);
        vec3 samplePos = start + stepDir * along;
        float edge = smoothstep(0.0, 0.04, frameMargin(samplePos.xy));
        if (edge <= 0.0 || samplePos.z <= 0.0 || samplePos.z >= 1.0) break;
        lit += edge * textureLod(shadowtex0, samplePos, 0.0);
        coverage += edge;
        if ((index & 1) == 0) {
            float width = 0.68 + 0.048 * along;
            vec3 nearby = samplePos + vec3(side * texelScale * width, -depthScale * width);
            shelter += edge * (1.0 - textureLod(shadowtex0, nearby, 0.0));
            side = mat2(-0.7374, 0.6755, -0.6755, -0.7374) * side;
        }
    }
    float shadowed = (coverage - lit) / float(taps);
    lit *= smoothstep(0.82, 1.28, lit) / float(taps);
    float contrast = smoothstep(0.0, 0.48, 1.28 * shelter / float(taps) + 0.50 * shadowed);
    float shafts = lit * mix(contrast, 0.58 + 0.42 * contrast, nlSubmersion);
    float weather = 1.0 - 0.84 * stormCover() * (1.0 - nlSubmersion);
    float path = opticalPath * mix(2.15, 1.47, nlSubmersion);
    return shafts * phase * access * weather * path * smoothstep(0.35, 3.5, segment);
#else
    return 0.0;
#endif
}

vec3 brightTap(vec2 uv) {
    vec3 color = textureLod(colortex0, uv, 0.0).rgb;
    float peak = max(color.r, max(color.g, color.b));
    return color * smoothstep(1.02, 1.86, peak);
}

vec3 bloomSeed(vec2 uv) {
#if BLOOM > 0
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
#if BLOOM == 1
    vec2 spread = vec2(pixelSize().x * 0.85, 0.0);
    vec3 glow = brightTap(uv + spread) + brightTap(uv - spread);
    return sqrt(clamp(glow * (1.0 / 6.0), 0.0, 1.0));
#else
    vec2 radius = pixelSize() * 1.3;
    vec3 glow = brightTap(uv + radius) + brightTap(uv - radius);
    radius.x = -radius.x;
    glow += brightTap(uv + radius) + brightTap(uv - radius);
    return sqrt(clamp(glow * (1.0 / 12.0), 0.0, 1.0));
#endif
#else
    vec2 axis = pixelSize() * 1.25;
    vec3 glow = 3.0 * brightTap(uv) + brightTap(uv + axis) + brightTap(uv - axis);
    axis.y = -axis.y;
    glow += brightTap(uv + axis) + brightTap(uv - axis);
    return sqrt(clamp(glow / 21.0, 0.0, 1.0));
#endif
#else
    return vec3(0.0);
#endif
}

#if defined(NL_NETHER) && (defined(LAVA_HEAT_HAZE) || (defined(NETHER_ATMOSPHERE) && defined(LAVA_BOUNCE)))
#include "/lib/lava_field.glsl"
#endif

float causticBands(vec3 position) {
#if CAUSTICS > 0
    if (isEyeInWater != 1 || -position.z > 30.0) return 0.0;
    vec3 world = (gbufferModelViewInverse * vec4(position, 1.0)).xyz + cameraPosition;
    vec2 plane = world.xz * 2.7 + world.y * vec2(0.46, -0.38);
    float clock = frameTimeCounter * 0.87;
    float crossing = sin(plane.x + sin(plane.y + clock)) + cos(plane.y * 1.27 + clock + sin(plane.x));
    float focus = 1.0 - smoothstep(0.02, 0.35, abs(crossing));
#if CAUSTICS == 2
    focus *= 0.65 + 0.35 * sin(dot(plane, vec2(1.78, 1.18)) - clock);
#endif
    return focus * (1.0 - smoothstep(5.0, 28.0, -position.z)) * smoothstep(30.0, 215.0, float(eyeBrightnessSmooth.y));
#else
    return 0.0;
#endif
}

void main() {
    vec2 uv = pixelCenter(screenUV);
    float depth = textureLod(depthtex0, uv, 0.0).r;
    vec4 record = surfaceRecord(uv);
    vec3 surface = record.rgb;
    int category = surfaceType(surface);
    vec3 origin = viewAt(uv, depth);
    vec4 reflection = vec4(0.0);
    float obscurance = 0.0;
#ifdef NL_LAMP_FIELD
    float lampGain = 0.0;
#endif
#if defined(NL_OVERWORLD)
    float localEffect = 128.0 / 255.0;
#else
    float localEffect = 0.0;
#endif
#if SSAO == 0 && !defined(NL_LAMP_FIELD) && !defined(NL_CLOUD_BANKS)
#ifdef NL_OVERWORLD
    if (depth < 1.0 && category == MEADOW) localEffect += 4.0 * meadowShift(uv, -origin.z, surface.g);
#endif
    if (depth < 1.0 && (surface.g >= 0.022 || category == GLAZING) && category != MEADOW && category != FIRST_PERSON && category != RADIANT && category != SKY_OR_FX && category != MOLTEN) {
#else
    if (depth < 1.0 && category != SKY_OR_FX && category != FIRST_PERSON && category != RADIANT && category != MOLTEN) {
#endif
        vec4 geometry = textureLod(colortex2, uv, 0.0);
#ifdef NL_LAMP_FIELD
        if (isEyeInWater == 0) lampGain = roundLamp(uv, -origin.z, record.a, geometry.a);
#endif
        vec3 normal = unpackNormal(geometry.rg);
        if (category != LIQUID && category != CLEAR_SOLID && category != GLAZING) obscurance = ambientContact(uv, origin, inView(normal));
#if (defined(NL_LANDSCAPE) && SSAO > 0) || defined(NL_CLOUD_BANKS)
        if ((category == GROUND || category == MEADOW || category == ALLOY) && isEyeInWater == 0 && surface.r > 0.55) {
            vec3 sun = worldDirection(sunPosition);
            float skyAccess = smoothstep(0.55, 0.96, surface.r);
#if defined(NL_LANDSCAPE) && SSAO > 0
            if (sun.y > -0.16) obscurance += ridgeContact(uv, origin, inView(normal), inView(sun)) * (daylight(sun.y) * skyAccess);
#endif
#ifdef NL_CLOUD_BANKS
            obscurance += (1.0 - obscurance) * cloudShade(origin, normal, sun) * skyAccess;
#endif
        }
#endif
#if defined(NL_OVERWORLD) && (SSAO > 0 || defined(NL_LAMP_FIELD) || defined(NL_CLOUD_BANKS))
        if (category == MEADOW) {
            localEffect += 4.0 * meadowShift(uv, -origin.z, surface.g);
            obscurance *= 0.58;
            surface.g = 0.0;
        }
#endif
        reflection = sceneReflection(uv, origin, normal, geometry.b, surface.g, category);
#if defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY > 0
        if (category == GLAZING && reflection.a < 0.999) {
            reflection += glassEnvironment(origin, normal, surface.r) * (1.0 - reflection.a);
        }
#endif
    }
#if defined(NL_OVERWORLD)
    obscurance *= 0.55 + 0.30 * smoothstep(0.16, 0.95, surface.r);
#ifdef NL_LAMP_FIELD
    obscurance -= (1.0 - obscurance) * lampGain;
    obscurance = 96.0 / 255.0 + 0.65 * obscurance;
#endif
#endif
    float scatter = airShaft(uv, origin, depth, surface.r, category);
#if defined(NL_NETHER) && (defined(LAVA_HEAT_HAZE) || (defined(NETHER_ATMOSPHERE) && defined(LAVA_BOUNCE)))
    if (depth < 1.0 && isEyeInWater == 0 && (category == MOLTEN || category == GROUND || category == ALLOY)) {
        lavaField(uv, origin, surface.r, category, scatter, localEffect);
    }
#endif
    gl_FragData[0] = reflection;
    gl_FragData[1] = vec4(obscurance, scatter, localEffect, edgeDepth(-origin.z));
#if BLOOM > 0 || CAUSTICS > 0 || defined(NL_NETHER_MOTES)
    float accent = causticBands(origin);
#ifdef NL_NETHER_MOTES
    if (isEyeInWater == 0 && depth < 1.0) accent = netherMotes(origin, category);
#endif
    gl_FragData[2] = vec4(bloomSeed(screenUV), accent);
#endif
}
