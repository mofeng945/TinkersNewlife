/* DRAWBUFFERS:0 */
uniform sampler2D gtexture;
in vec2 shadowUV;
in float casterAlpha;

void main() {
    float opacity = texture(gtexture, shadowUV).a * casterAlpha;
    if (opacity < 0.42) discard;
    gl_FragData[0] = vec4(1.0);
}
