package com.jeiel85.alkkagi.view

import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.alkkagi.core.Desk

/** Draws the board of a desk in whatever shape it has: its top from a picture, its thick edge, and its shadow on the floor far below. The shape is worked out for every point of the screen, so that every edge and hole is sharp at any size. */
class Slab(private val kit: Kit) : Disposable {
    private val shader = ShaderProgram(VERTEX, FRAGMENT).also { require(it.isCompiled) { it.log } }
    private val slabs = FloatArray(16); private val rounds = FloatArray(4); private val pits = FloatArray(6)

    /** `x0`, `y0` is where the desk's corner lies, `k` how large a unit of it is; `px` how many pixels a unit of the screen is. */
    fun draw(desk: Desk, top: TextureRegion, x0: Float, y0: Float, k: Float, px: Float) {
        slabs.fill(0f); desk.parts.forEachIndexed { i, s -> for (n in 0..3) slabs[i * 4 + n] = s[n]; rounds[i] = s[4] }; desk.pits.forEachIndexed { i, h -> for (n in 0..2) pits[i * 3 + n] = h[n] }
        val b = kit.batch; b.shader = shader; shader.setUniform4fv("u_slabs", slabs, 0, 16); shader.setUniform1fv("u_rounds", rounds, 0, 4); shader.setUniform3fv("u_pits", pits, 0, 6)
        shader.setUniformf("u_count", desk.parts.size.toFloat(), desk.pits.size.toFloat()); shader.setUniformf("u_px", 1.2f / (px * k)); b.setColor(1f, 1f, 1f, 1f)
        b.draw(top.texture, x0 - AROUND * k, y0 - AROUND * k, (Desk.W + 2 * AROUND) * k, (Desk.H + 2 * AROUND) * k); b.shader = null
    }
    override fun dispose() = shader.dispose()

    private companion object {
        const val AROUND = 2.5f
        const val VERTEX = "attribute vec4 a_position; attribute vec4 a_color; attribute vec2 a_texCoord0; uniform mat4 u_projTrans; varying vec2 v_at; void main() { v_at = vec2(a_texCoord0.x, 1.0 - a_texCoord0.y) * vec2(15.0, 18.0) - 2.5; gl_Position = u_projTrans * a_position; }"
        const val FRAGMENT = """
#ifdef GL_ES
precision highp float;
#endif
varying vec2 v_at; uniform sampler2D u_texture; uniform vec4 u_slabs[4]; uniform float u_rounds[4]; uniform vec3 u_pits[2]; uniform vec2 u_count; uniform float u_px;
float slab(vec2 p, vec4 s, float r) { vec2 q = abs(p - s.xy) - s.zw + r; return r - length(max(q, 0.0)) - min(max(q.x, q.y), 0.0); }
float inside(vec2 p) {
    float d = -99.0;
    for (int i = 0; i < 4; i++) if (float(i) < u_count.x) d = max(d, slab(p, u_slabs[i], u_rounds[i]));
    for (int i = 0; i < 2; i++) if (float(i) < u_count.y) d = min(d, length(p - u_pits[i].xy) - u_pits[i].z);
    return d;
}
vec3 wood(vec2 p) { return texture2D(u_texture, vec2(p.x / 10.0, 1.0 - (p.y + 1.0) / 15.0)).rgb; }
void main() {
    vec2 p = v_at; float d = inside(p); float top = smoothstep(-u_px, u_px, d);
    float dark = smoothstep(-1.5, 1.0, inside(p + vec2(-0.7, 1.3))) * 0.62;
    float side = 0.0; float deep = 0.0; for (int i = 1; i < 9; i++) { float s = smoothstep(-u_px, u_px, inside(p + vec2(0.0, 0.055 * float(i)))); if (s > side) { side = s; deep = float(i) / 8.0; } }
    vec3 edge = wood(p + vec2(0.0, 0.3)) * mix(0.62, 0.26, deep);
    // The top: light comes from the upper left; its rim is worn bright there and dark on the other side.
    vec2 n = vec2(inside(p + vec2(0.05, 0.0)) - inside(p - vec2(0.05, 0.0)), inside(p + vec2(0.0, 0.05)) - inside(p - vec2(0.0, 0.05))) * 10.0;
    float rim = smoothstep(0.16, 0.02, d); vec3 face = wood(p) * (1.0 - 0.16 * smoothstep(0.9, 0.0, d)); face += rim * (dot(n, normalize(vec2(1.0, -1.6))) * 0.22 + 0.05);
    float solid = max(side, top); vec3 c = mix(edge, face, top) * step(0.001, solid);
    gl_FragColor = vec4(mix(vec3(0.03, 0.02, 0.04), c, solid), max(dark, solid));
}
"""
    }
}
