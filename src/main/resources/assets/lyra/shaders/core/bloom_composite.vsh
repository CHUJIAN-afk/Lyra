#version 150

out vec2 texCoord;
void main() {
    vec3 Position = vec3((gl_VertexID == 1 ? 3.0 : -1.0), (gl_VertexID == 2 ? 3.0 : -1.0), 0.0);
    gl_Position = vec4(Position, 1.0);
    texCoord = Position.xy * 0.5 + 0.5;
}
