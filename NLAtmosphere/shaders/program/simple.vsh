#include "/lib/settings.glsl"
#include "/lib/jitter.glsl"

out vec4 vertexTint;
#if defined(NL_TEXTURED)
out vec2 baseUV;
#endif
#if defined(NL_LIT)
out vec2 lightUV;
#endif

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
#if ANTIALIASING == 2 && defined(NL_LIT)
    gl_Position.xy += 2.0 * sampleShift(frameCounter) * gl_Position.w;
#endif
    vertexTint = gl_Color;
#if defined(NL_TEXTURED)
    baseUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
#endif
#if defined(NL_LIT)
    lightUV = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
#endif
}
