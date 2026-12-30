uniform float frameTimeCounter;

float cellSeed(vec2 cell) {
    vec3 folded = fract(cell.xyx * vec3(0.1317, 0.0973, 0.1181));
    folded += dot(folded, folded.zxy + 19.37);
    return fract((folded.x + folded.z) * folded.y);
}

float field(vec2 point) {
    vec2 cell = floor(point);
    vec2 blend = fract(point);
    blend = blend * blend * (3.0 - 2.0 * blend);
    float rowA = mix(cellSeed(cell), cellSeed(cell + vec2(1, 0)), blend.x);
    float rowB = mix(cellSeed(cell + vec2(0, 1)), cellSeed(cell + vec2(1, 1)), blend.x);
    return mix(rowA, rowB, blend.y);
}

float puddleCover(vec3 world, float film, float lowSpot) {
    vec2 plane = world.xz + floor(world.y + 0.015) * vec2(7.15, -4.35);
    float basin = field(plane * 0.32);
#if REFLECTION_QUALITY >= 2
    basin = basin * 0.72 + 0.28 * field(mat2(0.92, 1.31, -1.31, 0.92) * plane);
#endif
#if REFLECTION_QUALITY == 3
    basin += (field(plane * 4.3) - 0.5) * 0.09;
#endif
    float level = 1.02 - 0.45 * film - 0.082 * lowSpot;
    return film * smoothstep(level - 0.052, level + 0.071, basin);
}

vec2 rainRings(vec2 plane, float clock) {
    vec2 cell = floor(plane);
    float cycle = clock + cellSeed(cell);
    float age = fract(cycle);
    vec2 event = cell + floor(cycle) * vec2(5.0, 17.0);
    vec2 center = 0.32 + 0.36 * vec2(cellSeed(event + 2.8), cellSeed(event + 15.4));
    vec2 offset = fract(plane) - center;
    float radius = length(offset);
    float wave = radius - (0.025 + age * 0.264);
    float envelope = (1.0 - smoothstep(0.02, 0.087, abs(wave))) * (1.0 - smoothstep(0.27, 0.315, radius));
    envelope *= smoothstep(0.0, 0.09, age) * (1.0 - smoothstep(0.42, 1.0, age));
    return offset / max(radius, 0.015) * (sin(132.0 * wave) * envelope);
}

vec3 waveNormal(vec3 normal, vec3 world, float distanceToEye, float exposed) {
#if WATER_QUALITY > 0
    if (abs(normal.y) < 0.6) return normal;
    vec2 plane = world.xz;
    float clock = frameTimeCounter;
    vec2 waves = vec2(sin(dot(plane, vec2(1.7, 1.23)) + clock * 1.48), cos(dot(plane, vec2(-1.13, 2.37)) - clock * 1.19));
#if WATER_QUALITY >= 2
    waves += 0.53 * vec2(cos(plane.y * 5.7 + clock * 2.21 + waves.x), sin(plane.x * 4.3 - clock * 1.92 + waves.y));
#endif
#if WATER_QUALITY == 3
    waves += (vec2(field(plane * 3.25 + clock * 0.24), field(plane.yx * 3.7 - clock * 0.32)) - 0.5) * 0.72;
#endif
    normal.xz += waves * ((0.029 + 0.012 * stormCover()) * (1.0 - smoothstep(16.0, 86.0, distanceToEye)));
#ifdef RAIN_RIPPLES
    float impact = rainArea() * rainStrength * exposed * (1.0 - smoothstep(7.0, 23.0, distanceToEye));
    if (impact > 0.01) normal.xz += rainRings(plane * 1.19, clock * 1.26) * impact * 0.135;
#endif
#endif
    return normalize(normal);
}

vec3 waterFilmNormal(vec3 normal, vec3 world, float wet, float pool, float distanceToEye, out float runoff) {
    runoff = 0.0;
    vec3 tilted = normal;
#ifdef WALL_REFLECTION
    if (abs(normal.y) < 0.25 && distanceToEye < 36.0) {
        vec3 across = vec3(normal.z, 0.0, -normal.x);
        vec2 stripe = vec2(dot(world, across) * 6.1, world.y * 0.64);
        float film = field(stripe);
#if REFLECTION_QUALITY >= 2
        float trickle = field(stripe * vec2(2.4, 1.1) + vec2(3.7, frameTimeCounter * 0.82));
        film = mix(film, trickle, 0.38 * rainStrength);
#endif
        float strength = wet * (1.0 - smoothstep(18.0, 36.0, distanceToEye));
        runoff = smoothstep(0.34, 0.79, film) * strength;
        tilted += across * (film - 0.5) * strength * 0.108;
        tilted.y += runoff * 0.051;
    }
#endif
    if (pool > 0.02 && distanceToEye < 38.0) {
        vec2 contour = world.xz * 2.75;
        vec2 slope = vec2(field(contour), field(contour.yx + 7.82)) - 0.5;
        tilted.xz += slope * pool * (0.026 + 0.024 * rainStrength) * (1.0 - smoothstep(13.0, 38.0, distanceToEye));
    }
#ifdef RAIN_RIPPLES
    if (pool > 0.015 && rainStrength > 0.01 && distanceToEye < 20.0) {
        vec2 rings = rainRings(world.xz * 1.37, frameTimeCounter * 1.25);
#if REFLECTION_QUALITY == 3
        rings += rainRings(world.zx * 1.73 + 3.72, frameTimeCounter * 1.5).yx * 0.56;
#endif
        tilted.xz += rings * (0.105 * pool * rainStrength * (1.0 - smoothstep(7.0, 20.0, distanceToEye)));
    }
#endif
    return normalize(tilted);
}
