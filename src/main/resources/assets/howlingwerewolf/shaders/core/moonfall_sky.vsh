#version 150

in vec3 Position;
in vec2 UV0;
uniform mat4 Transform;
out vec3 direction;

void main() {
    // Far plane with LEQUAL and color-only writes: only untouched sky pixels pass.
    gl_Position = vec4(Position.xy, 1.0, 1.0);
    // A point on the near plane includes the walk bob translation. The homogeneous
    // difference cancels it exactly, keeping roll, yaw, FOV and off-axis projections.
    vec4 nearPoint = Transform * vec4(UV0, -1.0, 1.0);
    vec4 farPoint = Transform * vec4(UV0, 1.0, 1.0);
    direction = farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w;
}
