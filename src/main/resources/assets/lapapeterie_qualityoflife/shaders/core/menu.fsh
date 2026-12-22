#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

// Comme position_tex_color, mais sans jeter les pixels peu opaques : ce sont eux qui font les bords lisses.
void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (ColorModulator.a > 1.5) color.a = 1.0; // image de fond : toujours opaque
    fragColor = color * vertexColor;
}
