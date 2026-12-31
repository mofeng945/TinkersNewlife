#include "/lib/settings.glsl"
#if BLOOM > 0 || CAUSTICS > 0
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
#include "/lib/reflections.glsl"

uniform float frameTimeCounter;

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

float airShaft(vec3 origin, float outside) {
#if defined(NL_OVERWORLD) && defined(SHADOWS) && LIGHT_SHAFTS > 0
    if (isEyeInWater > 1 || outside <= 0.0 || eyeBrightnessSmooth.y <= 72) return 0.0;
#if CAUSTICS == 0
    if (isEyeInWater == 1) return 0.0;
#endif
    vec3 ray = normalize(origin);
    float alignment = max(0.0, dot(ray, normalize(shadowLightPosition)));
    float coneStart = mix(0.71, 0.35, nlSubmersion);
    if (alignment <= coneStart) return 0.0;
    float segment = min(length(origin), shadowDistance * 0.90);
    vec3 stop = (gbufferModelViewInverse * vec4(ray * segment, 1.0)).xyz;
    vec3 start = gbufferModelViewInverse[3].xyz;
    vec3 first = (shadowProjection * shadowModelView * vec4(start, 1.0)).xyz * 0.5 + 0.5;
    vec3 last = (shadowProjection * shadowModelView * vec4(stop, 1.0)).xyz * 0.5 + 0.5;
    const int taps = LIGHT_SHAFTS == 1 ? 3 : 5;
    float samples = 0.0;
    for (int index = 0; index < taps; ++index) {
        vec3 samplePos = mix(first, last, (float(index) + 0.51) / float(taps));
        if (frameMargin(samplePos.xy) > 0.0 && samplePos.z > 0.0 && samplePos.z < 1.0) samples += textureLod(shadowtex0, samplePos, 0.0);
    }
    float cone = smoothstep(coneStart, 0.99, alignment);
    float eyeSky = smoothstep(72.0, 198.0, float(eyeBrightnessSmooth.y));
    float strength = (samples / float(taps)) * outside * eyeSky * cone * cone;
    return strength * smoothstep(1.0, 24.0, segment) * (1.0 - 0.72 * stormCover());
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
    vec2 axis = pixelSize() * 1.25;
    vec3 glow = 3.0 * brightTap(uv) + brightTap(uv + axis) + brightTap(uv - axis);
    axis.y = -axis.y;
    glow += brightTap(uv + axis) + brightTap(uv - axis);
    return sqrt(clamp(glow / 21.0, 0.0, 1.0));
#else
    return vec3(0.0);
#endif
}

float localHeat(vec2 uv, float depth, int category) {
#if defined(NL_NETHER) && defined(LAVA_HEAT_HAZE)
    if (depth > 26.0 || category == FIRST_PERSON || category == SKY_OR_FX || category == RADIANT || category == ACTOR || category == PLATE) return 0.0;
    float nearFade = 1.0 - smoothstep(11.0, 26.0, depth);
    if (category == MOLTEN) return nearFade;
    vec2 offset = pixelSize() * vec2(4.0, -9.0);
    float heat = 0.0;
    for (int index = -1; index <= 1; ++index) {
        vec2 target = uv + offset * vec2(float(index), index == 0 ? 1.6 : 0.66);
        if (surfaceType(metadata(target)) != MOLTEN) continue;
        float sourceDepth = eyeDepth(textureLod(depthtex0, target, 0.0).r);
        heat = max(heat, 1.0 - smoothstep(0.3, 2.5, abs(sourceDepth - depth)));
    }
    return 0.74 * heat * nearFade;
#else
    return 0.0;
#endif
}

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
    vec3 surface = metadata(uv);
    int category = surfaceType(surface);
    vec3 origin = viewAt(uv, depth);
    vec4 reflection = vec4(0.0);
    float obscurance = 0.0;
    if (depth < 1.0 && category != SKY_OR_FX && category != FIRST_PERSON && category != RADIANT && category != MOLTEN) {
        vec3 geometry = textureLod(colortex2, uv, 0.0).rgb;
        vec3 normal = unpackNormal(geometry.rg);
        if (category != LIQUID && category != CLEAR_SOLID) obscurance = ambientContact(uv, origin, inView(normal));
        reflection = sceneReflection(uv, origin, normal, geometry.b, surface.g, category);
    }
#if defined(NL_OVERWORLD)
    obscurance *= 0.55 + 0.30 * smoothstep(0.16, 0.95, surface.r);
#endif
    float shaft = airShaft(origin, depth >= 1.0 ? 1.0 : smoothstep(0.35, 0.95, surface.r));
    gl_FragData[0] = reflection;
    gl_FragData[1] = vec4(obscurance, shaft, localHeat(uv, -origin.z, category), edgeDepth(-origin.z));
#if BLOOM > 0 || CAUSTICS > 0
    gl_FragData[2] = vec4(bloomSeed(screenUV), causticBands(origin));
#endif
}
