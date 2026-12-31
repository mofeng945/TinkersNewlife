vec3 moltenSurface(vec3 base, vec3 texel, vec3 face) {
    float temperature = texel.g + 0.24 * (texel.r - 0.82);
    float plate = 0.0;
#if SURFACE_DETAIL == 2
    float nearField = 1.0 - smoothstep(144.0, 1296.0, dot(relativePos, relativePos));
    if (nearField > 0.0) {
        vec2 size = vec2(textureSize(noisetex, 0));
        vec3 anchor = mod(cameraPosition, size.x) + relativePos;
        vec2 flow = anchor.xz + vec2(1.0, -1.0) * anchor.y;
        vec2 drift = vec2(1.0, -1.0);
        if (abs(face.y) < 0.6) {
            flow = vec2(anchor.x + anchor.z, anchor.y * 0.5);
            drift = vec2(0.0, 6.0);
        }
        vec2 coord = (flow + 0.5) / size + drift * (frameTimeCounter / 3600.0);
        vec2 folds = textureLod(noisetex, coord, 0.0).rg - 0.5;
        plate = nearField * dot(folds, vec2(0.39, 0.15));
        temperature += plate;
    }
#endif
    float hot = smoothstep(0.14, 0.64, temperature);
    float seam = smoothstep(0.47, 0.74, temperature);
    vec3 energy = mix(vec3(0.78, 0.69, 0.64), vec3(2.73, 2.73, 2.27), hot);
    vec3 core = base * energy + vec3(0.55, 0.46, 0.095) * seam * seam;
    return core * ((1.0 + plate) * LAVA_INTENSITY);
}
