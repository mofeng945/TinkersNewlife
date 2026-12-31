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

float puddleCover(vec3 world, float film, float lowSpot, float drainage) {
    vec2 plane = world.xz + floor(world.y + 0.015) * vec2(7.15, -4.35);
    float basin = field(plane * 0.41);
#if REFLECTION_QUALITY >= 2
    basin = basin * 0.67 + 0.33 * field(mat2(0.92, 1.31, -1.31, 0.92) * plane);
#endif
#if REFLECTION_QUALITY == 3
    basin += (field(plane * 5.4) - 0.5) * 0.125;
#endif
    float level = 0.955 - 0.432 * film - 0.055 * lowSpot + drainage - 0.25 * (PUDDLE_AMOUNT - 1.0);
    return film * smoothstep(level - 0.033, level + 0.059, basin);
}

vec3 rainRings(vec2 plane, float clock) {
    vec2 cell = floor(plane);
    float cycle = clock * (0.89 + 0.22 * cellSeed(cell + 23.4)) + cellSeed(cell);
    float age = fract(cycle);
    vec2 event = cell + floor(cycle) * vec2(5.0, 17.0);
    vec2 center = 0.31 + 0.38 * vec2(cellSeed(event + 2.8), cellSeed(event + 15.4));
    vec2 offset = fract(plane) - center;
    float radius = length(offset);
    float travel = 0.019 + 0.315 * age * (1.22 - 0.22 * age);
    float wave = radius - travel;
    if (wave > 0.043 || wave < -0.123 || radius > 0.31) return vec3(0.0);
    float envelope = smoothstep(0.0, 0.065, age) * (1.0 - smoothstep(0.35, 0.98, age));
    envelope *= (1.0 - smoothstep(0.266, 0.31, radius)) * (0.70 + 0.30 * cellSeed(event + 8.1));
    float width = 0.013 + 0.008 * age;
    float crest = 1.0 - smoothstep(0.0, width, abs(wave));
    float trough = 1.0 - smoothstep(0.0, width * 1.47, abs(wave + 0.022));
    float trailing = (1.0 - smoothstep(0.0, width, abs(wave + 0.057))) * smoothstep(0.12, 0.32, age);
    vec2 radial = offset / max(radius, 0.008);
    float arc = dot(radial, vec2(0.61, -0.79));
    float height = crest * (0.76 + 0.35 * arc) - trough * (0.65 - 0.32 * arc) + trailing * (0.38 - 0.21 * arc);
    float slope = sin(105.0 * (wave + 0.009)) * (1.0 - smoothstep(0.014, 0.078, abs(wave + 0.022)));
    return vec3(radial * slope, height) * envelope;
}

vec3 rainImpact(vec2 plane, float distanceToEye, float amount) {
#ifdef RAIN_RIPPLES
    float fade = 1.0 - smoothstep(4.0, 13.0, distanceToEye);
    if (fade * amount <= 0.001 || rainStrength <= 0.0) return vec3(0.0);
    vec3 rings = rainRings(plane * 1.12, frameTimeCounter * 1.23);
#if REFLECTION_QUALITY >= 2
    mat2 turn = mat2(0.80, 0.60, -0.60, 0.80);
    vec3 small = rainRings(turn * plane * 1.61 + 3.72, frameTimeCounter * 1.49);
    rings += vec3(transpose(turn) * small.xy, small.z) * 0.68;
#endif
    return rings * (RIPPLE_STRENGTH * amount * fade * rainStrength);
#else
    return vec3(0.0);
#endif
}

vec3 waveNormal(vec3 normal, vec3 world, float distanceToEye, float exposed, out float ripple) {
    ripple = 0.0;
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
    vec3 impact = rainImpact(plane, distanceToEye, rainArea() * exposed);
    normal.xz += impact.xy * 0.084;
    ripple = impact.z;
#endif
    return normalize(normal);
}

vec3 waterFilmNormal(vec3 normal, vec3 world, float wet, float pool, float distanceToEye, bool irrigated, float exposed, out float runoff, out float ripple) {
    runoff = 0.0;
    ripple = 0.0;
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
        if (!irrigated) {
            vec2 contour = world.xz * 2.75;
            vec2 slope = vec2(field(contour), field(contour.yx + 7.82)) - 0.5;
            tilted = mix(tilted, vec3(0.0, 1.0, 0.0), 0.94 * pool);
            tilted.xz += slope * pool * (0.024 + 0.018 * rainStrength) * (1.0 - smoothstep(13.0, 38.0, distanceToEye));
        }
        vec3 impact = rainImpact(world.xz, distanceToEye, pool * (irrigated ? rainArea() * exposed : 1.0));
        tilted.xz += impact.xy * 0.092;
        ripple = impact.z;
    }
    return normalize(tilted);
}

vec3 rainHighlight(vec3 surface, float ripple, float sunHeight, float localLight) {
    float day = daylight(sunHeight);
    vec3 sky = mix(vec3(0.036, 0.068, 0.115), vec3(0.36, 0.475, 0.585), day);
    sky += vec3(0.20, 0.117, 0.043) * localLight * localLight + 0.25 * lightning();
    float crest = clamp(ripple, 0.0, 1.0);
    float trough = clamp(-ripple, 0.0, 1.0);
    return surface * (1.0 - 0.51 * trough) + (sky + 0.12 * surface) * (0.45 * crest);
}
