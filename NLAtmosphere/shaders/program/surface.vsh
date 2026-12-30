#include "/lib/settings.glsl"
#include "/lib/jitter.glsl"

uniform mat4 gbufferModelViewInverse;
out vec4 vertexTint;
out vec2 baseUV;
out vec2 lightUV;
out vec2 lightLevel;
out vec3 relativePos;
out vec3 worldNormal;
#if defined(NL_TERRAIN)
in vec4 mc_Entity;
flat out int blockKind;
#endif

void main() {
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * viewPos;
#if ANTIALIASING == 2 && !defined(NL_HAND)
    gl_Position.xy += 2.0 * sampleShift(frameCounter) * gl_Position.w;
#endif
    relativePos = (gbufferModelViewInverse * viewPos).xyz;
    worldNormal = mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal);
    vertexTint = gl_Color;
    baseUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lightUV = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    lightLevel = clamp(gl_MultiTexCoord1.xy / 240.0, 0.0, 1.0);
#if defined(NL_TERRAIN)
    blockKind = int(mc_Entity.x);
#endif
}
