in vec4 mc_Entity;
uniform int renderStage;
out vec2 shadowUV;
out float casterAlpha;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    shadowUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    bool terrain = renderStage == MC_RENDER_STAGE_TERRAIN_SOLID || renderStage == MC_RENDER_STAGE_TERRAIN_CUTOUT
                || renderStage == MC_RENDER_STAGE_TERRAIN_CUTOUT_MIPPED || renderStage == MC_RENDER_STAGE_TERRAIN_TRANSLUCENT;
    casterAlpha = mc_Entity.x == 109.0 ? 0.0 : (terrain ? 1.0 : gl_Color.a);
}
