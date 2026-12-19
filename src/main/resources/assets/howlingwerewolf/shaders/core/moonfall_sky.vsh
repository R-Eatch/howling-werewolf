#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec3 direction;
out vec3 Zenith;
out vec4 Frame;

void main() {
    int i = int(round(Color.r * 3.0));
    vec2 corner = vec2(i == 1 || i == 2 ? 1.0 : -1.0, i >= 2 ? 1.0 : -1.0);
    Frame = vec4(UV0.x, Color.g, UV0.y, dot(round(Color.ba * 255.0), vec2(256.0, 1.0)) / 4096.0);
    mat4 view = ProjMat * ModelViewMat;
    Zenith = Position;
    direction = (inverse(view) * vec4(corner, 0.0, 1.0)).xyz;
    gl_Position = vec4(corner, 0.0, 1.0);
}
