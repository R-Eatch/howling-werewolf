#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;
layout(location = 0) out vec2 uv;
layout(location = 1) out vec3 vPos;
layout(location = 2) out vec4 Frame;
layout(location = 3) out vec4 ColorA;
layout(location = 4) out vec4 ColorB;
layout(location = 5) out vec4 Focus;

void main() {
    ivec2 bits = floatBitsToInt(UV0) - ivec2(0x20000000);
    uv = vec2((bits & 32767) - 16384) / 1024.0;
    ivec2 frame = bits >> 15;
    Frame = vec4(float(frame.x) / 64.0, Color.a, float(frame.y & 4095) / 2048.0, float(frame.y >> 12));
    ColorA = vec4(Color.rgb, float(UV1.x) / 128.0);
    ColorB = vec4(Normal, float(UV1.y) / 128.0);
    vPos = Position;
    Focus = (vec4(UV2.x & 255, (UV2.x >> 8) & 255, UV2.y & 255, (UV2.y >> 8) & 255) - 128.0) / 8.0;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
