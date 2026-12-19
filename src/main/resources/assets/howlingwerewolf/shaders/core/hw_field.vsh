#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
out vec2 uv;
out vec3 vPos;
out vec4 Frame;
out vec4 ColorA;
out vec4 ColorB;
out vec4 Focus;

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
