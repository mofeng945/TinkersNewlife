out vec2 screenUV;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    screenUV = gl_MultiTexCoord0.xy;
#ifdef NL_AERIAL_PASS
    vec3 sun = worldDirection(sunPosition);
    float day = daylight(sun.y);
    float dusk = goldenHour(sun.y) * smoothstep(-0.20, -0.015, sun.y);
    float clear = 1.0 - smoothstep(0.0, 0.82, stormCover());
    float density = AERIAL_PERSPECTIVE == 1 ? 0.52 : (AERIAL_PERSPECTIVE == 3 ? 1.52 : 1.0);
    aerialSun = vec4(sun, clear * density * (0.00087 + 0.00071 * dusk));
    vec3 sky = mix(vec3(0.012, 0.026, 0.074), vec3(0.257, 0.457, 0.728), day);
    aerialHorizon = vec4(mix(sky, vec3(0.394, 0.301, 0.453), dusk), dusk);
    vec3 scattering = mix(vec3(0.194, 0.210, 0.247), vec3(0.974, 0.546, 0.366), dusk);
    aerialLight = scattering * (SUN_GLOW * smoothstep(-0.10, 0.115, sun.y));
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 nativeFog = linearColor(fogColor);
    hazeVault = netherHaze(0.0, 0.0, nativeFog);
    hazeFloor = netherHaze(1.0, 0.0, nativeFog);
    hazeBank = netherHaze(1.0, 1.0, nativeFog) - hazeFloor;
#endif
}
