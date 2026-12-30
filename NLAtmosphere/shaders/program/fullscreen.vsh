out vec2 screenUV;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    screenUV = gl_MultiTexCoord0.xy;
}
