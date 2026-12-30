#if ANTIALIASING == 2
uniform int frameCounter;
uniform float viewWidth;
uniform float viewHeight;

vec2 sampleShift(int frame) {
    vec2 sequence = vec2(float(frame & 3), float((frame * 3 + 1) & 3));
    return (sequence - 1.5) * 0.25 / vec2(viewWidth, viewHeight);
}
#endif
