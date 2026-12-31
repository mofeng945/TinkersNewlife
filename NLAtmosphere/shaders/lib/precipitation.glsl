uniform vec3 sunPosition;
uniform mat4 gbufferModelViewInverse;

vec4 weatherStreak(vec4 original, vec4 texel) {
    vec2 size = vec2(textureSize(gtexture, 0));
    vec2 pixel = baseUV * size;
    float footprint = max(fwidth(pixel.x), 0.001);
    float blue = smoothstep(0.16, 0.37, (texel.b - max(texel.r, texel.g)) / max(0.001, texel.b));
    original.rgb += vec3(0.021, 0.032, 0.047) * texel.rgb;
    if (blue <= 0.0 || original.a <= 0.001) return original;

    float nearness = smoothstep(0.16, 1.08, gl_FragCoord.w);
    float stroke = texel.a;
    if (size.x > 1.0 && size.y > 1.0) {
        vec2 center = floor(pixel) + 0.5;
        vec2 local = pixel - center;
        float previous = textureLod(gtexture, (center - vec2(0.0, 1.0)) / size, 0.0).a;
        float next = textureLod(gtexture, (center + vec2(0.0, 1.0)) / size, 0.0).a;
        stroke = mix(stroke, local.y < 0.0 ? previous : next, abs(local.y));
        stroke *= mix(smoothstep(-0.50, 0.36, local.y), 1.0, smoothstep(0.0, 0.12, previous));
        stroke *= mix(1.0 - smoothstep(-0.36, 0.50, local.y), 1.0, smoothstep(0.0, 0.12, next));
        float seed = fract(center.x * 0.61803);
        float drift = 0.16 * sin(50.26548 * baseUV.y + 6.28318 * seed);
        float radius = clamp(footprint * (0.70 + 0.39 * seed), 0.055, 0.34);
        radius *= 0.45 + 0.55 * smoothstep(0.04, 0.85, stroke);
        float feather = min(0.25, 0.04 + 0.55 * footprint);
        float line = 1.0 - smoothstep(radius - feather, radius + feather, abs(local.x - drift));
        stroke *= line * mix(0.77, 1.0, seed);
    }

    float sun = (mat3(gbufferModelViewInverse) * sunPosition).y / max(0.001, length(sunPosition));
    float day = smoothstep(-0.21, 0.24, sun);
    float warm = smoothstep(0.30, 0.97, lightUV.x);
    float ambient = dot(original.rgb, vec3(0.20, 0.55, 0.25));
    vec3 tint = mix(vec3(0.028, 0.041, 0.057), vec3(0.235, 0.315, 0.40), day);
    tint += vec3(0.74, 0.89, 1.0) * (min(ambient, 0.32) * (0.18 + 0.55 * day));
    tint += vec3(0.16, 0.093, 0.038) * warm;
    float opacity = stroke * vertexTint.a * mix(0.57, 0.26, nearness) * RAIN_STREAK_OPACITY;
    return mix(original, vec4(tint, opacity), blue);
}
