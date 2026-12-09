float fog_distance(vec3 position, int shape) {
    return shape == 0 ? length(position) : max(length(position.xz), abs(position.y));
}

vec4 linear_fog(vec4 color, float dist, float start, float end, vec4 fog) {
    return vec4(mix(color.rgb, fog.rgb, smoothstep(start, end, dist) * fog.a), color.a);
}
