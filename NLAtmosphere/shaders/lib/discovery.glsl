void discoveryMarks(int sourceId, vec3 face, float footprint, inout vec3 albedo, inout vec3 normal) {
    float fade = (1.0 - smoothstep(0.021, 0.062, footprint)) * (1.0 - smoothstep(100.0, 484.0, dot(relativePos, relativePos)));
    if (fade <= 0.0) return;
    vec3 axis = abs(face.y) > 0.70 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);
    vec3 across = normalize(cross(face, axis));
    vec3 along = cross(across, face);
    vec2 size = vec2(textureSize(noisetex, 0));
    vec3 position = mod(cameraPosition, size.x) + relativePos;
    vec2 plane = vec2(dot(position, across), dot(position, along));
    plane += mod(floor(dot(position, face) + 0.5) * vec2(13.0, 29.0), size);
    vec2 cells = plane * 2.0;
    vec3 seed = texelFetch(noisetex, ivec2(mod(floor(plane), size)), 0).rgb;
    vec2 quadrant = floor(fract(plane) * 2.0);
    bool primary = all(equal(quadrant, step(vec2(0.5), seed.xy)));
    seed = fract(seed * vec3(5.83, 4.73, 2.67) + quadrant.x * vec3(0.34, 0.53, 0.23) + quadrant.y * vec3(0.67, 0.24, 0.54));
    float presence = primary ? 1.0 : smoothstep(0.51, 0.80, seed.z);
    vec3 patchwork = textureLod(noisetex, (plane * 6.0 + 0.5) / size, 0.0).rgb;
    vec3 grit = textureLod(noisetex, (plane * 29.0 + 0.5) / size, 0.0).rgb - 0.5;
    vec2 delta = fract(cells) - 0.5 - (seed.xy - 0.5) * 0.49;
    float chipped = (grit.x * 0.080 + (patchwork.g - 0.5) * 0.073) * (1.0 - smoothstep(0.012, 0.042, footprint));
    float softness = 0.020 + 1.05 * footprint;
    vec3 pigment;
    vec2 bend;
    if (sourceId <= INFESTED_WOOD) {
        vec2 offset = vec2(0.12, (seed.x - 0.5) * 0.32) * sign(seed.y - 0.5);
        vec2 opening = delta * vec2(0.86, 1.12);
        vec2 notch = opening - offset;
        float radius = primary ? 0.093 + 0.046 * seed.z : 0.050 + 0.040 * seed.y;
        float edge = min(length(opening) - radius, length(notch) - 0.048) + chipped;
        float hollow = 1.0 - smoothstep(-softness, softness, edge);
        float lip = 1.0 - smoothstep(0.0, 0.071 + softness, abs(edge - 0.037));
        float stain = smoothstep(0.42, 0.83, patchwork.r + 0.45 * grit.z);
        pigment = albedo * (1.0 - vec3(0.27, 0.38, 0.51) * stain);
        pigment *= (1.0 + lip * presence * (0.27 - 1.65 * delta.y)) * (1.0 - 0.925 * presence * hollow);
        bend = -delta * (2.45 * lip);
    } else {
        vec2 direction = normalize(vec2(1.0, 1.56 * (seed.x - 0.5)));
        vec2 crosscut = vec2(-direction.y, direction.x);
        vec2 shard = vec2(dot(delta, direction), dot(delta, crosscut));
        float width = primary ? 0.15 + 0.065 * seed.z : 0.094 + 0.035 * seed.x;
        float edge = max(abs(shard.x) - width, abs(shard.y) + 0.26 * shard.x - 0.078) + chipped;
        float fragment = 1.0 - smoothstep(-softness, softness, edge);
        float groove = 1.0 - smoothstep(0.0, 0.045 + softness, abs(edge - 0.030));
        float scrape = abs(abs(shard.y + 0.12 + 0.4 * chipped) - 0.038);
        float striae = (1.0 - smoothstep(0.004, 0.021 + footprint, scrape)) * (1.0 - smoothstep(0.075, 0.27, abs(shard.x)));
        float dust = smoothstep(0.58, 0.85, patchwork.b + 0.52 * grit.z);
        pigment = albedo * (1.0 - vec3(0.09, 0.20, 0.33) * dust - presence * (0.44 * groove + 0.23 * striae));
        vec3 clay = mix(vec3(0.41, 0.136, 0.059), vec3(0.91, 0.68, 0.37), smoothstep(0.37, 0.74, seed.y));
        pigment = mix(pigment, clay * (0.16 + 0.89 * peak(albedo) + 0.14 * grit.y), 0.74 * presence * fragment);
        bend = crosscut * (0.17 * groove * sign(shard.y) - 0.063 * striae);
    }
    albedo = mix(albedo, pigment, fade);
    normal = normalize(normal + (across * bend.x + along * bend.y) * (fade * presence));
}
