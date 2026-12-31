#ifndef NL_SKY_RESOLVE
uniform vec3 cameraPosition;
uniform ivec2 eyeBrightnessSmooth;
#endif
uniform ivec3 cameraPositionInt;
uniform float nlClimate;
uniform int moonPhase;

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
#if defined(AURORA) && !defined(NL_MINING)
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

#if CLOUDS > 0
uniform sampler2D noisetex;

vec3 vaporNoise(vec2 point) {
    vec2 blend = fract(point);
    vec2 pixel = floor(point) + blend * blend * (3.0 - 2.0 * blend);
    return textureLod(noisetex, (pixel + 0.5) / vec2(textureSize(noisetex, 0)), 0.0).rgb;
}
#endif

#ifdef NL_NATURAL_SKY
#include "/lib/day_clouds.glsl"
#else
vec3 cloudDeck(vec3 air, vec3 direction, vec3 sunDir) {
#if CLOUDS > 0
    float altitude = cameraPosition.y;
#if defined(NL_MINING)
    altitude -= 189.0;
#endif
    float horizonDip = 0.018 + 0.205 * smoothstep(62.0, 208.0, altitude);
    float elevation = direction.y + horizonDip;
    if (elevation <= 0.0) return air;
    float day = daylight(sunDir.y);
    float dusk = goldenHour(sunDir.y);
    float rain = stormCover();
    float cloudHeight = direction.y + horizonDip * (1.0 - smoothstep(0.0, 0.65, elevation));
    vec2 plane = direction.xz / (cloudHeight + 0.092);
    vec2 wind = frameTimeCounter * vec2(0.0065, 0.0014);
    vec2 point = 2.13 * plane + cameraPosition.xz * 0.0072 + wind;
    mat2 rotate = mat2(1.68, 1.21, -1.21, 1.68);
    vec3 broad = vaporNoise(point * 0.52 + vec2(8.9, 2.3));
    point += 0.85 * (broad.gb - 0.5);
    vec3 puffs = vaporNoise(point);
    vec2 detail = rotate * point + vec2(4.32, 1.93) - wind * 0.46;
    vec3 lobes = vaporNoise(detail);
    float body = broad.r * 0.41 + puffs.r * 0.36 + lobes.g * 0.23;
    float low = puffs.r;
#if CLOUDS == 2
    vec2 folds = rotate * detail + 0.42 * lobes.rb + 3.7;
    vec3 billows = vaporNoise(folds);
    vec2 wisps = rotate * folds + 0.65 * billows.gb + 9.3;
    float fine = vaporNoise(wisps).g;
    float fringe = vaporNoise(rotate * wisps).b;
    float haze = smoothstep(0.09, 0.44, direction.y);
    float threads = mix(0.5, vaporNoise(rotate * rotate * wisps - 5.7).r, haze);
    body = body * 0.715 + 0.123 * billows.r + 0.078 * fine + 0.051 * fringe + 0.033 * threads;
#endif
    float depth = body - (0.516 - 0.235 * rain);
    float horizonFade = smoothstep(0.0, 0.24, elevation);
    float opacity = smoothstep(-0.034, 0.071, depth) * horizonFade;
    float thin = 1.0 - smoothstep(-0.023, 0.168, depth);
    float facing = max(dot(direction, sunDir), 0.0);
    float silver = thin * thin * (0.19 + 2.53 * pow(facing, 12.0));
    float light = 0.44 * thin + 0.38 * (1.0 - low);
#if CLOUDS == 2
    vec2 toward = (sunDir.xz - 0.49 * direction.xz) * 0.27;
    float blocker = vaporNoise(point + toward).r;
    float ridge = vaporNoise(detail + rotate * toward * 0.67).g;
    light = clamp(light + (low - blocker) * 1.04 + (lobes.g - ridge) * 0.69 + 0.19 * billows.r + 0.09 * fine, 0.0, 1.0);
#endif
    vec3 shadow = mix(vec3(0.005, 0.011, 0.027), vec3(0.23, 0.335, 0.485), day);
    vec3 glow = mix(vec3(0.026, 0.044, 0.084), vec3(1.24, 1.25, 1.19), day);
    shadow = mix(shadow, vec3(0.19, 0.12, 0.18), dusk * 0.90);
    glow = mix(glow, vec3(1.83, 0.605, 0.223), dusk);
    vec3 cloud = mix(shadow, glow, light) + silver * sunTint(sunDir.y) * day;
    cloud += vec3(0.017, 0.038, 0.083) * (1.0 - day) * pow(max(0.0, dot(direction, -sunDir)), 12.0) * thin;
    vec3 storm = mix(vec3(0.004, 0.009, 0.019), vec3(0.073, 0.119, 0.173), day);
    storm *= 0.54 + light * 1.67 + thin * 0.47 + facing * 0.36;
    cloud = mix(cloud, storm, rain) + lightning() * (0.21 + 0.42 * thin) * vec3(0.68, 0.82, 1.0);
    air = mix(air, cloud, opacity * (0.77 + 0.19 * smoothstep(0.08, 0.24, depth)));
#endif
    return air;
}
#endif

vec3 lunarDisc(vec3 ray, vec3 center) {
    float alignment = dot(ray, center);
    if (alignment < 0.9986) return vec3(0.0);
    vec3 east = normalize(cross(center, vec3(0.0, 0.0, 1.0)));
    vec3 north = cross(east, center);
    vec2 disc = vec2(dot(ray, east), dot(ray, north)) * 24.0;
    float radiusSq = dot(disc, disc);
    float phase = float(moonPhase) * 0.78539816;
    float facing = sqrt(max(0.0, 1.0 - radiusSq));
    float lit = smoothstep(-0.065, 0.065, facing * cos(phase) + disc.x * sin(phase));
    float surface = 0.64 + 0.20 * facing + 0.36 * skyField(disc * 4.6);
    return vec3(0.80, 1.07, 1.36) * surface * (0.045 + lit) * (1.0 - smoothstep(0.94, 1.035, radiusSq));
}

vec3 overworldSky(vec3 air, vec3 direction, vec3 sunDir) {
    if (isEyeInWater != 0 || direction.y <= -0.36) return air;
    float night = 1.0 - smoothstep(-0.33, -0.066, sunDir.y);
    float clear = 1.0 - stormCover();
    float clearNight = night * clear;
    if (clearNight > 0.01) {
        air += starLayer(direction, 71.0, 0.84) * clearNight * 0.37 * smoothstep(0.0, 0.17, direction.y);
        air += northernLights(direction, night);
    }
    float alignment = dot(direction, sunDir);
#ifdef NL_NATURAL_SKY
    float sunDisc = smoothstep(0.99883, 0.99907, alignment);
#else
    float sunDisc = smoothstep(0.99932, 0.99948, alignment);
#endif
    float corona = exp2(-max(0.0, 1.0 - alignment) * 254.0);
    float moonHalo = pow(max(0.0, -alignment), 82.0);
    float haloVisibility = smoothstep(-0.36, 0.015, direction.y);
    float sunVisibility = smoothstep(-0.18, -0.025, sunDir.y);
    float moonVisibility = smoothstep(-0.18, -0.025, -sunDir.y);
#ifdef NL_NATURAL_SKY
    corona *= SUN_GLOW * (1.04 + 0.23 * goldenHour(sunDir.y));
    air += (vec3(8.7, 8.45, 7.93) * sunDisc * clear * sunVisibility + sunTint(sunDir.y) * corona * 0.97 * haloVisibility) * clear;
#else
    air += (vec3(4.25, 3.61, 2.54) * sunDisc * clear * sunVisibility + sunTint(sunDir.y) * corona * 0.97 * haloVisibility) * clear;
#endif
    air += (vec3(0.032, 0.061, 0.127) * moonHalo * haloVisibility + lunarDisc(direction, -sunDir) * moonVisibility) * clear;
    return cloudDeck(air, direction, sunDir);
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
