out vec2 screenUV;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    screenUV = gl_MultiTexCoord0.xy;
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 nativeFog = linearColor(fogColor);
    hazeVault = netherHaze(0.0, 0.0, nativeFog);
    hazeFloor = netherHaze(1.0, 0.0, nativeFog);
    hazeBank = netherHaze(1.0, 1.0, nativeFog) - hazeFloor;
#endif
}
