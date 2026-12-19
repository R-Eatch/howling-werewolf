#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) in vec3 direction;
layout(location = 1) in vec4 Frame;
layout(location = 2) in vec3 Zenith; // ground center relative to the camera
layout(location = 0) out vec4 fragColor;
const float PI=3.14159265;
const vec3 amber=vec3(1.,.43,.09);
const vec3 frost=vec3(.28,.72,1.);

float hash(vec2 p) {
    vec3 q=fract(p.xyx*vec3(.1031,.11369,.13787));
    q+=dot(q,q.yzx+19.19);
    return fract((q.x+q.y)*q.z);
}
float noise(vec2 p) {
    vec2 i=floor(p),f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
float cirrus(vec2 p) {
    float f=0., amp=.535;
    for (int i=0;i<5;i++) {
        f+=noise(p)*amp;
        p=mat2(1.54,1.42,-1.42,1.54)*p+7.54;
        amp*=.48;
    }
    return f;
}
mat2 turn(float a) {return mat2(cos(a),sin(a),-sin(a),cos(a));}

// One moving head per arc, trailing counter to the direction of travel.
vec3 stars(vec3 d,float a,float clock,float drive,float bands) {
    float lat=asin(clamp(d.z,-1.,1.))/PI;
    float y=lat*bands, row=floor(y);
    float seed=hash(vec2(row,bands));
    float n=5.+floor(seed*11.);
    float x=fract((clock-a/(2.*PI))*n+seed*34.);
    float v=fract(y)-.18-.64*hash(vec2(row,4.52));
    float beam=exp(-abs(v)/(.04+.03*seed));
    float tail=exp(-x/(.0015+drive*(.056+.20*seed)));
    float head=exp(-length(vec2(min(x,1.-x)*43.,v))*8.);
    vec3 temp=mix(vec3(.28,.60,1.),vec3(1.,.79,.51),pow(seed,5.));
    return temp*((.22+.58*seed)*beam*tail+head*1.48);
}

// A cloud bank with two different drift speeds. The fixed axis is above the altar.
vec4 cyclone(vec3 d, float t, float drive, float seal, float rise, vec3 sun) {
    vec3 axis=normalize(vec3(Zenith.x, max(38.,Zenith.y+92.), Zenith.z));
    vec3 east=normalize(cross(axis,vec3(0.,0.,1.)));
    vec2 p=vec2(dot(d,east),dot(d,cross(east,axis)))/max(.3,.8+dot(axis,d));
    float r=length(p);
    float opening=.27-.17*seal+.97*smoothstep(29.96,32.85,t);
    float twist=t*.072+Frame.w*.51;
    vec2 swirl=turn(twist+3.6*log(.15+r))*p;
    float billow=cirrus(swirl*4.5+vec2(t*.042,0.));
    float folds=sin(atan(swirl.y,swirl.x)*6.+billow*4.+r*3.);
    float down=cirrus(turn(billow*.84-twist*.25)*swirl*13.+.2*billow);
    float vapor=.64*billow+.36*down+.104*folds;
    float roof=smoothstep(.015,.31,d.y)*(1.-smoothstep(.68,1.62,r));
    float hole=smoothstep(-.1,.18,r-opening+vapor*.23);
    float density=roof*hole*smoothstep(.28,.69,vapor)*(.34+.65*drive)*(1.-.84*rise);
    float scorch=exp(-abs(r-opening-.014-.056*billow)*22.);
    float edge=pow(max(0.,1.-abs(vapor-.55)*4.8),3.);
    float heat=smoothstep(-.48,.86,dot(d,sun));
    vec3 color=mix(vec3(.012,.019,.061),vec3(.155,.117,.256),down);
    vec3 rim=mix(frost,amber,heat*(1.-rise));
    color+=rim*(scorch*(.26+down)+.32*edge*billow+.32*max(0.,folds)*down*down);
    color*=1.-seal*.74;
    return vec4(color*density+rim*scorch*roof*.31*(1.-seal),density);
}

vec3 wake(vec3 d, float behind, vec3 tint, float wind) {
    float w=mod(behind,2.*PI);
    float facing=1.-smoothstep(0.,.075,2.*PI-w);
    float lat=abs(d.z);
    float fall=exp(-w/(.11+wind*1.32));
    float ribbon=exp(-lat*23.)+.74*exp(-lat*176.);
    float trim=exp(-abs(lat-.057)*450.)+.33*exp(-abs(lat-.091)*330.);
    // Fading images of previous days peel off the orbit.
    float cell=w/.253;
    float count=floor(cell+.5);
    float disk=length(vec2((cell-count)*.253,lat));
    float ghost=exp(-abs(disk-.051)*174.)+.094*(1.-smoothstep(.04,.052,disk));
    float tail=(ribbon+.59*trim+ghost*.92*wind)*fall*smoothstep(0.,.056,w);
    float core=length(vec2(min(w,2.*PI-w),lat));
    return tint*(tail+exp(-core*13.)*1.24+facing*.005);
}

void main() {
    vec3 d=normalize(direction);
    float t=Frame.x, a=atan(-d.x,d.y);
    float wind=smoothstep(1.,22.,t)*(1.-smoothstep(29.9,31.,t));
    float totality=smoothstep(24.4,29.72,t)*(1.-smoothstep(29.92,31.15,t));
    float appear=smoothstep(.2,5.,t);
    float rise=smoothstep(29.94,30.8,t);
    float h=clamp(d.y,0.,1.);
    float horizon=smoothstep(-.075,.26,d.y);
    float clock=Frame.w*.23+.011*t;
    vec3 sun=vec3(-sin(Frame.z),cos(Frame.z),0.);
    vec3 dusk=mix(vec3(.103,.062,.185),vec3(.003,.009,.052),sqrt(h));
    float ember=smoothstep(-.34,.65,dot(d,sun));
    dusk+=mix(vec3(.096,.14,.29),vec3(.79,.212,.034),ember)*exp(-h*5.)*(1.-rise);
    dusk=mix(dusk,vec3(.013,.012,.048),totality);
    float opacity=appear*(.34+wind*.42+totality*.22+rise*.25)*(.60+.40*horizon);
    vec3 c=dusk*opacity;
    vec3 field=stars(d,a,clock,wind,157.)+stars(d,a,clock*.83,wind,263.);
    c+=field*(.51+.35*wind+totality*.23)*horizon;

    float az=atan(d.z,d.x);
    float wave=az*4.+t*.34;
    float folds=sin(wave+.7*sin(az*9.-t*.32));
    float rim=.32+.12*folds+.09*sin(wave*2.-t*.67);
    float height=h-rim;
    float pleats=.73+.17*sin(az*139.+folds*20.+t)+.10*sin(az*329.+wave*4.);
    float drape=smoothstep(-.09,.03,height)*exp(-max(0.,height)*5.)*pleats;
    vec3 curtain=mix(vec3(.32,.14,.65),vec3(.064,.74,.88),.5+.5*cos(wave));
    c+=curtain*(drape+.15*exp(-abs(height)*32.))*(.20+.35*wind+.59*rise)*horizon*(1.-totality);
    vec4 clouds=cyclone(d,t,wind,totality,rise,sun);
    c=c*(1.-clouds.a)+clouds.rgb;
    opacity+=clouds.a*(1.-opacity);

    c+=(wake(d,Frame.z-a,amber,wind)+wake(d,Frame.z-a+PI,frost,wind))
        *(.31+wind)*horizon*(1.-totality);
    float arc=acos(clamp(dot(d,-sun),-1.,1.));
    float pulse=exp(-abs(arc-2.62*smoothstep(30.,32.7,t))*15.);
    c+=rise*vec3(.41,.72,1.)*(.73*pulse+.72*exp(-arc*3.1));

    // A giant tidal moon folds onto the real moon at the true lunar azimuth.
    float discRadius=.053+.29*(1.-smoothstep(31.5,36.65,t));
    float lunar=arc/discRadius;
    if (lunar<2.3 && rise>0.) {
        vec2 p=vec2(d.z,dot(d,vec3(cos(Frame.z),sin(Frame.z),0.)))/discRadius;
        float z=sqrt(max(0.,1.-lunar*lunar));
        float sea=cirrus(p*4./(.72+.65*z));
        float relief=cirrus(p*27.+sea);
        vec3 rock=mix(vec3(.16,.31,.52),vec3(.99,1.,1.),smoothstep(.13,.83,sea+.21*(relief-.4)));
        float disc=rise*(1.-smoothstep(.993,1.013,lunar));
        c=mix(c,rock,disc);
        opacity=mix(opacity,1.,disc);
        c+=frost*rise*(exp(-abs(lunar-1.)*8.)+.46*exp(-abs(lunar-1.18)*88.));
    }
    fragColor=vec4(c,opacity)*Frame.y*appear;
}
