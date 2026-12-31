out vec2 screenUV;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    screenUV = gl_MultiTexCoord0.xy;
#if defined(NL_AERIAL_PASS) || defined(NL_CLOUD_BANKS)
    vec3 sun = worldDirection(sunPosition);
    float day = daylight(sun.y);
    float dusk = goldenHour(sun.y) * smoothstep(-0.20, -0.015, sun.y);
    float clear = clearWeather();
#endif
#ifdef NL_CLOUD_BANKS
    float altitude = smoothstep(97.0, 153.0, cameraPosition.y) * (1.0 - smoothstep(252.0, 320.0, cameraPosition.y));
    float strength = altitude * smoothstep(96.0, 219.0, float(eyeBrightnessSmooth.y)) * clear * (1.0 - nlSubmersion);
    bankSun = vec4(sun, 0.76 * strength);
    bankBase = mix(mix(vec3(0.010, 0.021, 0.057), vec3(0.278, 0.397, 0.603), day), vec3(0.393, 0.253, 0.292), dusk);
    bankLight = mix(vec3(0.024, 0.046, 0.085), vec3(0.898, 0.876, 0.806), day) + dusk * vec3(0.46, 0.154, 0.043);
#endif
#ifdef NL_AERIAL_PASS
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
