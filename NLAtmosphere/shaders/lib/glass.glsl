void shadeGlass(int materialId, vec4 texel, vec3 irradiance, vec3 toEye, float distanceToEye,
                float wet, inout vec3 normal, inout vec3 diffuse, inout float opacity,
                out float roughness, out float strength) {
    if (dot(normal, toEye) < 0.0) normal = -normal;
    float grazing = 1.0 - clamp(dot(normal, toEye), 0.0, 1.0);
    bool clear = materialId == CLEAR_GLASS;
    bool known = clear || materialId == GLASS;
    float trim = clear ? smoothstep(0.12, 0.95, texel.a) : smoothstep(0.45, 0.64, texel.a);
    float bevel = 0.0;
#if SURFACE_DETAIL == 2
    vec2 extent = tileBounds.zw - tileBounds.xy;
    if (known && trim > 0.0 && all(greaterThan(extent * vec2(textureSize(gtexture, 0)), vec2(3.0)))) {
        vec2 uv = (baseUV - tileBounds.xy) / extent;
        vec2 margin = min(uv, 1.0 - uv);
        float edge = min(margin.x, margin.y);
        float litSide = margin.x < margin.y ? 1.0 - uv.x : 1.0 - uv.y;
        float fade = (1.0 - smoothstep(7.0, 19.0, distanceToEye)) * (1.0 - smoothstep(0.55, 0.94, grazing));
        float lip = 1.0 - smoothstep(0.002, 0.023, edge);
        float inset = 1.0 - smoothstep(0.002, 0.016, abs(edge - 0.056));
        bevel = trim * fade * (lip * (0.52 + 0.48 * litSide) + inset * (0.96 - 0.48 * litSide));
    }
#endif
    if (clear) {
        opacity = mix(0.115, 0.59, trim) + 0.15 * bevel;
        diffuse = mix(irradiance * vec3(0.064, 0.143, 0.178), diffuse * 0.76, trim);
    } else if (known) {
        float pale = smoothstep(0.66, 0.96, min(texel.r, min(texel.g, texel.b)));
        opacity *= 1.0 - 0.28 * pale * (1.0 - trim);
        diffuse *= 0.86 + 0.10 * trim;
    }
    diffuse += irradiance * vec3(0.47, 0.64, 0.70) * bevel * (clear ? 1.0 : 0.30 + 0.55 * peak(texel.rgb));
    roughness = mix(0.087, 0.166, trim) - 0.024 * wet;
    float fresnel = 0.16 + grazing * (0.18 + 0.40 * grazing * grazing);
    float coating = known ? (clear ? 1.0 : 0.88) : 0.56 * smoothstep(0.03, 0.28, opacity);
    strength = min(0.74, GLASS_REFLECTION * coating * (fresnel + 0.11 * wet + 0.12 * bevel));
}
