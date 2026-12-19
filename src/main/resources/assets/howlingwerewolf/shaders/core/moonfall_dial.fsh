#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 Frame;
layout(location = 0) out vec4 fragColor;
const float TAU=6.28318531;
float aa;
float stroke(float d,float w) { return 1.-smoothstep(w,w+aa,abs(d)); }
float span(float x,float lo,float hi) { return smoothstep(lo-aa,lo,x)*(1.-smoothstep(hi,hi+aa,x)); }
float ticks(float r,float turn,float count,float start,float end) {
    float edge=(fract(turn*count+.5)-.5)*TAU*r/count;
    return stroke(edge,.009)*span(r,start,end);
}

void main() {
    float t=Frame.x;
    float r=length(uv);
    float a=atan(uv.y,uv.x)/TAU;
    aa=clamp(fwidth(r),.002,.028);
    float seal=smoothstep(.03,2.7,t);
    float turn=a+.022*t+Frame.w*.33;
    float cam=a-.041*t-.125*Frame.w;
    float freeze=smoothstep(27.,29.6,t);
    float release=smoothstep(29.94,30.15,t);
    vec3 brass=mix(vec3(1.,.53,.16),vec3(.72,.94,1.),freeze);
    vec3 blue=vec3(.21,.63,1.);
    float face=.72*stroke(r-2.54,.011)+stroke(r-2.62,.023)+.85*stroke(r-3.46,.013);
    face+=stroke(r-3.55,.005)+.68*stroke(r-1.18,.018)+stroke(r-1.27,.008);
    face+=ticks(r,turn,120.,2.41,2.54)*.64+ticks(r,turn,24.,2.26,2.54);
    face+=ticks(r,cam,64.,3.46,3.57);
    float tooth=abs(fract(cam*16.+.5)-.5);
    face+=stroke(tooth*1.16+abs(r-3.04)-.34,.014);
    face+=stroke(tooth*1.16+abs(r-3.04)-.23,.009);
    face+=stroke(tooth*1.1+abs(r-3.04)-.09,.022);
    float spikes=abs(fract((a+.0625)*8.)-.5);
    float blade=stroke(spikes*1.7-abs(r-1.7)*.4,.018)*span(r,1.28,2.24);
    float slot=abs(fract(a*4.+.5)-.5);
    float gate=length(vec2(slot*4.7,r-3.));
    float sockets=stroke(gate-.57,.02)+stroke(gate-.66,.007);
    float hand=abs(fract(turn+.5)-.5);
    float seconds=ticks(r,turn,1.,.83,3.48)*1.85;
    float shine=exp(-hand*58.)*span(r,.84,3.54);
    float shadow=span(r,.77,3.58)*(.23+.33*span(r,2.54,3.46));
    float ignite=span(r,.72,.78+3.5*seal);
    float energy=Frame.y*ignite*(1.-smoothstep(31.2,35.,t));
    vec3 c=brass*(face*.8*smoothstep(.51,.55,gate)+shine*.37+seconds);
    c+=blue*(blade*.84+sockets+exp(-abs(gate-.59)*9.)*.61);
    c+=brass*.65*exp(-abs(r-2.6)*9.);
    c+=vec3(.027,.012,.083)*shadow;
    c+=release*blue*.4*exp(-abs(r-3.)*1.5);
    fragColor=vec4(c,shadow)*energy;
}
