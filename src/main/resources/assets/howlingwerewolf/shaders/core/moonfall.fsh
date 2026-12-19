#version 330
#extension GL_ARB_separate_shader_objects : require

// Premultiplied radiance. Alpha extinguishes the sky behind the disc,
// while the corona and diffraction spikes are free to bloom outside it.
layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 Frame; // score seconds, visibility, sun angle, revolutions since ignition
uniform sampler2D Sampler0;
layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const vec3 silver = vec3(0.50, 0.83, 1.00);
const vec3 gold = vec3(1.0, 0.46, 0.115);

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.11369, 0.13787));
    q += dot(q, q.yzx + 19.19);
    return fract((q.x + q.y) * q.z);
}
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),
               mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);
}
float cloud(vec2 p) {
    mat2 m = mat2(1.65,1.29,-1.29,1.65);
    float n=0.0, a=.52;
    for (int i=0; i<5; i++) {
        n += a*noise(p);
        p = m*p + 14.2;
        a *= .49;
    }
    return n;
}
mat2 rot(float a) { return mat2(cos(a),sin(a),-sin(a),cos(a)); }
float ring(float d, float width, float aa) {
    return 1.0 - smoothstep(width, width+aa, abs(d));
}

void main() {
    float t=Frame.x, r=length(uv), a=atan(uv.y,uv.x);
    float aa=max(fwidth(r),.001);
    float rise=smoothstep(29.94,30.58,t);
    float hunger=smoothstep(4.,26.,t);
    float gather=smoothstep(25.,29.7,t);
    float shock=smoothstep(29.92,30.18,t)*(1.-smoothstep(30.18,31.55,t));
    float spin=t*.39+t*t*.021;
    vec2 radial=uv/max(r,.0001);
    vec3 flame=mix(gold,vec3(1.,.14,.042),hunger);
    flame=mix(flame,silver,smoothstep(27.,29.88,t));

    // Filaments shear faster at the inner edge. Sample a continuous circle across the atan seam.
    float ridge=abs(r-1.);
    vec2 flow=rot(spin*.54+1.39*log(.19+r))*radial;
    float f=cloud(flow*(3.+ridge*1.6)+vec2(ridge*2.,t*.17));
    float jets=cloud(rot(.65*f)*flow*(8.+.85*r)+ridge*2.7-t*.23);
    float rays=pow(noise(rot(.6*f)*radial*94.+spin*.1),3.);
    float rim=exp(-ridge*(12.-6.*f));
    float shell=1.-smoothstep(.997-aa,1.+aa,r);
    float sparks=pow(max(0.,1.-abs(r-1.085-.09*(jets-.5)) * 13.),3.);
    vec3 color=flame*(.16+f*.33+jets*.22)*exp(-ridge*2.7);
    color+=flame*(.28+rays+jets*1.2)*exp(-ridge*(7.2-5.1*f));
    color+=flame*(rim*(.47+4.*jets*jets)+sparks*.57);
    color+=vec3(1.,.87,.64)*ring(r-1.,.007,aa*1.3)*1.4;
    color+=silver*shock*(.28+.74*rays)*exp(-ridge*1.3);

    // A night side, a molten thin crescent, then cold relief as light sweeps across the lunar seas.
    float z=sqrt(max(0.,1.-r*r));
    vec2 rock=uv/(.75+z*.6);
    float basin=cloud(rock*3.+vec2(9.6,4.4));
    float grains=cloud(rock*35.+basin);
    float terrain=.38+.47*smoothstep(.26,.72,basin)+.28*(grains-.43);
    vec3 inner=vec3(.009,.008,.036)+vec3(.053,.033,.087)*(f+jets)*.53;
    inner+=flame*pow(1.-z,3.)*(.27+.35*f);
    vec2 light=vec2(cos(Frame.z),sin(Frame.z));
    inner+=flame*pow(max(0.,dot(uv,light)),6.)*exp(-abs(r-.94)*11.)*.76;
    vec3 lit=mix(vec3(.19,.39,.65),vec3(1.07,1.12,1.14),terrain)*(.89+.17*z);
    lit+=silver*.36*pow(1.-z,2.);
    lit*=vec3(.84,.88,.92);
    float unveil=smoothstep(-.12,.12, -uv.x+.17*basin-1.32+rise*2.55);
    // A golden filament spirals out of the void like the last escapement of a stopped watch.
    float coil=abs(fract(3.4*r+a/PI-spin*.27+f*.12)-.5);
    inner+=flame*pow(1.-coil,36.)*smoothstep(.1,.84,r)*(.16+gather*.38);
    inner+=flame*exp(-abs(r-.76)*57.)*(.09+.15*jets);
    inner=mix(inner,lit,unveil);

    // The pack's herald is etched into the moon. The silver cuts in its mane burn away last.
    vec2 tc=uv*vec2(.5,-.5)+.5;
    vec3 mask=texture(Sampler0,clamp(tc,.001,.999)).rgb;
    float dissolve=uv.y+1.38+(.63*grains-.3)-3.1*smoothstep(32.9,35.45,t);
    float wolf=mask.r*smoothstep(30.13,30.65,t)*smoothstep(-.025,.045,dissolve);
    vec3 ink=vec3(.009,.023,.068)+vec3(.026,.073,.14)*(1.-uv.y)*grains;
    ink+=mask.b*mix(vec3(.085,.19,.29),silver,rim)*(.65+.5*grains);
    ink+=mask.g*vec3(2.6,1.38,.42);
    float eye=length((uv-vec2(.018,.417))*vec2(.55,1.));
    ink+=gold*.78*exp(-eye*22.);
    ink+=silver*(1.-smoothstep(.01,.22,abs(dissolve)));
    inner=mix(inner,ink,wolf);
    color=mix(color,inner,shell);
    color+=flame*exp(-ridge*44.)*.87;
    // An inclined disc. Its rear image crosses above the photon sphere and curls
    // back under the near lip. The approaching edge is blue-white, the far one copper.
    float disc=smoothstep(3.,12.,t)*(1.-smoothstep(28.22,29.87,t));
    if (disc>.0) {
        vec2 b=rot(.255+.078*sin(t*.52)+.21*gather)*uv;
        float opening=.215+.038*sin(t*.83)+.072*gather;
        float waist=1.-smoothstep(.18,1.83,abs(b.x));
        float doppler=smoothstep(-2.,2.,b.x);
        vec3 gas=mix(vec3(.97,.146,.023),vec3(1.,.735,.31),doppler);
        gas=mix(gas,silver,gather);
        float orbit=t*.49+.133*t*t;
        for (int j=0;j<2;j++) {
            bool back=j==1;
            float y=back ? b.y-.64*waist : -b.y+.077*waist;
            vec2 film=vec2(b.x,y/opening);
            float d=length(film);
            float edge=smoothstep(.82,1.22,d)*(1.-smoothstep(1.54,2.84,d));
            edge*=smoothstep(-.055,.072,y);
            if (edge<=0.) continue;
            vec2 stream=rot(orbit*(back ? -.83 : .83)+d*2.7)*film/max(.01,d);
            float fidelity=1.-smoothstep(.025,.094,aa/opening);
            float folds=mix(.50,cloud(3.*stream+vec2(7.*d,2.*d-t*.41)),.46+.54*fidelity);
            float heat=smoothstep(.21,.82,folds);
            float filament=sin(d*32.+2.*folds+stream.x*1.4)*fidelity;
            float strand=exp(-abs(d-1.255)*18.)+.73*exp(-abs(d-1.68)*33.);
            vec3 emission=gas*(.37+.68*heat+.23*filament)+mix(vec3(1.,.72,.35),silver,doppler)*strand;
            color+=disc*edge*emission*(back ? .77 : 1.)*(.68+.61*doppler);
        }
        float upper=abs(length(vec2(b.x,b.y*1.11))-1.25);
        color+=disc*mix(gas,silver,.12)*exp(-upper*20.)*smoothstep(-.04,.52,b.y)*(.38+jets);
        float caustic=abs(length(vec2(b.x,b.y*1.26))-1.125);
        color+=disc*gas*exp(-caustic*23.)*smoothstep(.12,.58,-b.y)*(.42+jets);
    }

    // Eight phase seals on a counter-rotating copper epicycle.
    float seals=smoothstep(3.,7.,t)*(1.-smoothstep(26.7,29.4,t));
    float angle=a+spin*.21;
    float sector=floor(angle*4./PI+.5);
    float local=angle-sector*PI/4.;
    vec2 p=vec2(cos(local)*r-1.54,sin(local)*r);
    float pr=length(p);
    vec3 etch=mix(vec3(1.,.75,.38),silver,gather);
    float lane=ring(r-1.54,.002,aa)*.48+ring(r-1.70,.003,aa)*.66;
    float marks=abs(fract(angle*48./PI+.5)-.5);
    lane+=ring(r-1.68,.032,aa)*(1.-smoothstep(.045,.055+aa*6.,marks))*.79;
    float alpha=shell;
    color+=seals*etch*lane*smoothstep(.11,.16,pr);
    vec2 orb=p/.102;
    float phase=sector*PI*.25;
    float crescent=dot(vec2(orb.y,sqrt(max(0.,1.-dot(orb,orb)))),vec2(sin(phase),cos(phase)));
    float disk=(1.-smoothstep(.10,.10+aa,pr))*seals;
    color=mix(color,vec3(.038,.027,.068)+etch*smoothstep(-.07,.07,crescent),disk);
    color+=seals*etch*(ring(pr-.119,.004,aa)+.4*exp(-pr*12.));
    alpha=max(alpha,disk);
    vec2 flare=rot(.13)*uv;
    float spike=exp(-abs(flare.y)*(74.+32.*r))*exp(-r*.92);
    color+=flame*spike*(.72+shock*3.)*(1.-shell);
    float edge=(1.-smoothstep(2.24,2.95,r))*Frame.y;
    fragColor=vec4(color,alpha)*edge;
}
