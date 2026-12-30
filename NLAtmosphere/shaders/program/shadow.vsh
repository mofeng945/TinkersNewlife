in vec4 mc_Entity;
out vec2 shadowUV;
out float casterAlpha;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    shadowUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    casterAlpha = mc_Entity.x == 109.0 ? 0.0 : gl_Color.a;
}
