#include "/lib/color.glsl"

#if defined(NL_LIT)
/* DRAWBUFFERS:01 */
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

void main() {
    vec4 result = vec4(linearColor(vertexTint.rgb), vertexTint.a);
#if defined(NL_TEXTURED)
    vec4 texel = texture(gtexture, baseUV);
    result *= vec4(linearColor(texel.rgb), texel.a);
#endif
#if defined(NL_LIT)
    result.rgb *= lightAt(lightmap, lightUV);
    gl_FragData[1] = vec4(0.0, 0.0, 0.0, step(0.16, result.a));
#endif
    gl_FragData[0] = result;
}
