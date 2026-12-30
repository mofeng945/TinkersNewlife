uniform vec3 cameraPosition;
uniform ivec3 cameraPositionInt;
uniform float nlClimate;
uniform ivec2 eyeBrightnessSmooth;

float skyField(vec2 point) {
    mat2 turn = mat2(1.73, 1.14, -1.14, 1.73);
    float value = field(point) * 0.56;
    point = turn * point + 5.31;
    value += field(point) * 0.29;
    return value + 0.15 * field(turn * point - 7.29);
}

vec3 starLayer(vec3 direction, float frequency, float density) {
    vec3 cube = direction * frequency;
    vec3 cell = floor(cube);
    vec2 key = cell.xy + cell.z * vec2(31.0, -17.0);
    float seed = cellSeed(key);
    if (seed < density) return vec3(0.0);
    vec3 center = 0.31 + 0.38 * vec3(cellSeed(key + 3.1), cellSeed(key - 5.1), cellSeed(key + 13.7));
    vec3 delta = fract(cube) - center;
    float distanceSq = dot(delta, delta);
    float intensity = exp2(-distanceSq * 98.0) + 0.058 * exp2(-distanceSq * 32.0);
    vec3 hue = mix(vec3(0.45, 0.68, 1.0), vec3(1.0, 0.78, 0.51), center.z);
    return hue * intensity * smoothstep(density, 1.0, seed);
}

vec3 northernLights(vec3 direction, float night) {
#ifdef AURORA
    float cold = 1.0 - smoothstep(0.06, 0.47, nlClimate);
    float latitude = smoothstep(3200.0, 8700.0, abs(float(cameraPositionInt.z)));
    float visibility = night * max(cold, latitude) * (1.0 - smoothstep(0.005, 0.56, rainStrength));
    visibility *= smoothstep(194.0, 236.0, float(eyeBrightnessSmooth.y)) * (1.0 - nlSubmersion);
    visibility *= smoothstep(0.01, 0.14, direction.y) * (1.0 - smoothstep(0.64, 0.94, direction.y));
    if (visibility < 0.002 || isEyeInWater != 0) return vec3(0.0);
    vec2 compass = normalize(direction.xz);
    float clock = frameTimeCounter * 0.069;
    float bend = field(compass * 3.7 + vec2(clock, -clock * 0.5));
    float base = 0.09 + 0.28 * bend + 0.038 * sin(compass.x * 15.0 + clock);
    float height = direction.y - base;
    float ribbon = smoothstep(-0.034, 0.021, height) * exp2(-max(0.0, height) * 9.7);
    float echo = smoothstep(0.112, 0.17, height) * exp2(-max(0.0, height - 0.17) * 12.0);
    vec2 strand = compass * 94.0 + clock * vec2(1.7, -1.2) + height * 2.3;
    float fibers = 0.34 + 0.46 * field(strand) + 0.20 * field(strand * 2.14);
    float pulse = 0.57 + 0.43 * field(compass * 5.1 - clock * 0.51);
    vec3 tint = mix(vec3(0.012, 0.32, 0.112), vec3(0.013, 0.18, 0.275), smoothstep(0.0, 0.15, height));
    tint = mix(tint, vec3(0.165, 0.036, 0.27), smoothstep(0.13, 0.31, height));
    return visibility * pulse * (tint * (ribbon + 0.46 * echo) * fibers + vec3(0.002, 0.014, 0.015) * exp2(-abs(height) * 4.0));
#else
    return vec3(0.0);
#endif
}

vec3 overworldSky(vec3 air, vec3 direction, vec3 sunDir) {
    if (direction.y < 0.0 || isEyeInWater != 0) return air;
    float night = 1.0 - smoothstep(-0.33, -0.066, sunDir.y);
    float clearNight = night * (1.0 - stormCover());
    if (clearNight > 0.01) {
        air += starLayer(direction, 71.0, 0.84) * clearNight * 0.27;
        air += northernLights(direction, night);
    }
    float sunDisc = smoothstep(0.99908, 0.99982, dot(direction, sunDir));
    float moonHalo = pow(max(0.0, dot(direction, -sunDir)), 95.0);
    air += vec3(1.22, 0.95, 0.57) * sunDisc * (1.0 - stormCover());
    air += vec3(0.030, 0.052, 0.098) * moonHalo * clearNight;
#if CLOUDS > 0
    vec2 drift = direction.xz / (direction.y + 0.12) * 1.6 + cameraPosition.xz * 0.002;
    drift += frameTimeCounter * vec2(0.005, 0.001);
#if CLOUDS == 2
    float vapor = skyField(drift + field(drift * 0.57) * 1.3);
#else
    float vapor = field(drift);
#endif
    float opacity = smoothstep(0.51 - rainStrength * 0.22, 0.86, vapor) * smoothstep(0.015, 0.17, direction.y);
    vec3 cloud = mix(vec3(0.023, 0.034, 0.059), vec3(0.92, 0.95, 0.99), daylight(sunDir.y));
    cloud *= 1.0 - stormCover() * (0.41 + 0.29 * vapor);
    cloud += lightning() * vec3(0.22, 0.26, 0.34);
    air = mix(air, cloud, opacity * (0.23 + 0.52 * stormCover()));
#endif
    return air;
}

vec3 deepField(vec3 direction) {
    vec2 plane = direction.xy * vec2(2.9, 4.9) + direction.z * vec2(1.6, -1.28);
    float veil = skyField(plane + 3.0);
    float knots = skyField(plane * 2.7 + vec2(veil * 1.7, -veil * 2.9));
    float band = exp2(-abs(direction.y + direction.x * 0.29 + 0.43 * (veil - 0.54)) * 5.3);
    vec3 gas = mix(vec3(0.113, 0.023, 0.22), vec3(0.029, 0.127, 0.195), smoothstep(0.36, 0.77, knots));
    vec3 sky = vec3(0.0025, 0.0012, 0.009) + gas * (0.13 + 0.87 * band) * veil * veil;
    sky += vec3(0.091, 0.019, 0.107) * band * smoothstep(0.42, 0.84, knots);
    sky += starLayer(direction, 61.0, 0.73) * 1.8 + starLayer(direction, 118.0, 0.65) * 0.47;
    return sky;
}

vec3 endSky(vec3 direction) {
#ifdef END_BLACK_HOLE
    vec3 center = normalize(vec3(-0.41, 0.35, -0.88) + 0.0017 * sin(cameraPosition * 0.011));
    float forward = dot(direction, center);
    if (forward < 0.89) return deepField(direction);
    vec3 across = normalize(cross(center, vec3(0.0, 1.0, 0.0)));
    vec3 vertical = cross(across, center);
    vec2 plane = vec2(dot(direction, across), dot(direction, vertical)) / forward;
    plane = mat2(0.975, -0.222, 0.222, 0.975) * plane;
    float radius = length(plane);
    float lens = exp2(-abs(radius - 0.10) * 18.0) * smoothstep(0.085, 0.145, radius);
    vec3 sky = deepField(normalize(direction + 0.56 * lens * (direction - center)));
    float core = smoothstep(0.073, 0.077, radius);
    float orbit = length(vec2(plane.x, plane.y * 4.6));
    float angle = atan(plane.y * 4.6, plane.x + 0.00001);
    float clock = frameTimeCounter * 0.14;
    float spiral = 0.84 + 0.16 * sin(orbit * 135.0 - 3.0 * angle + clock * 2.0 + sin(angle + clock));
    float disk = smoothstep(0.083, 0.105, orbit) * (1.0 - smoothstep(0.13, 0.34, orbit));
    disk *= mix(core, 1.0, 1.0 - smoothstep(-0.012, 0.012, plane.y));
    float arcRadius = length(vec2(plane.x, (plane.y - 0.007) * 0.89));
    float arc = exp2(-abs(arcRadius - 0.094) * 116.0) * (0.4 + 0.6 * smoothstep(-0.02, 0.024, plane.y));
    float rim = exp2(-abs(radius - 0.078) * 260.0);
    float halo = exp2(-abs(radius - 0.087) * 23.0);
    vec3 plasma = mix(vec3(1.0, 0.50, 0.174), vec3(0.355, 0.15, 0.94), smoothstep(0.095, 0.29, orbit));
    plasma = mix(plasma, vec3(0.115, 0.69, 1.0), smoothstep(0.01, 0.24, plane.x) * 0.70);
    vec3 radiance = plasma * disk * spiral * (1.04 - 1.32 * plane.x);
    radiance += core * (vec3(0.85, 0.66, 1.0) * rim + vec3(0.97, 0.43, 0.19) * arc + vec3(0.16, 0.051, 0.29) * halo);
    return sky * core + DISK_INTENSITY * radiance * (1.0 - smoothstep(0.33, 0.47, radius));
#else
    return deepField(direction);
#endif
}
