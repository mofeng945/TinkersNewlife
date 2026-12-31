uniform sampler2D colortex7;
uniform vec3 previousCameraPosition;
uniform int frameCounter;

const ivec2 trailSize = ivec2(128, 193);
const float printLife = 6.0;
const float waveLife = 1.6;

float trailStamp() {
    return 1.0 + floor(mod(frameTimeCounter, 8.0) * 128.0) / 128.0;
}

float trailAge(float stamp) {
    return mod(mod(frameTimeCounter, 8.0) - (stamp - 1.0), 8.0);
}

float trailFrame(int frame) {
    return float(384 + (frame + 240) % 240);
}

bool trailContinuous(vec3 movement) {
    if (textureSize(colortex7, 0) != trailSize || dot(movement, movement) > 2.25) return false;
    vec4 state = texelFetch(colortex7, ivec2(0), 0);
#ifdef NL_WAKE_RECEIVER
    if (state.z <= 0.0) return false;
#endif
    return state.w == trailFrame(frameCounter - 1);
}

vec3 trailPosition(vec3 relative) {
    return relative + (cameraPosition - floor(previousCameraPosition));
}
