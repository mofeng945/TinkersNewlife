#include "/lib/buffers.glsl"
#include "/lib/jitter.glsl"

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D colortex2;
uniform sampler2D depthtex0;
uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferProjection;
uniform vec3 cameraPosition;
uniform ivec2 eyeBrightnessSmooth;
uniform float far;
in vec2 screenUV;

vec2 pixelSize() {
    return 1.0 / vec2(textureSize(colortex0, 0));
}

vec2 pixelCenter(vec2 uv) {
    vec2 dimensions = vec2(textureSize(colortex0, 0));
    return (floor(uv * dimensions) + 0.5) / dimensions;
}

float frameMargin(vec2 uv) {
    vec2 border = min(uv, 1.0 - uv);
    return min(border.x, border.y);
}

vec4 surfaceRecord(vec2 uv) {
    ivec2 size = textureSize(colortex1, 0);
    return texelFetch(colortex1, clamp(ivec2(uv * vec2(size)), ivec2(0), size - 1), 0);
}

vec3 metadata(vec2 uv) {
    return surfaceRecord(uv).rgb;
}

vec3 viewAt(vec2 uv, float depth) {
#if ANTIALIASING == 2
    uv -= sampleShift(frameCounter);
#endif
    vec4 position = gbufferProjectionInverse * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    return position.xyz / max(position.w, 0.000001);
}

vec2 projectView(vec3 position) {
    vec4 clip = gbufferProjection * vec4(position, 1.0);
    vec2 uv = clip.xy / max(clip.w, 0.000001) * 0.5 + 0.5;
#if ANTIALIASING == 2
    uv += sampleShift(frameCounter);
#endif
    return uv;
}

vec3 inView(vec3 worldVector) {
    return transpose(mat3(gbufferModelViewInverse)) * worldVector;
}

float eyeDepth(float depth) {
    float clip = depth * 2.0 - 1.0;
    return -(gbufferProjectionInverse[2].z * clip + gbufferProjectionInverse[3].z)
        / max(0.000001, gbufferProjectionInverse[2].w * clip + gbufferProjectionInverse[3].w);
}

float edgeDepth(float distanceToEye) {
    return distanceToEye / (distanceToEye + 12.0);
}
