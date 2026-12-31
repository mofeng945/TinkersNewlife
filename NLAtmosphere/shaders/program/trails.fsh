/* DRAWBUFFERS:7 */
#include "/lib/settings.glsl"
/*
const int colortex7Format = RGBA16F;
*/
const bool colortex7Clear = false;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;
#include "/lib/trail_state.glsl"
flat in vec4 nextState;
flat in vec4 stepCenter;
flat in vec4 stepAxis;
flat in vec4 shiftAndTime;
flat in vec4 stroke;

#ifdef FOOTPRINTS
vec4 printCell(ivec2 pixel) {
    ivec2 cell = ivec2(pixel.x & 63, pixel.y - 1);
    vec2 offset = (vec2(cell) - 31.5) * 0.25 - stepCenter.xz;
    if (stepCenter.w > 0.0 && dot(offset, offset) < 0.185) return pixel.x < 64 ? stepCenter : stepAxis;
    ivec2 old = cell - ivec2(shiftAndTime.xz) * 4;
    if (any(lessThan(old, ivec2(0))) || any(greaterThanEqual(old, ivec2(64)))) return vec4(0.0);
    vec4 previous = texelFetch(colortex7, old + ivec2(pixel.x & 64, 1), 0);
    if (pixel.x >= 64 || previous.w <= 0.0) return previous;
    if (trailAge(previous.w) >= printLife) return vec4(0.0);
    return vec4(previous.xyz + shiftAndTime.xyz, previous.w);
}
#endif

#if defined(SWIM_WAKES) && WATER_QUALITY > 0
vec4 waveSource(int slot) {
    if (stroke.w > 0.0 && slot == 1) return stroke;
    vec4 previous = texelFetch(colortex7, ivec2(slot - int(stroke.w > 0.0), 0), 0);
    if (previous.w <= 0.0 || trailAge(previous.w) >= waveLife) return vec4(0.0);
    return vec4(previous.xyz + shiftAndTime.xyz, previous.w);
}

vec4 waveField(vec2 position) {
    vec3 wave = vec3(0.0);
    float level = 0.0;
    float total = 0.0;
    for (int slot = 1; slot <= 8; ++slot) {
        vec4 source = waveSource(slot);
        if (source.w <= 0.0) break;
        vec2 delta = position - source.xz;
        float age = trailAge(source.w);
        float radius = 0.21 + 1.52 * age;
        float distance = length(delta);
        float front = distance - radius;
        if (front < -0.58 || front > 0.26) continue;
        float strength = smoothstep(0.0, 0.83, waveLife - age) * (1.0 - 0.38 * age);
        strength *= smoothstep(-0.58, -0.10, front) * (1.0 - smoothstep(0.02, 0.26, front));
        float phase = front * 15.6;
        wave += vec3(delta * (sin(phase) / max(0.12, distance)), cos(phase)) * strength;
        level += source.y * strength;
        total += strength;
    }
    return vec4(wave / max(1.0, total * 0.62), level / max(0.001, total));
}
#endif

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec4 result = vec4(0.0);
    if (pixel == ivec2(0)) result = nextState;
    else if (shiftAndTime.w >= 0.0) {
#ifdef FOOTPRINTS
        if (pixel.y > 0 && pixel.y <= 64) result = printCell(pixel);
#endif
#if defined(SWIM_WAKES) && WATER_QUALITY > 0
        if (nextState.z > 0.0) {
            if (pixel.y == 0 && pixel.x <= 8) result = waveSource(pixel.x);
            if (pixel.y >= 65) result = waveField((gl_FragCoord.xy - vec2(64.0, 129.0)) * 0.1);
        }
#endif
    }
    gl_FragData[0] = result;
}
