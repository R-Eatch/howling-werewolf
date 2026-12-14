#version 150

in vec3 Position;
in vec2 UV0;
uniform mat4 Transform;
out vec3 direction;

void main() {
    gl_Position = vec4(Position, 1.0);
    direction = (Transform * vec4(UV0, 0.0, 1.0)).xyz;
}
