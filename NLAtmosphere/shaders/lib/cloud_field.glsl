uniform sampler2D noisetex;

vec3 vaporNoise(vec2 point) {
    vec2 blend = fract(point);
    vec2 pixel = floor(point) + blend * blend * (3.0 - 2.0 * blend);
    return textureLod(noisetex, (pixel + 0.5) / vec2(textureSize(noisetex, 0)), 0.0).rgb;
}

#ifdef NL_NATURAL_SKY
vec2 cloudWind() {
    float phase = mod(frameTimeCounter, 3600.0) * 0.00174532925;
    return vec2(4.6 * sin(phase), 3.5 * (1.0 - cos(phase)));
}

vec2 cloudPlane(vec3 position, vec3 ray) {
    float run = clamp(342.0 - position.y, 65.0, 343.0) / max(0.13, ray.y + 0.185);
    return (position.xz + ray.xz * run) * 0.0081;
}

vec3 cloudMass(inout vec2 base) {
    vec3 broad = vaporNoise(base * 0.48 + vec2(8.9, 2.3));
    base += (broad.gb - 0.5) * 0.74;
    return broad;
}
#endif
