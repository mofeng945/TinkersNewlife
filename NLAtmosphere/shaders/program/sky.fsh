/* DRAWBUFFERS:0 */
#include "/lib/settings.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/rain.glsl"
#include "/lib/firmament.glsl"

uniform int renderStage;
uniform float viewWidth;
uniform float viewHeight;
uniform mat4 gbufferProjectionInverse;
in vec4 vertexTint;
#if defined(NL_END_TEXTURE)
uniform sampler2D gtexture;
in vec2 baseUV;
#endif

vec3 skyDirection() {
    vec2 clipXY = 2.0 * gl_FragCoord.xy / vec2(viewWidth, viewHeight) - 1.0;
    return worldDirection((gbufferProjectionInverse * vec4(clipXY, 1.0, 1.0)).xyz);
}

void main() {
#if defined(NL_OVERWORLD)
    if (renderStage == MC_RENDER_STAGE_SUNSET || renderStage == MC_RENDER_STAGE_STARS) discard;
#endif
    vec4 result = vec4(linearColor(vertexTint.rgb), vertexTint.a);
#if defined(NL_END_TEXTURE)
    vec4 layer = texture(gtexture, baseUV);
    result *= vec4(linearColor(layer.rgb), layer.a);
#endif
#if defined(NL_END)
#ifdef END_SKY
    bool backdrop = renderStage == MC_RENDER_STAGE_SKY;
#if defined(NL_END_TEXTURE)
    float tintSpread = abs(vertexTint.r - vertexTint.g) + abs(vertexTint.g - vertexTint.b);
    backdrop = backdrop || (renderStage == MC_RENDER_STAGE_CUSTOM_SKY && vertexTint.a > 0.95 && tintSpread < 0.015 && abs(vertexTint.r - 0.157) < 0.035);
#endif
    if (backdrop && isEyeInWater == 0) result = vec4(endSky(skyDirection()), 1.0);
#endif
#elif defined(NL_OVERWORLD) || (!defined(NL_NETHER) && MODDED_SKY == 1)
    if (renderStage == MC_RENDER_STAGE_SKY && isEyeInWater < 2) {
        vec3 direction = skyDirection();
        vec3 sunDir = worldDirection(sunPosition);
        vec3 air = airColor(direction, sunDir);
#if defined(NL_OVERWORLD)
        air = overworldSky(air, direction, sunDir);
#endif
        float immersion = nlSubmersion * (1.0 - 0.67 * smoothstep(0.12, 0.87, direction.y));
        result.rgb = mix(air, result.rgb, immersion);
    }
#endif
    gl_FragData[0] = result;
}
