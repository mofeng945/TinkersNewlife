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
#if SURFACE_DETAIL == 2 || (defined(NL_WIND_PASS) && PLANT_WIND > 0)
in vec2 mc_midTexCoord;
#endif
#if SURFACE_DETAIL == 2
flat out vec4 tileBounds;
#endif
#endif
#if defined(NL_WIND_PASS) && PLANT_WIND > 0
#include "/lib/plant_wind.glsl"
#endif

void main() {
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    relativePos = (gbufferModelViewInverse * viewPos).xyz;
#if defined(NL_WIND_PASS) && PLANT_WIND > 0
    if (catchesWind(int(mc_Entity.x))) {
        vec3 motion = plantOffset(relativePos, int(mc_Entity.x));
        viewPos.xyz += transpose(mat3(gbufferModelViewInverse)) * motion;
        relativePos += motion;
    }
#endif
    gl_Position = gl_ProjectionMatrix * viewPos;
#if ANTIALIASING == 2 && !defined(NL_HAND)
    gl_Position.xy += 2.0 * sampleShift(frameCounter) * gl_Position.w;
#endif
    worldNormal = mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal);
    vertexTint = gl_Color;
    baseUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lightUV = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    lightLevel = clamp(gl_MultiTexCoord1.xy / 240.0, 0.0, 1.0);
#if defined(NL_TERRAIN)
    blockKind = int(mc_Entity.x);
#if SURFACE_DETAIL == 2
    vec2 middle = (gl_TextureMatrix[0] * vec4(mc_midTexCoord, 0.0, 1.0)).xy;
    vec2 extent = abs(baseUV - middle);
    tileBounds = vec4(middle - extent, middle + extent);
#endif
#endif
}
