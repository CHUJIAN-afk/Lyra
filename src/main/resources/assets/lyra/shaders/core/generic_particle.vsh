#version 150

#moj_import <fog.glsl>

in vec4 InstancePosition;
in vec4 InstanceVelocity;
in vec4 InstanceProperties;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform sampler2D Sampler2;
uniform int FogShape;
uniform vec3 Origin;
uniform vec2 Time;
uniform vec4 CameraRotation;
uniform samplerBuffer SpriteFrames;
uniform int FrameCount;
uniform vec3 CenterColor;
uniform vec3 EdgeColor;

out float vertexDistance;
out vec2 texCoord0;
out vec4 vertexColor;

float distanceAt(float steps, float friction) {
    if (steps <= 0.0) {
        return 0.0;
    }
    float change = friction - 1.0;
    if (abs(change) < 0.00001) {
        return steps + steps * (steps - 1.0) * change * 0.5
                + steps * (steps - 1.0) * (steps - 2.0) * change * change / 6.0;
    }
    float power = pow(abs(friction), steps);
    if (friction < 0.0 && mod(steps, 2.0) == 1.0) {
        power = -power;
    }
    return (1.0 - power) / (1.0 - friction);
}

void main() {
    vec2 corners[6] = vec2[6](vec2(-1, -1), vec2(1, -1), vec2(1, 1),
                               vec2(1, 1), vec2(-1, 1), vec2(-1, -1));
    vec2 corner = corners[gl_VertexID % 6];
    bool center = gl_VertexID < 6;
    float age = max(Time.x - InstancePosition.w, 0.0);
    float lifetime = max(InstanceProperties.y, 1.0);
    float previousAge = max(age - 1.0, 0.0);
    float travel = mix(distanceAt(previousAge, InstanceVelocity.w), distanceAt(age, InstanceVelocity.w), Time.y);
    vec3 position = Origin + InstancePosition.xyz + InstanceVelocity.xyz * travel;
    float progress = (age - 1.0 + Time.y) / lifetime;
    float size = InstanceProperties.x * (1.0 - progress * progress) * (center ? 1.0 : 3.0);
    float oldSpin = previousAge - previousAge * (previousAge - 1.0) / (2.0 * lifetime);
    float newSpin = age - age * (age - 1.0) / (2.0 * lifetime);
    float roll = InstanceProperties.w + InstanceProperties.z * mix(oldSpin, newSpin, Time.y);
    vec2 rotated = mat2(cos(roll), sin(roll), -sin(roll), cos(roll)) * corner * size;
    vec3 local = vec3(rotated, 0.0);
    local += 2.0 * cross(CameraRotation.xyz, cross(CameraRotation.xyz, local) + CameraRotation.w * local);
    position += local;
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    vertexDistance = fog_distance(ModelViewMat, position, FogShape);
    vec2 uv = (corner + 1.0) * 0.5;
    vec2 lower = center ? vec2(1.0 / 6.0, 1.0 / 3.0) : vec2(0.5, 0.0);
    vec2 upper = center ? vec2(2.0 / 6.0, 2.0 / 3.0) : vec2(1.0, 1.0);
    int frame = int(age * float(FrameCount - 1) / lifetime);
    vec4 spriteUV = texelFetch(SpriteFrames, frame);
    texCoord0 = mix(spriteUV.xy, spriteUV.zw, mix(lower, upper, uv));
    vertexColor = vec4(center ? CenterColor : EdgeColor, 1.0) * texelFetch(Sampler2, ivec2(15, 15), 0);
}
