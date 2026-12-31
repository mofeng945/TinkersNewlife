in vec4 mc_Entity;
uniform int renderStage;
out vec2 shadowUV;
out float casterAlpha;
#if defined(NL_WIND_PASS) && PLANT_WIND > 0
uniform mat4 shadowModelViewInverse;
in vec2 mc_midTexCoord;
#include "/lib/plant_wind.glsl"
#endif

void main() {
    shadowUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    bool terrain = renderStage == MC_RENDER_STAGE_TERRAIN_SOLID || renderStage == MC_RENDER_STAGE_TERRAIN_CUTOUT
                || renderStage == MC_RENDER_STAGE_TERRAIN_CUTOUT_MIPPED || renderStage == MC_RENDER_STAGE_TERRAIN_TRANSLUCENT;
#if defined(NL_WIND_PASS) && PLANT_WIND > 0
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    if (terrain && catchesWind(int(mc_Entity.x))) {
        vec3 relative = (shadowModelViewInverse * viewPos).xyz;
        viewPos.xyz += transpose(mat3(shadowModelViewInverse)) * plantOffset(relative, int(mc_Entity.x));
    }
    gl_Position = gl_ProjectionMatrix * viewPos;
#else
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
#endif
    casterAlpha = mc_Entity.x == 109.0 ? 0.0 : (terrain ? 1.0 : gl_Color.a);
}
