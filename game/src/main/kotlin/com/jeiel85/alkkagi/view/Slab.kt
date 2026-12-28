package com.jeiel85.alkkagi.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.utils.BufferUtils
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.alkkagi.core.Desk
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.round

/** Draws the board of a desk in whatever shape it has: its top from a picture, its thick edge, and its shadow on the floor far below. The shape is worked out for every point, so that every edge and hole is sharp at any size: once for each desk, then it is a picture like any other. */
class Slab(private val kit: Kit) : Disposable {
    private val shader = ShaderProgram(VERTEX, FRAGMENT).also { require(it.isCompiled) { it.log } }
    private val slabs = FloatArray(16); private val rounds = FloatArray(4); private val pits = FloatArray(6)

    /** The desk as it was worked out last, for which one, and how many pixels a unit of it was. It changes only from desk to desk: working it out anew for every picture is far too much for a small phone. */
    private var made: FrameBuffer? = null; private var of: Desk? = null; private var wood: Texture? = null; private var size = 0f
    private val bound = BufferUtils.newIntBuffer(16); private val view = BufferUtils.newIntBuffer(16); private val was = Matrix4(); private val flat = Matrix4()

    /** `x0`, `y0` is where the desk's corner lies, `k` how large a unit of it is; `px` how many pixels a unit of the screen is. */
    fun draw(desk: Desk, top: TextureRegion, x0: Float, y0: Float, k: Float, px: Float) {
        val s = min(k * px, MOST / TALL); if (made == null || desk !== of || top.texture !== wood || s != size) work(desk, top, s)
        // (It starts at a whole pixel, so that it stays as sharp as it was made.)
        val t = made!!; val x = round((x0 - AROUND * k) * px) / px; val y = round((y0 - AROUND * k) * px) / px; val z = k / s; kit.batch.setColor(1f, 1f, 1f, 1f); kit.batch.draw(t.colorBufferTexture, x, y, t.width * z, t.height * z, 0f, 0f, 1f, 1f)
    }
    /** What was made is lost when the system takes the graphics away from a game in the background. */
    fun forget() { of = null }

    private fun work(desk: Desk, top: TextureRegion, s: Float) {
        val wide = ceil(WIDE * s).toInt(); val tall = ceil(TALL * s).toInt()
        if (made?.width != wide || made?.height != tall) { made?.dispose(); made = FrameBuffer(Pixmap.Format.RGBA8888, wide, tall, false) }
        slabs.fill(0f); desk.parts.forEachIndexed { i, q -> for (n in 0..3) slabs[i * 4 + n] = q[n]; rounds[i] = q[4] }; desk.pits.forEachIndexed { i, h -> for (n in 0..2) pits[i * 3 + n] = h[n] }
        val b = kit.batch; b.end(); was.set(b.projectionMatrix)
        // (The game itself may be drawn into something else than the screen, as when its pictures are taken: afterwards that goes on.)
        bound.clear(); view.clear(); Gdx.gl20.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING, bound); Gdx.gl20.glGetIntegerv(GL20.GL_VIEWPORT, view)
        made!!.begin(); Gdx.gl20.glClearColor(0f, 0f, 0f, 0f); Gdx.gl20.glClear(GL20.GL_COLOR_BUFFER_BIT)
        b.projectionMatrix = flat.setToOrtho2D(0f, 0f, wide.toFloat(), tall.toFloat()); b.begin(); b.disableBlending(); b.shader = shader
        shader.setUniform4fv("u_slabs", slabs, 0, 16); shader.setUniform1fv("u_rounds", rounds, 0, 4); shader.setUniform3fv("u_pits", pits, 0, 6)
        shader.setUniformf("u_count", desk.parts.size.toFloat(), desk.pits.size.toFloat()); shader.setUniformf("u_px", 1.2f / s); b.setColor(1f, 1f, 1f, 1f)
        b.draw(top.texture, 0f, 0f, WIDE * s, TALL * s); b.shader = null; b.enableBlending(); b.end(); made!!.end()
        Gdx.gl20.glBindFramebuffer(GL20.GL_FRAMEBUFFER, bound.get(0)); Gdx.gl20.glViewport(view.get(0), view.get(1), view.get(2), view.get(3)); b.projectionMatrix = was; b.begin()
        of = desk; wood = top.texture; size = s
    }
    override fun dispose() { made?.dispose(); shader.dispose() }

    private companion object {
        /** So much floor round the desk belongs to it, for its shadow; with that it is so wide and so tall. No side of what is kept is longer than so many pixels. */
        const val AROUND = 2.5f; const val WIDE = Desk.W + 2 * AROUND; const val TALL = Desk.H + 2 * AROUND; const val MOST = 2048f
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
