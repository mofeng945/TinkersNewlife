#include "/lib/settings.glsl"
uniform vec3 cameraPosition;
uniform float frameTimeCounter;
#include "/lib/trail_state.glsl"
uniform float frameTime;
uniform bool is_on_ground;
uniform bool is_sneaking;
uniform bool is_sprinting;
uniform int isEyeInWater;
flat out vec4 nextState;
flat out vec4 stepCenter;
flat out vec4 stepAxis;
flat out vec4 shiftAndTime;
flat out vec4 stroke;

#if defined(SWIM_WAKES) && WATER_QUALITY > 0
#include "/lib/buffers.glsl"
uniform sampler2D colortex1;
uniform sampler2D depthtex0;
uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferModelViewInverse;
uniform float nlSubmersion;

bool surfaceNearby(vec2 uv) {
    if (surfaceType(textureLod(colortex1, uv, 0.0).rgb) != LIQUID) return false;
    float depth = textureLod(depthtex0, uv, 0.0).r;
    vec4 view = gbufferProjectionInverse * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 point = (gbufferModelViewInverse * vec4(view.xyz / max(view.w, 0.00001), 1.0)).xyz;
    return abs(point.y) < 1.12 && dot(point.xz, point.xz) < 12.25;
}
#endif

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    vec3 movement = cameraPosition - previousCameraPosition;
    float elapsed = max(frameTime, 0.0);
    bool valid = trailContinuous(movement) && elapsed <= 0.5;
    vec3 shift = floor(previousCameraPosition) - floor(cameraPosition);
    shiftAndTime = vec4(shift, valid ? elapsed : -1.0);
    vec4 last = valid ? texelFetch(colortex7, ivec2(0), 0) : vec4(0.0, 1.0, 0.0, 0.0);
    float foot = sign(last.y);
    nextState = vec4(0.0, foot, 0.0, trailFrame(frameCounter));
    stepCenter = vec4(0.0);
    stepAxis = vec4(0.0);
    stroke = vec4(0.0);
#if defined(SWIM_WAKES) && WATER_QUALITY > 0
    float sinceStroke = last.z > 0.0 ? trailAge(last.z) : waveLife;
    if (sinceStroke < waveLife) nextState.z = last.z;
#endif
    float travel = length(movement.xz);
    if (!valid || travel > 0.08 + 12.0 * elapsed) return;
    if (elapsed <= 0.0) {
        nextState.xy = last.xy;
        return;
    }
#ifdef FOOTPRINTS
    if (is_on_ground && isEyeInWater == 0) {
        float stride = is_sneaking ? 0.52 : (is_sprinting ? 1.04 : 0.79);
        float progress = (last.x + (abs(last.y) - 1.0)) * (1.0 / 1024.0) + travel;
        if (progress >= stride && travel > 0.0001) {
            vec2 heading = movement.xz / travel;
            vec2 lateral = vec2(-heading.y, heading.x);
            progress = mod(progress, stride);
            vec3 center = fract(cameraPosition);
            center.xz += lateral * (0.132 * foot) - heading * min(travel, progress);
            center.y -= is_sneaking ? 1.27 : 1.62;
            stepCenter = vec4(center, trailStamp());
            stepAxis = vec4(heading, foot, 1.0);
            foot = -foot;
        }
        float ticks = progress * 1024.0;
        nextState.xy = vec2(floor(ticks), foot * (1.0 + fract(ticks)));
    }
#endif
#if defined(SWIM_WAKES) && WATER_QUALITY > 0
    bool activeStroke = travel > max(0.0001, elapsed * 0.12) || abs(movement.y) > elapsed * 1.05;
    if (activeStroke && sinceStroke >= 0.205 && isEyeInWater < 2) {
        bool swimming = isEyeInWater == 1 || nlSubmersion > 0.06;
        if (!swimming && !is_on_ground) swimming = surfaceNearby(vec2(0.5, 0.20)) || surfaceNearby(vec2(0.5, 0.72));
        if (swimming) {
            stroke = vec4(fract(cameraPosition), trailStamp());
            nextState.z = stroke.w;
        }
    }
#endif
}
