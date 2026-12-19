#version 150

in vec2 uv;
out vec4 fragColor;
uniform mat4 Transform; // inverse projection * view
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec4 Frame;
uniform vec4 Altar;  // camera-relative altar xyz, height of fire
uniform mat4 ViewProjection;
uniform vec3 Solar;
uniform vec4 Beacon; // clip-space moon

vec3 position(vec2 xy, float depth) {
    vec4 p=Transform*vec4(xy*2.-1.,depth*2.-1.,1.);
    return p.xyz/p.w;
}
vec3 highlight(vec2 xy) {
    vec3 b=texture(Sampler0,xy).rgb;
    return b*smoothstep(.70,1.,max(max(b.r,b.g),b.b));
}

// Only samples on screen and near the marching ray can cast a shadow.
// Taper both thickness and the screen boundary to avoid large false silhouettes.
float eclipse(vec3 start, vec3 toward, vec3 eye) {
    float coverage=0.;
    for (int i=1; i<=11; ++i) {
        float u=float(i)/11.;
        vec3 q=start+toward*(.045+4.9*u*u);
        vec4 clip=ViewProjection*vec4(q,1.);
        if (clip.w<.06) break;
        vec2 st=.5+.5*clip.xy/clip.w;
        float edge=min(min(st.x,st.y),min(1.-st.x,1.-st.y));
        if (edge<=0.) break;
        vec3 hit=position(st,texture(Sampler1,st).r);
        float dz=length(q-eye)-length(hit-eye);
        float penumbra=smoothstep(.02,.09+u*.13,dz)*(1.-smoothstep(.45,1.42,dz));
        coverage=max(coverage,penumbra*smoothstep(0.,.056,edge)*(1.-u*u));
    }
    return coverage;
}

void main() {
    float t=Frame.x;
    vec2 px=1./vec2(textureSize(Sampler0,0));
    vec2 aspect=vec2(px.y/px.x,1.);
    vec2 center=Beacon.xy/max(.001,Beacon.w)*.5+.5;
    vec2 axis=(uv-center)*aspect;
    float dist=length(axis);
    float depth=texture(Sampler1,uv).r;
    vec3 local=position(uv,depth)-Altar.xyz;
    vec3 n=cross(dFdx(local),dFdy(local));
    n/=max(.0000001,length(n));
    vec3 toLight=vec3(0,Altar.w,0)-local;
    float radius=length(local);
    float visible=0.;
    if (Beacon.w>.1 && min(min(center.x,1.-center.x),min(center.y,1.-center.y))>0.) {
        vec3 occluder=position(center,texture(Sampler1,center).r);
        visible=smoothstep(-.5,.4,length(occluder)-length(Altar.xyz+vec3(0,Altar.w,0)));
    }
    float activeLight=smoothstep(.02,4.8,t);
    float veil=smoothstep(24.,29.72,t)*(1.-smoothstep(29.89,30.59,t));
    float burst=smoothstep(29.93,30.17,t)*(1.-smoothstep(30.17,31.44,t));
    float cold=smoothstep(27.5,30.,t);
    vec3 hue=mix(vec3(1.,.43,.098),vec3(.29,.69,1.),cold);
    float ripple=dist-1.4*smoothstep(29.90,31.47,t);
    // Perspective centre in camera-relative world coordinates, including view bob.
    vec3 eye=Transform[2].xyz/Transform[2].w;
    vec3 core=Altar.xyz+vec3(0,Altar.w,0)-eye;
    vec3 fromEye=local+Altar.xyz-eye;
    vec3 ray=normalize(fromEye);
    float plane=dot(core,core)/max(.0001,dot(ray,core));
    float rho=length(plane*ray-core)/Frame.z;
    float behind=smoothstep(-.22,.14,length(fromEye)-plane);
    float mask=mix(1.,smoothstep(.93,1.,rho),behind);
    float surface=(1.-smoothstep(13.,26.,radius))*step(depth,.99999)*mask;

    // The main image stretches tangentially. A thinner, inverted image hugs the photon ring.
    float hunger=smoothstep(3.,22.,t)*(1.-smoothstep(29.87,30.06,t));
    float edge=min(min(uv.x,uv.y),min(1.-uv.x,1.-uv.y));
    float aperture=visible*behind*smoothstep(.0,.085,edge)*smoothstep(.6,2.5,length(core));
    float shoulder=smoothstep(.995,1.27,rho)*exp(-max(0.,rho-1.28)*1.64);
    float bend=(.16+.078*veil)*hunger*shoulder*aperture;
    vec2 skew=vec2(-axis.y,axis.x)*(.3+.55*veil);
    vec2 shift=(axis+skew)*bend/aspect;
    shift+=.024*burst*exp(-abs(ripple)*16.)*visible*axis/max(.01,dist)/aspect;
    vec3 original=texture(Sampler0,uv).rgb;
    vec3 scene=original;
    if (dot(shift,shift)>1e-10) {
        vec2 samplePoint=uv+shift;
        float z=texture(Sampler1,samplePoint).r;
        float foreground=smoothstep(-.26,.08,length(position(samplePoint,z)-eye)-length(core));
        shift*=mix(foreground,1.,burst);
        scene.g=texture(Sampler0,uv+shift).g;
        scene.r=texture(Sampler0,uv+shift*1.055).r;
        scene.b=texture(Sampler0,uv+shift*.936).b;
        if (rho<1.27 && hunger>0.) {
            vec2 mirrored=center-axis/aspect*(1.45+4.*(1.28-rho));
            float rim=smoothstep(1.012,1.065,rho)*(1.-smoothstep(1.07,1.25,rho));
            float margin=min(min(mirrored.x,mirrored.y),min(1.-mirrored.x,1.-mirrored.y));
            scene+=texture(Sampler0,clamp(mirrored,0.,1.)).rgb*rim*aperture*hunger*.53*smoothstep(0.,.09,margin);
        }
    }

    float lambert=max(0.,dot(n,toLight/max(.001,length(toLight))));
    float light=(.22+.78*lambert)/(1.+dot(toLight,toLight)*.084);
    float az=atan(local.z,local.x);
    float beam=pow(.5+.5*cos(8.*az-t*1.63-Frame.w*2.),9.);
    float wave=abs(radius-22.*smoothstep(29.94,32.6,t));
    float front=exp(-wave*1.8)*smoothstep(29.94,30.16,t);
    float sweep=abs(radius-13.*fract(Frame.w));
    float echo=exp(-sweep*3.)*(1.-smoothstep(7.,13.,radius))*(1.-cold);
    vec3 radiance=hue*light*(.63+.46*beam+burst*1.07)+hue*echo*.25;
    radiance+=vec3(.44,.75,1.)*front*.84;
    scene*=mix(vec3(1.),vec3(.75,.79,.94),activeLight*.81);
    if (surface>.001 && activeLight>0.) {
        vec3 toward=Solar*sign(Solar.y);
        float terminator=smoothstep(.0,.23,abs(Solar.y));
        float cosSun=max(0.,dot(n,toward));
        float shadow=cosSun>.01 ? eclipse(local+Altar.xyz+n*.032,toward,eye) : 0.;
        vec3 day=mix(vec3(1.,.32,.07),vec3(1.,.84,.59),smoothstep(.01,.89,Solar.y));
        vec3 cast=Solar.y>0. ? day : vec3(.24,.58,1.);
        float exposure=surface*activeLight*terminator;
        scene*=1.-exposure*(shadow*.51+.083);
        scene+=cast*(.12+scene*.36)*exposure*cosSun*(1.-shadow);
    }
    scene*=1.-veil*.56;
    scene+=surface*activeLight*radiance*(.57+scene)*(.85-.67*veil);

    // Short chromatic halation and light shafts emanating from the visible corona.
    vec3 bloom=vec3(0.);
    vec2 dir=vec2(.0027,0.);
    for (int i=0;i<10;i++) {
        bloom+=highlight(uv+dir/aspect);
        dir=mat2(-.89,.817,-.817,-.89)*dir;
    }
    scene+=bloom*(.011+.012*burst)*activeLight;
    if (visible>0.) {
        vec3 rays=vec3(0.);
        for (int j=0;j<12;j++) {
            float u=(float(j)+.5)/12.;
            rays+=highlight(mix(uv,center,u*.68))*(1.-u);
        }
        scene+=visible*(rays*(.032+.034*burst)*activeLight+hue*exp(-abs(ripple)*29.)*burst*.45);
    }
    float vignette=dot(uv-.5,uv-.5);
    scene*=1.-vignette*(.48*activeLight+.81*veil);
    fragColor=vec4(mix(original,scene,Frame.y),texture(Sampler0,uv).a);
}
