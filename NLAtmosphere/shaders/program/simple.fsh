#include "/lib/color.glsl"

#if defined(NL_LIT)
#if defined(NL_WEATHER)
/* DRAWBUFFERS:0 */
#else
/* DRAWBUFFERS:01 */
#endif
uniform sampler2D lightmap;
in vec2 lightUV;
#else
/* DRAWBUFFERS:0 */
#endif
#if defined(NL_TEXTURED)
uniform sampler2D gtexture;
in vec2 baseUV;
#endif
in vec4 vertexTint;
#if defined(NL_CELESTIAL_LAYER)
uniform int renderStage;
#endif
#if defined(NL_WEATHER)
#include "/lib/settings.glsl"
#include "/lib/precipitation.glsl"
#endif

void main() {
#if defined(NL_CELESTIAL_LAYER)
    if (renderStage == MC_RENDER_STAGE_SUN || renderStage == MC_RENDER_STAGE_MOON) discard;
#endif
    vec4 result = vec4(linearColor(vertexTint.rgb), vertexTint.a);
#if defined(NL_TEXTURED)
    vec4 texel = texture(gtexture, baseUV);
    result *= vec4(linearColor(texel.rgb), texel.a);
#endif
#if defined(NL_LIT)
    result.rgb *= lightAt(lightmap, lightUV);
#if defined(NL_WEATHER)
    result = weatherStreak(result, texel);
#else
    gl_FragData[1] = vec4(0.0, 0.0, 0.0, step(0.16, result.a));
#endif
#endif
    gl_FragData[0] = result;
}
