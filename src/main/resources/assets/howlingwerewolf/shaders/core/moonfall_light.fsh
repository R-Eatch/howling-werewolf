#version 150

in vec2 uv;
out vec4 fragColor;
uniform mat4 Transform; // inverse projection * view
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec4 Frame;
uniform vec4 Altar;  // camera-relative altar xyz, height of fire
uniform vec4 Beacon; // clip-space moon

vec3 position(vec2 xy, float depth) {
    vec4 p=Transform*vec4(xy*2.-1.,depth*2.-1.,1.);
    return p.xyz/p.w;
}
vec3 highlight(vec2 xy) {
    vec3 b=texture(Sampler0,xy).rgb;
    return b*smoothstep(.70,1.,max(max(b.r,b.g),b.b));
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
    float lens=(.002*activeLight+.019*veil)*exp(-5.*dist)+.021*burst*exp(-abs(ripple)*16.);
    vec2 shift=lens*visible*axis/max(.01,dist)/aspect;
    vec3 original=texture(Sampler0,uv).rgb;
    vec3 scene=texture(Sampler0,uv+shift).rgb;
    scene.r=texture(Sampler0,uv+shift*1.14).r;
    scene.b=texture(Sampler0,uv+shift*.87).b;

    // Light is evaluated on the visible face, including stairs, walls and moving entities.
    // The translucent disc does not write depth. Exclude the ground hidden behind it.
    vec3 core=Altar.xyz+vec3(0,Altar.w,0);
    vec3 ray=normalize(local+Altar.xyz);
    float plane=dot(core,core)/max(.0001,dot(ray,core));
    float mask=smoothstep(.93,1.,length(plane*ray-core)/Frame.z);
    float surface=(1.-smoothstep(11.,22.,radius))*step(depth,.99999)*mask;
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
