vec3 cloudDeck(vec3 air, vec3 direction, vec3 sunDir) {
#if CLOUDS > 0
    float highland = smoothstep(112.0, 224.0, cameraPosition.y);
    float dip = 0.016 + 0.043 * highland;
    float elevation = direction.y + dip;
    if (elevation <= 0.0) return air;
    float day = daylight(sunDir.y);
    float dusk = goldenHour(sunDir.y) * smoothstep(-0.20, -0.018, sunDir.y);
    float storm = stormCover();
    vec2 wind = cloudWind();
    vec2 base = cloudPlane(cameraPosition, direction) + wind;
    vec3 broad = cloudMass(base);
    vec3 lower = vaporNoise(base);
    mat2 turn = mat2(1.57, 1.12, -1.12, 1.57);
    vec2 detail = turn * base + vec2(4.32, 1.93) - wind * 0.35;
#if CLOUDS == 1
    detail = turn * detail + 0.64 * lower.gb;
#endif
    vec3 lobes = vaporNoise(detail);
    float body = broad.r * 0.32 + lower.r * 0.44 + lobes.g * 0.24;
    float crown = body + 0.12 * (lobes.b - 0.5);
    float slope = 0.23 * (lobes.b - lower.b);
#if CLOUDS == 2
    vec2 top = base + direction.xz * (0.245 / (elevation + 0.17)) + (lower.gb - 0.5) * 0.22;
    vec3 upper = vaporNoise(top);
    vec2 folds = turn * detail * 1.32 + lobes.rb * 0.76 + 3.7;
    vec3 billow = vaporNoise(folds);
    vec2 fringePoint = turn * folds * 1.23 + billow.gb * 0.77 + 9.3;
    vec3 fringe = vaporNoise(fringePoint);
    float wisps = vaporNoise(turn * fringePoint + 0.45 * fringe.rb).b;
    float resolved = smoothstep(0.08, 0.39, elevation);
    float contour = (billow.r - 0.5) * 0.155 + ((fringe.g - 0.5) * 0.091 + (wisps - 0.5) * 0.059) * resolved;
    body += contour;
    crown = 0.32 * broad.r + 0.44 * upper.r + 0.24 * lobes.g + 0.77 * contour;
    vec2 toward = (sunDir.xz - direction.xz * sunDir.y) * 0.29;
    float blocker = vaporNoise(top + toward).r;
    float ridge = vaporNoise(detail + turn * toward * 0.72).g;
    slope = 0.95 * (upper.r - blocker) + 0.64 * (lobes.g - ridge) + 0.43 * (upper.r - lower.r) + 0.73 * contour;
#endif
    float fill = 0.543 + 0.072 * highland * (1.0 - storm) - 0.23 * storm;
    float thickness = max(body, crown - 0.019) - fill;
    float edge = smoothstep(-0.047, 0.082, thickness);
    float opacity = edge * smoothstep(0.0, 0.202, elevation) * (1.0 - 0.44 * highland * (1.0 - storm));
    if (opacity < 0.001) return air;
    float rim = 1.0 - smoothstep(-0.036, 0.151, thickness);
    float facing = clamp(dot(direction, sunDir), 0.0, 1.0);
    float forward = facing * facing / (1.0 + 13.0 * (1.0 - facing));
    float light = smoothstep(-0.12, 0.99, 0.29 + slope + 0.39 * rim + 0.64 * (crown - body));
    vec3 shade = mix(vec3(0.005, 0.010, 0.025), vec3(0.186, 0.268, 0.435), day);
    vec3 lit = mix(vec3(0.034, 0.049, 0.089), vec3(1.62, 1.54, 1.40), day);
    shade = mix(shade, vec3(0.198, 0.168, 0.279), dusk);
    lit = mix(lit, vec3(1.24, 0.809, 0.754), dusk);
    vec3 cloud = mix(shade, lit, light);
    float rimLight = rim * (0.122 + 1.73 * forward) + forward * (0.22 + 0.44 * dusk);
    cloud += mix(vec3(1.0), vec3(1.0, 0.72, 0.58), dusk) * (SUN_GLOW * rimLight * smoothstep(-0.12, 0.11, sunDir.y));
    cloud += vec3(0.017, 0.038, 0.083) * (1.0 - day) * pow(max(0.0, dot(direction, -sunDir)), 12.0) * rim;
    vec3 rain = mix(vec3(0.004, 0.009, 0.019), vec3(0.073, 0.119, 0.173), day);
    rain *= 0.55 + 1.51 * light + rim * 0.52 + facing * 0.36;
    cloud = mix(cloud, rain, storm) + lightning() * (0.21 + 0.42 * rim) * vec3(0.68, 0.82, 1.0);
    air = mix(air, cloud, opacity * (0.67 + 0.30 * smoothstep(0.025, 0.23, thickness)));
#endif
    return air;
}
