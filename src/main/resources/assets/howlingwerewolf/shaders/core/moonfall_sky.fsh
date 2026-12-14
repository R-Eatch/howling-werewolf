#version 150

in vec3 direction;
uniform vec4 Frame;
out vec4 fragColor;
const float PI=3.14159265;

float hash(vec2 p) {
    vec3 q=fract(p.xyx*vec3(.1031,.11369,.13787));
    q+=dot(q,q.yzx+19.19);
    return fract((q.x+q.y)*q.z);
}

// Trails are segments of small circles about the world's celestial axis.
// Their apparent speed and length respond to the distance to the real full moon.
vec3 stars(vec3 d, float a, float clock, float drive, float bands) {
    float lat=asin(clamp(d.z,-1.,1.))/PI;
    float y=lat*bands, row=floor(y);
    float seed=hash(vec2(row,bands));
    float n=6.+floor(seed*13.);
    float x=fract((a/(2.*PI)-clock)*n+seed*34.);
    float v=fract(y)-.18-.64*hash(vec2(row,4.52));
    float width=.036+.026*seed;
    float beam=exp(-abs(v)/width);
    float tail=exp(-x/(.0015+drive*(.022+.136*seed)));
    float head=exp(-length(vec2(min(x,1.-x)*43.,v))*9.);
    vec3 temp=mix(vec3(.28,.60,1.),vec3(1.,.79,.51),pow(seed,5.));
    return temp*((.22+.58*seed)*beam*tail+head*1.48);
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
    float clock=Frame.w*.24+.011*t;
    vec3 dusk=mix(vec3(.086,.067,.19),vec3(.003,.009,.052),sqrt(h));
    dusk+=vec3(.37,.103,.03)*exp(-h*6.)*(1.-rise);
    dusk=mix(dusk,vec3(.013,.012,.048),totality);
    float opacity=appear*(.34+wind*.39+totality*.22+rise*.25)*(.60+.40*horizon);
    vec3 c=dusk*opacity;
    vec3 field=stars(d,a,clock,wind,157.)+stars(d,a,clock*.83,wind,263.);
    c+=field*(.46+.30*wind+totality*.23)*horizon;

    // A folded curtain of light, slowly unraveling around the horizon.
    float az=atan(d.z,d.x);
    float wave=az*4.+t*.34;
    float folds=sin(wave+.7*sin(az*9.-t*.32));
    float rim=.32+.12*folds+.09*sin(wave*2.-t*.67);
    float height=h-rim;
    float pleats=.73+.17*sin(az*139.+folds*20.+t)+.10*sin(az*329.+wave*4.);
    float drape=smoothstep(-.09,.03,height)*exp(-max(0.,height)*5.)*pleats;
    vec3 curtain=mix(vec3(.32,.14,.65),vec3(.064,.74,.88),.5+.5*cos(wave));
    c+=curtain*(drape+.15*exp(-abs(height)*32.))*(.20+.35*wind+.59*rise)*horizon*(1.-totality);

    // The amber and silver wakes follow the actual sun and moon in opposite halves of the sky.
    float w=mod(Frame.z-a,PI);
    float side=step(PI,mod(Frame.z-a,2.*PI));
    vec3 wake=mix(vec3(1.,.39,.091),vec3(.28,.64,1.),side);
    float track=exp(-abs(d.z)*17.)+.84*exp(-abs(d.z)*118.);
    float trim=exp(-abs(abs(d.z)-.062)*420.);
    c+=wake*(track+.59*trim)*exp(-w/(.09+wind*1.25))*(.31+wind)*horizon*(1.-totality);
    float arc=acos(clamp(dot(d,vec3(sin(Frame.z),-cos(Frame.z),0.)),-1.,1.));
    float pulse=exp(-abs(arc-2.62*smoothstep(30.,32.7,t))*15.);
    c+=rise*vec3(.41,.72,1.)*(.73*pulse+.72*exp(-arc*3.1));
    fragColor=vec4(c,opacity)*Frame.y*appear;
}
