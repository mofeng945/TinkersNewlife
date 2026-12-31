#if PBR_SUPPORT == 2 || (PBR_SUPPORT == 1 && defined(MC_TEXTURE_FORMAT_LAB_PBR))
uniform sampler2D normals;
uniform sampler2D specular;

bool readMaterial(vec2 uv, vec3 position, inout vec3 normal, inout Response response,
                  out float occlusion, out float emission) {
    vec4 spec = texture(specular, uv);
    vec4 detail = texture(normals, uv);
    vec3 alongX = dFdx(position);
    vec3 alongY = dFdy(position);
    vec2 uvX = dFdx(uv);
    vec2 uvY = dFdy(uv);
    vec3 perpendicularX = cross(alongY, normal);
    vec3 perpendicularY = cross(normal, alongX);
    vec3 tangent = perpendicularX * uvX.x + perpendicularY * uvY.x;
    vec3 bitangent = perpendicularX * uvX.y + perpendicularY * uvY.y;
    float basisLength = max(dot(tangent, tangent), dot(bitangent, bitangent));
    vec2 slope = detail.rg * 2.0 - 1.0;
    float slopeSq = dot(slope, slope);
    occlusion = 1.0;
    if (slopeSq <= 1.001 && basisLength > 1e-18) {
        if (slopeSq > 0.00005) {
            vec3 tangentNormal = (slope.x * tangent + slope.y * bitangent) * inversesqrt(basisLength);
            normal = normalize(normal * sqrt(max(0.001, 1.0 - slopeSq)) + tangentNormal);
        }
        occlusion = mix(0.40, 1.0, detail.b);
#if (defined(NL_TERRAIN) || defined(NL_BLOCK_ENTITY)) && SURFACE_DETAIL == 2
        occlusion *= 0.85 + 0.15 * detail.a;
#endif
    }
    emission = spec.a < 0.998 ? spec.a : 0.0;
#ifdef MATERIAL_REFLECTION
    if (max(spec.r, spec.g) > 0.001) {
        bool conductor = spec.g >= 229.5 / 255.0;
        response.roughness = max(0.045, (1.0 - spec.r) * (1.0 - spec.r));
        response.baseReflectance = conductor ? 0.76 : spec.g;
        response.tint = conductor ? 0.91 : 0.04;
        response.strength = mix(0.12, conductor ? 0.91 : 0.64, 1.0 - response.roughness);
    }
#endif
    return (slopeSq <= 1.001 && (slopeSq > 0.00005 || min(detail.b, detail.a) < 0.995)) || max(spec.r, spec.g) > 0.001 || emission > 0.001;
}
#endif
