package com.depth.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class GameView(context: Context) : View(context) {

    private val g = Game()
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val rect = RectF()
    private val path = Path()
    private val cards = Array(3) { RectF() }
    private var last = 0L

    // joystick (screen px)
    private var joyId = -1
    private var joyOx = 0f
    private var joyOy = 0f
    private var joyTx = 0f
    private var joyTy = 0f
    private var jvx = 0f
    private var jvy = 0f

    private val tau = (2.0 * PI).toFloat()
    private val gray = Color.rgb(170, 175, 190)

    // ---------------------------------------------------------------- helpers

    private fun fill(c: Int) { p.style = Paint.Style.FILL; p.color = c }
    private fun stroke(c: Int, w: Float) { p.style = Paint.Style.STROKE; p.color = c; p.strokeWidth = w }
    private fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    private fun skx() = width - 64 * d
    private fun sky() = height - 96 * d
    private fun skr() = 44 * d

    private fun wrap(
        c: Canvas, text: String, x: Float, y: Float, maxW: Float,
        paint: Paint, lh: Float, maxLines: Int = 99
    ): Float {
        var yy = y
        var line = ""
        var n = 0
        for (word in text.split(" ")) {
            val t = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(t) > maxW && line.isNotEmpty()) {
                c.drawText(line, x, yy, paint)
                yy += lh
                n++
                if (n >= maxLines) return yy
                line = word
            } else {
                line = t
            }
        }
        if (line.isNotEmpty()) {
            c.drawText(line, x, yy, paint)
            yy += lh
        }
        return yy
    }

    private fun layoutCards(top: Float) {
        val gap = 12 * d
        val bottom = 16 * d
        val ch = min(200 * d, (height - top - bottom - 2 * gap) / 3f)
        for (i in 0..2) {
            cards[i].set(16 * d, top + i * (ch + gap), width - 16 * d, top + i * (ch + gap) + ch)
        }
    }

    /** Draws a card frame with tag and title; returns the y where body text continues. */
    private fun drawCard(c: Canvas, r: RectF, accent: Int, tag: String, title: String, body: String): Float {
        fill(Color.rgb(30, 34, 46))
        c.drawRoundRect(r, 14 * d, 14 * d, p)
        stroke(accent, 2 * d)
        c.drawRoundRect(r, 14 * d, 14 * d, p)
        tp.textAlign = Paint.Align.LEFT
        tp.color = accent
        tp.textSize = 12 * d
        c.drawText(tag, r.left + 16 * d, r.top + 26 * d, tp)
        tp.color = Color.WHITE
        tp.textSize = 22 * d
        c.drawText(title, r.left + 16 * d, r.top + 54 * d, tp)
        tp.color = Color.rgb(200, 205, 220)
        tp.textSize = 14 * d
        return wrap(c, body, r.left + 16 * d, r.top + 80 * d, r.width() - 32 * d, tp, 19 * d)
    }

    // ---------------------------------------------------------------- main loop

    override fun onDraw(c: Canvas) {
        val now = System.nanoTime()
        var dt = if (last == 0L) 0.016f else (now - last) / 1e9f
        last = now
        if (dt > 0.033f) dt = 0.033f

        val zoom = width / 420f
        val vw = 420f
        val vh = height / zoom
        g.update(dt, jvx, jvy, vw, vh)

        c.drawColor(Color.rgb(18, 20, 28))
        when (g.phase) {
            Phase.SELECT -> drawSelect(c)
            else -> {
                drawWorld(c, zoom, vw, vh)
                drawHud(c)
                if (g.phase == Phase.LEVELUP) drawLevelUp(c)
                if (g.phase == Phase.DEAD) drawDead(c)
            }
        }
        postInvalidateOnAnimation()
    }

    // ---------------------------------------------------------------- screens

    private fun drawSelect(c: Canvas) {
        tp.color = Color.WHITE
        tp.textAlign = Paint.Align.CENTER
        tp.textSize = 44 * d
        c.drawText("DEPTH", width / 2f, 70 * d, tp)
        tp.textSize = 15 * d
        tp.color = gray
        c.drawText("Choose your hero", width / 2f, 98 * d, tp)

        layoutCards(120 * d)
        for ((i, h) in Hero.values().withIndex()) {
            val r = cards[i]
            var y = drawCard(c, r, h.color, h.role.uppercase(), h.title, h.blurb)
            tp.textAlign = Paint.Align.LEFT
            tp.textSize = 12 * d
            tp.color = Color.rgb(230, 230, 240)
            val stats = "HP ${h.hp.toInt()}   SPD ${h.speed.toInt()}   DMG ${h.damage.toInt()}   LIFESTEAL ${(h.lifesteal * 100).toInt()}%"
            c.drawText(stats, r.left + 16 * d, y + 4 * d, tp)
            y += 24 * d
            tp.color = h.color
            tp.textSize = 13 * d
            c.drawText("Skill: ${h.skillName}", r.left + 16 * d, y, tp)
            tp.color = gray
            tp.textSize = 12 * d
            wrap(c, h.skillText, r.left + 16 * d, y + 17 * d, r.width() - 32 * d, tp, 16 * d, 2)
        }
    }

    private fun drawLevelUp(c: Canvas) {
        fill(Color.argb(200, 0, 0, 0))
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
        tp.textAlign = Paint.Align.CENTER
        tp.color = Color.rgb(255, 215, 90)
        tp.textSize = 36 * d
        c.drawText("LEVEL UP!", width / 2f, 64 * d, tp)
        tp.color = gray
        tp.textSize = 14 * d
        c.drawText("Level ${g.level} - pick one boon. It lasts the whole run.", width / 2f, 92 * d, tp)

        layoutCards(116 * d)
        for ((i, b) in g.options.withIndex()) {
            val r = cards[i]
            drawCard(c, r, b.kind.color, b.kind.label, b.title, b.text)
            val owned = g.stacks[b.ordinal]
            tp.textAlign = Paint.Align.LEFT
            tp.textSize = 13 * d
            tp.color = b.kind.color
            c.drawText(if (owned == 0) "NEW" else "Owned x$owned  ->  x${owned + 1}", r.left + 16 * d, r.bottom - 14 * d, tp)
        }
    }

    private fun drawDead(c: Canvas) {
        fill(Color.argb(210, 0, 0, 0))
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
        tp.textAlign = Paint.Align.CENTER
        tp.color = Color.rgb(230, 70, 80)
        tp.textSize = 44 * d
        val cy = height / 2f - 70 * d
        c.drawText("YOU DIED", width / 2f, cy, tp)
        tp.color = Color.WHITE
        tp.textSize = 18 * d
        val m = (g.time / 60f).toInt()
        val s = (g.time % 60f).toInt()
        c.drawText("${g.hero.title}  -  Level ${g.level}", width / 2f, cy + 40 * d, tp)
        c.drawText("Survived %d:%02d".format(m, s), width / 2f, cy + 68 * d, tp)
        c.drawText("Kills ${g.kills}", width / 2f, cy + 96 * d, tp)
        c.drawText("Damage dealt ${g.totalDamage.toInt()}", width / 2f, cy + 124 * d, tp)
        if (g.deadTime > 1f) {
            tp.color = gray
            tp.textSize = 15 * d
            c.drawText("Tap to continue", width / 2f, cy + 170 * d, tp)
        }
    }

    // ---------------------------------------------------------------- world

    private fun drawWorld(c: Canvas, zoom: Float, vw: Float, vh: Float) {
        val camX = (g.px - vw / 2f).coerceIn(0f, max(0f, Game.WORLD - vw))
        val camY = (g.py - vh / 2f).coerceIn(0f, max(0f, Game.WORLD - vh))

        c.save()
        c.scale(zoom, zoom)
        c.translate(-camX, -camY)

        // grid + border
        stroke(Color.rgb(32, 36, 48), 1f)
        var gx = floor(camX / 80f) * 80f
        while (gx <= camX + vw) { c.drawLine(gx, camY, gx, camY + vh, p); gx += 80f }
        var gy = floor(camY / 80f) * 80f
        while (gy <= camY + vh) { c.drawLine(camX, gy, camX + vw, gy, p); gy += 80f }
        stroke(Color.rgb(140, 60, 70), 4f)
        c.drawRect(0f, 0f, Game.WORLD, Game.WORLD, p)

        // aura
        if (g.stacks[Boon.AURA.ordinal] > 0) {
            fill(Color.argb(40, 220, 40, 60))
            c.drawCircle(g.px, g.py, g.auraRadius(), p)
            stroke(Color.argb(120, 220, 40, 60), 1.5f)
            c.drawCircle(g.px, g.py, g.auraRadius(), p)
        }

        // gems
        fill(Color.rgb(90, 240, 150))
        for (gm in g.gems) c.drawCircle(gm.x, gm.y, 3.5f, p)

        // enemies
        for (e in g.enemies) {
            if (e.x < camX - 60 || e.x > camX + vw + 60 || e.y < camY - 60 || e.y > camY + vh + 60) continue
            fill(if (e.flash > 0f) Color.WHITE else e.type.color)
            c.drawCircle(e.x, e.y, e.type.r, p)
            if (e.slow > 0f) {
                fill(Color.argb(120, 150, 220, 255))
                c.drawCircle(e.x, e.y, e.type.r, p)
            }
            if (e.type == EType.BOSS || e.type == EType.BRUTE) {
                val r = e.type.r
                fill(Color.rgb(60, 20, 20))
                rect.set(e.x - r, e.y - r - 8f, e.x + r, e.y - r - 4f)
                c.drawRect(rect, p)
                fill(Color.rgb(230, 60, 60))
                rect.set(e.x - r, e.y - r - 8f, e.x - r + 2f * r * (e.hp / e.maxHp).coerceIn(0f, 1f), e.y - r - 4f)
                c.drawRect(rect, p)
            }
        }

        // projectiles
        for (pr in g.projs) {
            fill(pr.color)
            c.drawCircle(pr.x, pr.y, pr.r, p)
        }

        // blades
        val bc = g.bladeCount()
        if (bc > 0) {
            fill(Color.WHITE)
            for (i in 0 until bc) c.drawCircle(g.bladeX(i), g.bladeY(i), 7f, p)
        }

        // effects
        for (f in g.fx) {
            val k = (f.life / f.max).coerceIn(0f, 1f)
            if (f.kind == 0) {
                stroke(alpha(f.color, (255 * k).toInt()), 5f)
                c.drawCircle(f.x, f.y, f.r * (0.25f + 0.75f * (1f - k)), p)
            } else {
                stroke(alpha(f.color, (255 * k).toInt()), 3f)
                c.drawLine(f.x, f.y, f.x2, f.y2, p)
            }
        }

        // player
        val blink = g.invuln > 0f && ((g.time * 20f).toInt() % 2 == 0)
        fill(if (blink) Color.WHITE else g.hero.color)
        c.drawCircle(g.px, g.py, Game.PR, p)
        fill(Color.rgb(20, 22, 30))
        path.reset()
        val fx = cos(g.face)
        val fy = sin(g.face)
        path.moveTo(g.px + fx * (Game.PR + 6f), g.py + fy * (Game.PR + 6f))
        path.lineTo(g.px + fx * 4f - fy * 5f, g.py + fy * 4f + fx * 5f)
        path.lineTo(g.px + fx * 4f + fy * 5f, g.py + fy * 4f - fx * 5f)
        path.close()
        c.drawPath(path, p)

        // floating texts
        tp.textAlign = Paint.Align.CENTER
        tp.textSize = 11f
        for (t in g.texts) {
            tp.color = alpha(t.color, (255 * (t.life / 0.8f)).toInt())
            c.drawText(t.s, t.x, t.y, tp)
        }

        c.restore()
    }

    // ---------------------------------------------------------------- HUD

    private fun drawHud(c: Canvas) {
        val m = 14 * d
        val bw = width - 2 * m

        // HP bar
        fill(Color.rgb(50, 20, 24))
        rect.set(m, m, m + bw, m + 16 * d)
        c.drawRoundRect(rect, 6 * d, 6 * d, p)
        fill(Color.rgb(220, 60, 70))
        rect.set(m, m, m + bw * (g.hp / g.maxHp).coerceIn(0f, 1f), m + 16 * d)
        c.drawRoundRect(rect, 6 * d, 6 * d, p)
        tp.textAlign = Paint.Align.CENTER
        tp.color = Color.WHITE
        tp.textSize = 12 * d
        c.drawText("${g.hp.toInt()} / ${g.maxHp.toInt()}", width / 2f, m + 13 * d, tp)

        // XP bar
        val y2 = m + 22 * d
        fill(Color.rgb(20, 40, 36))
        rect.set(m, y2, m + bw, y2 + 8 * d)
        c.drawRoundRect(rect, 4 * d, 4 * d, p)
        fill(Color.rgb(90, 240, 150))
        rect.set(m, y2, m + bw * (g.xp.toFloat() / g.xpNeed).coerceIn(0f, 1f), y2 + 8 * d)
        c.drawRoundRect(rect, 4 * d, 4 * d, p)

        // info line
        tp.textSize = 13 * d
        tp.textAlign = Paint.Align.LEFT
        tp.color = Color.rgb(255, 215, 90)
        c.drawText("Lv ${g.level}", m, y2 + 28 * d, tp)
        tp.textAlign = Paint.Align.CENTER
        tp.color = Color.WHITE
        c.drawText("%d:%02d".format((g.time / 60f).toInt(), (g.time % 60f).toInt()), width / 2f, y2 + 28 * d, tp)
        tp.textAlign = Paint.Align.RIGHT
        tp.color = gray
        c.drawText("Kills ${g.kills}", width - m, y2 + 28 * d, tp)

        // lifesteal readout
        tp.textAlign = Paint.Align.LEFT
        tp.textSize = 12 * d
        tp.color = Color.rgb(90, 240, 120)
        c.drawText("Lifesteal ${(g.lifesteal * 100).toInt()}%", m, y2 + 48 * d, tp)

        // owned boons
        var y = y2 + 66 * d
        tp.textSize = 11 * d
        for (b in Boon.values()) {
            val s = g.stacks[b.ordinal]
            if (s <= 0) continue
            tp.color = alpha(b.kind.color, 230)
            c.drawText(if (b.maxStacks == 1) b.title else "${b.title} x$s", m, y, tp)
            y += 14 * d
        }

        // skill button
        val cx = skx()
        val cy = sky()
        val r = skr()
        fill(Color.argb(200, 30, 34, 46))
        c.drawCircle(cx, cy, r, p)
        rect.set(cx - r, cy - r, cx + r, cy + r)
        if (g.skillTimer > 0f) {
            fill(Color.argb(170, 0, 0, 0))
            c.drawArc(rect, -90f, 360f * (g.skillTimer / g.skillMax).coerceIn(0f, 1f), true, p)
            tp.textAlign = Paint.Align.CENTER
            tp.color = Color.WHITE
            tp.textSize = 20 * d
            c.drawText("${ceil(g.skillTimer).toInt()}", cx, cy + 7 * d, tp)
        } else {
            tp.textAlign = Paint.Align.CENTER
            tp.color = Color.WHITE
            tp.textSize = 11 * d
            c.drawText(g.hero.skillName, cx, cy + 4 * d, tp)
        }
        stroke(g.hero.color, 3 * d)
        c.drawCircle(cx, cy, r, p)

        // joystick
        if (joyId != -1 && g.phase == Phase.PLAY) {
            stroke(Color.argb(120, 255, 255, 255), 2 * d)
            c.drawCircle(joyOx, joyOy, 55 * d, p)
            fill(Color.argb(150, 255, 255, 255))
            c.drawCircle(joyTx, joyTy, 22 * d, p)
        }
    }

    // ---------------------------------------------------------------- input

    private fun resetJoy() {
        joyId = -1
        jvx = 0f
        jvy = 0f
    }

    private fun updateJoy(x: Float, y: Float) {
        val maxR = 55 * d
        var dx = x - joyOx
        var dy = y - joyOy
        val len = hypot(dx, dy)
        if (len > maxR) { // floating stick follows the finger
            joyOx += dx / len * (len - maxR)
            joyOy += dy / len * (len - maxR)
            dx = x - joyOx
            dy = y - joyOy
        }
        joyTx = joyOx + dx
        joyTy = joyOy + dy
        val l = hypot(dx, dy) / maxR
        if (l < 0.12f) {
            jvx = 0f
            jvy = 0f
        } else {
            val n = max(1f, hypot(dx, dy) / maxR)
            jvx = dx / maxR / n
            jvy = dy / maxR / n
        }
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val a = ev.actionMasked
        if (g.phase != Phase.PLAY) resetJoy()
        when (g.phase) {
            Phase.SELECT -> if (a == MotionEvent.ACTION_DOWN) {
                for (i in 0..2) if (cards[i].contains(ev.x, ev.y)) {
                    g.start(Hero.values()[i])
                    resetJoy()
                    break
                }
            }
            Phase.LEVELUP -> if (a == MotionEvent.ACTION_DOWN) {
                for (i in g.options.indices) if (cards[i].contains(ev.x, ev.y)) {
                    g.choose(i)
                    break
                }
            }
            Phase.DEAD -> if (a == MotionEvent.ACTION_DOWN && g.deadTime > 1f) g.phase = Phase.SELECT
            Phase.PLAY -> handlePlay(ev, a)
        }
        return true
    }

    private fun handlePlay(ev: MotionEvent, a: Int) {
        when (a) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = ev.actionIndex
                val x = ev.getX(i)
                val y = ev.getY(i)
                if (hypot(x - skx(), y - sky()) < skr() * 1.3f) {
                    g.useSkill()
                } else if (joyId == -1) {
                    joyId = ev.getPointerId(i)
                    joyOx = x; joyOy = y; joyTx = x; joyTy = y
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = ev.findPointerIndex(joyId)
                if (idx >= 0) updateJoy(ev.getX(idx), ev.getY(idx))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (ev.getPointerId(ev.actionIndex) == joyId) resetJoy()
            }
            MotionEvent.ACTION_CANCEL -> resetJoy()
        }
    }
}
