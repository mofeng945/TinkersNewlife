#if SURFACE_DETAIL == 0
uniform sampler2D noisetex;
#endif
uniform ivec3 cameraPositionInt;

float furrowPockets(int sourceId, vec3 soilColor, float distanceToEye, inout float wet, inout vec3 normal) {
    vec2 local = vec2(cameraPositionInt.xz & 255) + fract(cameraPosition.xz) + relativePos.xz;
    float side = fract(local.x * 2.0) - 0.5;
    if (abs(side) >= 0.46) return 0.0;
    vec2 scale = 1.0 / vec2(textureSize(noisetex, 0));
    vec3 basin = textureLod(noisetex, (local * vec2(3.0, 2.0) + 0.5) * scale, 0.0).rgb - 0.5;
    vec3 clumps = textureLod(noisetex, (local * vec2(10.0, 7.0) + basin.gb + 0.5) * scale, 0.0).rgb - 0.5;
    vec3 grit = textureLod(noisetex, (local * vec2(23.0, 19.0) + 0.5) * scale, 0.0).rgb - 0.5;
    float offset = side + 0.31 * basin.g + 0.17 * clumps.g + 0.046 * grit.g;
    float soil = dot(soilColor, vec3(0.26, 0.62, 0.12)) * (sourceId == WET_FIELD ? 1.0 : 0.46);
    float clod = smoothstep(0.12, 0.25, soil);
    float bank = smoothstep(0.015, 0.39, abs(offset)) * (0.36 + 0.32 * basin.b);
    float bed = bank + 0.125 * clod - 0.46 * basin.r - 0.40 * clumps.r - 0.17 * grit.r;
    float moisture = float(sourceId - DRY_FIELD) * (1.0 / 7.0);
    float depth = 0.29 * moisture - 0.165 + 0.15 * (PUDDLE_AMOUNT - 1.0) - bed;
    float fade = (1.0 - smoothstep(0.27, 0.46, abs(side))) * (1.0 - smoothstep(12.0, 28.0, distanceToEye));
    fade *= smoothstep(0.0, 0.69, moisture);
    float damp = smoothstep(-0.25, 0.09, depth) * fade;
    float water = smoothstep(-0.055, 0.185, depth) * fade * (1.0 - 0.72 * clod);
    wet = max(wet, damp);
    normal.xz = mix(normal.xz, 0.043 * clumps.gb + 0.013 * grit.gb, 0.97 * water);
    return water;
}

vec3 furrowLight(vec3 mud, vec3 normal, vec3 toEye, vec3 toLight, float openAir, float direct, float pool, out float strength) {
    float grazing = 1.0 - clamp(dot(normal, toEye), 0.0, 1.0);
    float edge = grazing * grazing;
    float film = pool * (0.44 + 0.56 * pool);
    strength = film * (0.033 + 0.29 * edge * grazing);
    vec3 sky = linearColor(mix(fogColor, skyColor, 0.36 * (1.0 - grazing)));
    float glint = max(0.0, dot(reflect(-toEye, normal), toLight));
    float sheen = film * openAir * (0.046 + 0.22 * edge * grazing);
    vec3 surface = mix(mud, sky * vec3(1.0, 0.91, 0.78), sheen);
    return surface + vec3(1.0, 0.87, 0.72) * (direct * film * 0.49 * pow(glint, 112.0));
}
