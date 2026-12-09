#version 150

#moj_import <lyra:effect_fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int NetherLighting;

out float vertexDistance;
out vec4 vertexColor;
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = fog_distance(Position, 1);
    // An emissive trail marks its otherwise unused overlay X with signed short -1.
    vec3 light0 = normalize(vec3(0.2, 1.0, -0.7));
    vec3 light1 = normalize(vec3(-0.2, NetherLighting != 0 ? -1.0 : 1.0, 0.7));
    float diffuse = min(1.0, 0.4 + 0.6 * (max(dot(light0, Normal), 0.0) + max(dot(light1, Normal), 0.0)));
    vertexColor = UV1.x < 0 ? Color : vec4(Color.rgb * diffuse, Color.a);
    overlayColor = texelFetch(Sampler1, ivec2(max(UV1.x, 0), UV1.y), 0);
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
}
