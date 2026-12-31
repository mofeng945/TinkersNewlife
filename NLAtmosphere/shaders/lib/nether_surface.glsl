void netherSurface(int materialId, vec3 texel, inout Response response, inout float glow) {
    if (materialId == MAGMA_CRUST || materialId == SOUL_MAGMA) {
        float heat = materialId == MAGMA_CRUST ? texel.r - texel.b : texel.g - texel.r;
        glow = 1.46 * smoothstep(0.36, 0.69, heat);
    } else if (materialId == WEEPING_GLASS) {
        glow = 0.84 * smoothstep(0.20, 0.72, texel.b - texel.g);
    } else if (materialId == SOUL_LAMP) {
        glow = smoothstep(0.45, 0.81, min(texel.g, texel.b));
    } else if (materialId == SOUL_RUBY) {
        glow = 0.68 * smoothstep(0.20, 0.54, texel.g - texel.r) * smoothstep(0.20, 0.64, texel.g);
    }
#ifdef MATERIAL_REFLECTION
    if (materialId == CUT_BASALT) response = Response(0.47, 0.086, 0.34, 0.18, 0.42);
    if (materialId == BLACKSTONE) response = Response(0.61, 0.094, 0.34, 0.23, 0.64);
    if (materialId == CUT_BLACKSTONE) response = Response(0.40, 0.115, 0.39, 0.23, 0.46);
    if (materialId == WEEPING_GLASS) response = Response(0.32, 0.145, 0.54, 0.70, 0.19);
    if (materialId == NETHER_ALLOY) response = Response(0.32, 0.62, 0.67, 0.94, 0.42);
    if (materialId == DEBRIS || materialId == GILDED || materialId == QUARTZ_VEIN || materialId == SOUL_RUBY) {
        float vein;
        if (materialId == GILDED) vein = smoothstep(0.35, 0.71, texel.r) * smoothstep(0.05, 0.19, texel.g - texel.b);
        else if (materialId == QUARTZ_VEIN) vein = smoothstep(0.28, 0.68, min(texel.g, texel.b));
        else if (materialId == DEBRIS) vein = smoothstep(0.22, 0.54, texel.g);
        else vein = smoothstep(0.20, 0.54, abs(texel.r - texel.g));
        bool mineral = materialId == QUARTZ_VEIN || materialId == SOUL_RUBY;
        float rough = materialId == DEBRIS ? 0.39 : (mineral ? 0.24 : 0.29);
        response.roughness = mix(0.83, rough, vein);
        response.baseReflectance = mix(0.04, mineral ? 0.17 : 0.67, vein);
        response.strength = mix(0.14, mineral ? 0.57 : 0.72, vein);
        response.tint = mineral ? 0.54 : 0.93;
    }
#endif
}

vec3 netherEmission(int materialId, vec3 base, vec3 emission) {
    if (materialId == SOUL_FLAME) {
        float flame = smoothstep(0.045, 0.24, min(base.g, base.b));
        return mix(base * 0.67, emission * vec3(0.55, 1.09, 1.28), flame);
    }
    if (materialId == LUMINOUS_FUNGUS) return emission * vec3(0.92, 1.13, 1.12) + 0.10 * base.g;
    if (materialId == GLOWSTONE) return emission * vec3(1.02, 0.95, 0.61);
    return emission;
}
