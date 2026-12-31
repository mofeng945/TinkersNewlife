const int SKY_OR_FX = 0;
const int GROUND = 1;
const int ALLOY = 2;
const int CLEAR_SOLID = 3;
const int LIQUID = 4;
const int MOLTEN = 5;
const int RADIANT = 6;
const int ACTOR = 7;
const int PLATE = 8;
const int FIRST_PERSON = 9;
const int RAIN_FILM = 10;
const int BASIN = 11;
const int MEADOW = 12;

int surfaceType(vec3 data) {
    int tag = int(data.b * 255.0 + 0.5);
    return tag > MEADOW ? SKY_OR_FX : tag;
}

vec4 surfaceData(float exposed, float surfaceValue, int category) {
    return vec4(exposed, surfaceValue, float(category) / 255.0, 1.0);
}

vec2 foldOctahedron(vec2 plane) {
    return (1.0 - abs(plane.yx)) * mix(vec2(-1.0), vec2(1.0), greaterThanEqual(plane, vec2(0.0)));
}

vec2 packNormal(vec3 normal) {
    normal /= dot(abs(normal), vec3(1.0));
    return 0.5 + 0.5 * (normal.y < 0.0 ? foldOctahedron(normal.xz) : normal.xz);
}

vec3 unpackNormal(vec2 packedNormal) {
    vec2 plane = packedNormal * 2.0 - 1.0;
    vec3 normal = vec3(plane.x, 1.0 - abs(plane.x) - abs(plane.y), plane.y);
    if (normal.y < 0.0) normal.xz = foldOctahedron(plane);
    return normalize(normal);
}
