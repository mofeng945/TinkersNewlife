#include "/lib/trail_state.glsl"

#ifdef NL_PRINT_RECEIVER
void bootPrint(int sourceId, float up, inout vec3 albedo, inout vec3 normal) {
    if (sourceId != SNOW && sourceId != SAND && sourceId != MUD && sourceId != SOUL_EARTH) return;
    float rangeSq = dot(relativePos.xz, relativePos.xz);
    if (up < 0.96 || rangeSq >= 42.25 || !trailContinuous(cameraPosition - previousCameraPosition)) return;
    vec3 point = trailPosition(relativePos);
    ivec2 cell = ivec2(floor(point.xz * 4.0)) + ivec2(32, 33);
    if (cell.x < 0 || cell.x >= 64 || cell.y < 1 || cell.y > 64) return;
    vec4 stamp = texelFetch(colortex7, cell, 0);
    vec3 delta = point - stamp.xyz;
    if (stamp.w <= 0.0 || abs(delta.y) > (sourceId == SNOW ? 0.17 : 0.08) || dot(delta.xz, delta.xz) > 0.073) return;
    vec3 axis = texelFetch(colortex7, cell + ivec2(64, 0), 0).xyz;
    vec2 across = vec2(-axis.y, axis.x);
    vec2 local = vec2(dot(delta.xz, across), dot(delta.xz, axis.xy));
    local.x -= axis.z * local.y * 0.088;
    float toe = smoothstep(-0.09, 0.07, local.y);
    vec2 corner = abs(local) - vec2(0.040 + 0.027 * toe, 0.143);
    float edge = length(max(corner, vec2(0.0))) + min(max(corner.x, corner.y), 0.0) - 0.055;
    if (edge > 0.030) return;
    float pressure = (1.0 - smoothstep(-0.016, 0.008, edge)) * smoothstep(0.010, 0.037, abs(local.y + 0.061));
    float tread = smoothstep(0.22, 0.44, abs(fract((local.y + 0.26 * abs(local.x)) * 18.0) - 0.5));
    float rim = 1.0 - smoothstep(0.001, 0.020, abs(edge - 0.009));
    float fade = smoothstep(0.0, 4.9, printLife - trailAge(stamp.w)) * (1.0 - smoothstep(25.0, 42.25, rangeSq));
    float impression = pressure * (0.75 + 0.25 * tread);
    float depth = sourceId == SNOW ? 0.69 : (sourceId == SAND ? 0.62 : 0.72);
    albedo *= 1.0 + (0.21 * rim - depth * impression) * fade;
    vec2 slope = sign(local) * smoothstep(vec2(-0.035), vec2(0.04), corner);
    normal.xz -= (axis.xy * slope.y + across * slope.x) * (0.26 * fade * (pressure + 0.44 * rim));
    normal = normalize(normal);
}
#endif

#ifdef NL_WAKE_RECEIVER
float swimmingWake(inout vec3 normal) {
    if (abs(normal.y) < 0.62 || dot(relativePos.xz, relativePos.xz) > 27.04 || !trailContinuous(cameraPosition - previousCameraPosition)) return 0.0;
    vec3 point = trailPosition(relativePos);
    vec2 uv = (vec2(64.0, 129.0) + point.xz * 10.0 + normal.xz * 4.0) / vec2(trailSize);
    if (any(greaterThan(abs(point.xz), vec2(6.25)))) return 0.0;
    vec4 wave = textureLod(colortex7, uv, 0.0);
    if (dot(wave.xyz, wave.xyz) < 0.00001) return 0.0;
    float fade = 1.0 - smoothstep(0.47, 1.13, abs(point.y - wave.w));
    fade *= 1.0 - smoothstep(17.64, 27.04, dot(relativePos.xz, relativePos.xz));
    normal.xz += wave.xy * (0.174 * sign(normal.y) * fade);
    normal = normalize(normal);
    return clamp(wave.z * fade, -1.0, 1.0);
}
#endif
