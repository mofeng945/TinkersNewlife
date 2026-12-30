vec3 linearColor(vec3 encoded) {
    vec3 positive = max(encoded, vec3(0.0));
    vec3 low = positive / 12.92;
    vec3 high = pow((positive + 0.055) / 1.055, vec3(2.4));
    return mix(low, high, greaterThan(positive, vec3(0.04045)));
}

vec3 lightAt(sampler2D lightTexture, vec2 lightUV) {
    return linearColor(texture(lightTexture, clamp(lightUV, 0.03125, 0.96875)).rgb);
}
