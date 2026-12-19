#version 150

in vec3 Position;
in vec2 UV0;
uniform mat4 Transform;
out vec2 uv;
out vec3 vPos;

void main() {
    gl_Position = Transform * vec4(Position, 1.0);
    uv = UV0;
    vPos = Position;
}
