#version 330 compatibility
out vec4 vertexTint;

void main() {
    vertexTint = vec4(0.0);
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
}
