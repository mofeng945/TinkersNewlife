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
    result.rgb += vec3(0.021, 0.032, 0.047) * texel.rgb;
    float blueRain = smoothstep(0.16, 0.37, (texel.b - max(texel.r, texel.g)) / max(0.001, texel.b));
    float glimmer = dot(result.rgb, vec3(0.20, 0.50, 0.30));
    result.rgb = mix(result.rgb, glimmer * vec3(0.84, 0.98, 1.13), blueRain);
    float nearLens = smoothstep(0.20, 1.10, gl_FragCoord.w);
    result.a *= mix(1.0, 0.66 - 0.29 * nearLens, blueRain);
#else
    gl_FragData[1] = vec4(0.0, 0.0, 0.0, step(0.16, result.a));
#endif
#endif
    gl_FragData[0] = result;
}
