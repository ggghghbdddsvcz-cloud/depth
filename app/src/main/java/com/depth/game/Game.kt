package com.depth.game

import android.graphics.Color
import kotlin.math.*
import kotlin.random.Random

class Enemy(var x: Float, var y: Float, val type: EType, var hp: Float, val dmg: Float) {
    val maxHp = hp
    var vx = 0f
    var vy = 0f
    var flash = 0f
    var slow = 0f
    var atkCd = 0f
    var bladeCd = 0f
    var dead = false
}

class Proj(
    var x: Float, var y: Float, val vx: Float, val vy: Float, val dmg: Float,
    var life: Float, var pierce: Int, val splash: Float, val color: Int, val r: Float
) {
    val hit = HashSet<Enemy>()
}

class Gem(var x: Float, var y: Float, val xp: Int) {
    var taken = false
}

/** kind 0 = expanding ring, kind 1 = line (lightning) */
class Fx(
    val kind: Int, val x: Float, val y: Float, val x2: Float, val y2: Float,
    val r: Float, var life: Float, val max: Float, val color: Int
)

class FText(var x: Float, var y: Float, val s: String, var life: Float, val color: Int)

class Game {
    companion object {
        const val WORLD = 1800f
        const val PR = 15f
        const val MAX_ENEMIES = 380
        private const val CELL = 48f
        private val GN = (WORLD / CELL).toInt() + 1
    }

    private val tau = (2.0 * PI).toFloat()
    private val rnd = Random(System.nanoTime())

    var phase = Phase.SELECT
    var hero = Hero.KNIGHT

    // player
    var px = WORLD / 2
    var py = WORLD / 2
    var face = 0f
    var hp = 100f
    var maxHp = 100f
    var speedMul = 1f
    var dmgMul = 1f
    var atkMul = 1f
    var lifesteal = 0f
    var crit = 0f
    var pickup = 90f
    var cdr = 0f
    var dmgTaken = 1f
    val stacks = IntArray(Boon.values().size)

    // progression
    var level = 1
    var xp = 0
    var xpNeed = 10
    private var pending = 0
    var options: List<Boon> = emptyList()

    // run stats
    var time = 0f
    var kills = 0
    var totalDamage = 0f
    var deadTime = 0f

    // timers
    var skillTimer = 0f
    var skillMax = 1f
    private var atkTimer = 0f
    var invuln = 0f
    private var usedWind = false
    var bladeAng = 0f
    private var spawnTimer = 0.5f
    private var nextBoss = 60f
    private var chainTimer = 1f
    private var auraTimer = 0.5f
    private var healAccum = 0f
    private var healTick = 0f

    val enemies = ArrayList<Enemy>()
    val projs = ArrayList<Proj>()
    val gems = ArrayList<Gem>()
    val fx = ArrayList<Fx>()
    val texts = ArrayList<FText>()

    private val head = IntArray(GN * GN)
    private var nxt = IntArray(MAX_ENEMIES + 64)

    private fun need(l: Int): Int = (6 + l * 4 + l * l * 0.35f).toInt()

    fun start(h: Hero) {
        hero = h
        px = WORLD / 2; py = WORLD / 2; face = 0f
        maxHp = h.hp; hp = maxHp
        speedMul = 1f; dmgMul = 1f; atkMul = 1f
        lifesteal = h.lifesteal; crit = h.crit
        pickup = 90f; cdr = 0f; dmgTaken = 1f
        stacks.fill(0)
        level = 1; xp = 0; xpNeed = need(1); pending = 0
        time = 0f; kills = 0; totalDamage = 0f; deadTime = 0f
        skillTimer = 0f; atkTimer = 0f; invuln = 0f; usedWind = false
        bladeAng = 0f; spawnTimer = 0.5f; nextBoss = 60f
        chainTimer = 1f; auraTimer = 0.5f; healAccum = 0f; healTick = 0f
        enemies.clear(); projs.clear(); gems.clear(); fx.clear(); texts.clear()
        options = emptyList()
        phase = Phase.PLAY
    }

    // ---------------------------------------------------------------- update

    fun update(dt: Float, jx: Float, jy: Float, vw: Float, vh: Float) {
        if (phase == Phase.DEAD) { deadTime += dt; return }
        if (phase != Phase.PLAY) return

        time += dt
        val sp = hero.speed * speedMul
        px = (px + jx * sp * dt).coerceIn(PR, WORLD - PR)
        py = (py + jy * sp * dt).coerceIn(PR, WORLD - PR)
        if (jx != 0f || jy != 0f) face = atan2(jy, jx)

        invuln -= dt
        skillTimer = max(0f, skillTimer - dt)
        atkTimer -= dt

        val rg = stacks[Boon.REGEN.ordinal]
        if (rg > 0) heal(1.5f * rg * dt)

        spawn(dt, vw, vh)
        autoAttack()
        passives(dt)
        moveEnemies(dt)
        separate()
        projectiles(dt)
        collectGems(dt)
        tickFx(dt)
        enemies.removeAll { it.dead }

        healTick += dt
        if (healTick >= 0.7f) {
            if (healAccum >= 1f) {
                texts.add(FText(px + rnd.nextFloat() * 20f - 10f, py - 24f, "+" + healAccum.toInt(), 0.8f, Color.rgb(90, 240, 120)))
            }
            healAccum = 0f
            healTick = 0f
        }

        if (hp <= 0f) onDeath()
    }

    // ---------------------------------------------------------------- spawning

    private fun spawn(dt: Float, vw: Float, vh: Float) {
        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = max(0.12f, 0.95f - time / 130f)
            val n = 1 + (time / 40f).toInt()
            repeat(n) {
                if (enemies.size < MAX_ENEMIES) spawnAt(pickType(), vw, vh)
            }
        }
        if (time >= nextBoss) {
            nextBoss += 75f
            spawnAt(EType.BOSS, vw, vh)
        }
    }

    private fun pickType(): EType {
        val t = time
        val r = rnd.nextFloat()
        return when {
            t > 120f && r < 0.15f -> EType.WRAITH
            t > 60f && r < 0.30f -> EType.BRUTE
            t > 20f && r < 0.45f -> EType.RUNNER
            else -> EType.GRUNT
        }
    }

    private fun spawnAt(type: EType, vw: Float, vh: Float) {
        val a = rnd.nextFloat() * tau
        val r = hypot(vw, vh) / 2f + 30f
        val x = (px + cos(a) * r).coerceIn(10f, WORLD - 10f)
        val y = (py + sin(a) * r).coerceIn(10f, WORLD - 10f)
        val hs = 1f + time / 80f
        val ds = 1f + time / 240f
        enemies.add(Enemy(x, y, type, type.hp * hs, type.dmg * ds))
    }

    // ---------------------------------------------------------------- combat

    private fun nearest(range: Float): Enemy? {
        var best: Enemy? = null
        var bd = range
        for (e in enemies) {
            if (e.dead) continue
            val dd = hypot(e.x - px, e.y - py) - e.type.r
            if (dd < bd) { bd = dd; best = e }
        }
        return best
    }

    fun hitEnemy(
        e: Enemy, base: Float, kb: Float = 0f, allowCrit: Boolean = true,
        fromX: Float = px, fromY: Float = py
    ) {
        if (e.dead) return
        var dmg = base * dmgMul * (1f + 0.05f * (level - 1))
        if (allowCrit && rnd.nextFloat() < crit) dmg *= 2f
        val dealt = min(dmg, e.hp)
        e.hp -= dmg
        e.flash = 0.08f
        totalDamage += dealt
        heal(dealt * lifesteal) // lifesteal works on every damage source
        if (kb > 0f) {
            val resist = if (e.type == EType.BOSS) 0.15f else 1f
            val dx = e.x - fromX
            val dy = e.y - fromY
            val dd = max(0.001f, hypot(dx, dy))
            e.vx += dx / dd * kb * resist
            e.vy += dy / dd * kb * resist
        }
        if (e.hp <= 0f) kill(e)
    }

    fun heal(a: Float) {
        if (a <= 0f || hp >= maxHp) return
        val h = min(a, maxHp - hp)
        hp += h
        healAccum += h
    }

    private fun kill(e: Enemy) {
        if (e.dead) return
        e.dead = true
        kills++
        if (gems.size < 350) gems.add(Gem(e.x, e.y, e.type.xp)) else addXp(e.type.xp)
    }

    private fun damagePlayer(e: Enemy) {
        e.atkCd = 0.8f
        if (invuln > 0f) return
        hp -= e.dmg * dmgTaken
        invuln = 0.15f
        val th = stacks[Boon.THORNS.ordinal]
        if (th > 0) hitEnemy(e, 8f * th, allowCrit = false)
    }

    private fun autoAttack() {
        if (atkTimer > 0f) return
        val interval = hero.interval / atkMul
        when (hero) {
            Hero.KNIGHT -> {
                var any = false
                for (e in enemies) {
                    if (!e.dead && hypot(e.x - px, e.y - py) < hero.range + e.type.r) {
                        any = true
                        hitEnemy(e, hero.damage, kb = 70f)
                    }
                }
                if (any) {
                    fx.add(Fx(0, px, py, 0f, 0f, hero.range, 0.18f, 0.18f, hero.color))
                    atkTimer = interval
                }
            }
            Hero.RANGER -> {
                val t = nearest(hero.range) ?: return
                val a = atan2(t.y - py, t.x - px)
                projs.add(Proj(px, py, cos(a) * 650f, sin(a) * 650f, hero.damage, 1.0f, 2, 0f, hero.color, 4f))
                atkTimer = interval
            }
            Hero.MAGE -> {
                val t = nearest(hero.range) ?: return
                val a = atan2(t.y - py, t.x - px)
                projs.add(Proj(px, py, cos(a) * 340f, sin(a) * 340f, hero.damage, 1.6f, 1, 70f, hero.color, 7f))
                atkTimer = interval
            }
        }
    }

    fun useSkill() {
        if (phase != Phase.PLAY || skillTimer > 0f) return
        skillMax = hero.skillCd * max(0.4f, 1f - cdr)
        skillTimer = skillMax
        when (hero) {
            Hero.KNIGHT -> {
                fx.add(Fx(0, px, py, 0f, 0f, 230f, 0.35f, 0.35f, hero.color))
                for (e in enemies) {
                    if (!e.dead && hypot(e.x - px, e.y - py) < 230f + e.type.r) hitEnemy(e, 45f, kb = 420f)
                }
            }
            Hero.RANGER -> {
                val n = 18
                for (i in 0 until n) {
                    val a = i * tau / n
                    projs.add(Proj(px, py, cos(a) * 520f, sin(a) * 520f, 14f, 0.9f, 4, 0f, hero.color, 5f))
                }
                fx.add(Fx(0, px, py, 0f, 0f, 120f, 0.3f, 0.3f, hero.color))
            }
            Hero.MAGE -> {
                fx.add(Fx(0, px, py, 0f, 0f, 270f, 0.4f, 0.4f, hero.color))
                for (e in enemies) {
                    if (!e.dead && hypot(e.x - px, e.y - py) < 270f + e.type.r) {
                        hitEnemy(e, 32f, kb = 120f)
                        e.slow = 3f
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- passives

    fun bladeCount(): Int {
        val s = stacks[Boon.BLADES.ordinal]
        return if (s > 0) s + 1 else 0
    }

    fun bladeRadius(): Float = 62f + 5f * stacks[Boon.BLADES.ordinal]
    fun bladeX(i: Int): Float = px + cos(bladeAng + i * tau / bladeCount()) * bladeRadius()
    fun bladeY(i: Int): Float = py + sin(bladeAng + i * tau / bladeCount()) * bladeRadius()
    fun auraRadius(): Float = 90f + 12f * stacks[Boon.AURA.ordinal]

    private fun passives(dt: Float) {
        // Spinning blades
        val bc = bladeCount()
        if (bc > 0) {
            bladeAng += 3.8f * dt
            val dmg = 9f + 3f * stacks[Boon.BLADES.ordinal]
            for (i in 0 until bc) {
                val bx = bladeX(i)
                val by = bladeY(i)
                for (e in enemies) {
                    if (!e.dead && e.bladeCd <= 0f && hypot(e.x - bx, e.y - by) < e.type.r + 8f) {
                        hitEnemy(e, dmg, kb = 50f)
                        e.bladeCd = 0.35f
                    }
                }
            }
        }
        // Storm chain
        val cs = stacks[Boon.CHAIN.ordinal]
        if (cs > 0) {
            chainTimer -= dt
            if (chainTimer <= 0f) {
                chainTimer = max(0.6f, 1.8f - 0.2f * cs)
                chain(cs)
            }
        }
        // Crimson aura
        val au = stacks[Boon.AURA.ordinal]
        if (au > 0) {
            auraTimer -= dt
            if (auraTimer <= 0f) {
                auraTimer = 0.5f
                val rad = auraRadius()
                val dmg = 4f + 3f * au
                for (e in enemies) {
                    if (!e.dead && hypot(e.x - px, e.y - py) < rad + e.type.r) hitEnemy(e, dmg, allowCrit = false)
                }
            }
        }
    }

    private fun chain(stack: Int) {
        val n = 2 + stack
        val dmg = 14f + 5f * stack
        var cx = px
        var cy = py
        var range = 330f
        val used = ArrayList<Enemy>()
        repeat(n) {
            var best: Enemy? = null
            var bd = range
            for (e in enemies) {
                if (e.dead || used.contains(e)) continue
                val dd = hypot(e.x - cx, e.y - cy)
                if (dd < bd) { bd = dd; best = e }
            }
            val t = best ?: return
            fx.add(Fx(1, cx, cy, t.x, t.y, 0f, 0.15f, 0.15f, Color.rgb(255, 240, 120)))
            hitEnemy(t, dmg, allowCrit = false)
            used.add(t)
            cx = t.x
            cy = t.y
            range = 170f
        }
    }

    // ---------------------------------------------------------------- movement

    private fun moveEnemies(dt: Float) {
        for (e in enemies) {
            if (e.dead) continue
            e.flash -= dt
            e.slow -= dt
            e.atkCd -= dt
            e.bladeCd -= dt
            val dx = px - e.x
            val dy = py - e.y
            val dd = max(0.001f, hypot(dx, dy))
            val sp = e.type.speed * (if (e.slow > 0f) 0.4f else 1f)
            var mx = e.vx
            var my = e.vy
            if (dd > e.type.r + PR * 0.6f) {
                mx += dx / dd * sp
                my += dy / dd * sp
            }
            e.x = (e.x + mx * dt).coerceIn(0f, WORLD)
            e.y = (e.y + my * dt).coerceIn(0f, WORLD)
            val k = max(0f, 1f - 9f * dt)
            e.vx *= k
            e.vy *= k
            if (dd < e.type.r + PR && e.atkCd <= 0f) damagePlayer(e)
        }
    }

    /** Spatial-hash separation so the horde spreads into a ring instead of one blob. */
    private fun separate() {
        val n = enemies.size
        if (n < 2) return
        if (nxt.size < n) nxt = IntArray(n * 2)
        java.util.Arrays.fill(head, -1)
        for (i in 0 until n) {
            val e = enemies[i]
            val cx = (e.x / CELL).toInt().coerceIn(0, GN - 1)
            val cy = (e.y / CELL).toInt().coerceIn(0, GN - 1)
            val c = cy * GN + cx
            nxt[i] = head[c]
            head[c] = i
        }
        for (i in 0 until n) {
            val a = enemies[i]
            val cx = (a.x / CELL).toInt().coerceIn(0, GN - 1)
            val cy = (a.y / CELL).toInt().coerceIn(0, GN - 1)
            for (gy in max(0, cy - 1)..min(GN - 1, cy + 1)) {
                for (gx in max(0, cx - 1)..min(GN - 1, cx + 1)) {
                    var j = head[gy * GN + gx]
                    while (j != -1) {
                        if (j > i) {
                            val b = enemies[j]
                            var dx = b.x - a.x
                            var dy = b.y - a.y
                            val minD = (a.type.r + b.type.r) * 0.9f
                            var d2 = dx * dx + dy * dy
                            if (d2 < minD * minD) {
                                if (d2 < 0.01f) {
                                    dx = rnd.nextFloat() - 0.5f
                                    dy = rnd.nextFloat() - 0.5f
                                    d2 = dx * dx + dy * dy + 0.001f
                                }
                                val d = sqrt(d2)
                                val push = (minD - d) * 0.5f
                                val nx = dx / d
                                val ny = dy / d
                                // heavier enemies get pushed less
                                val wa = b.type.r / (a.type.r + b.type.r)
                                val wb = 1f - wa
                                a.x -= nx * push * 2f * wa
                                a.y -= ny * push * 2f * wa
                                b.x += nx * push * 2f * wb
                                b.y += ny * push * 2f * wb
                            }
                        }
                        j = nxt[j]
                    }
                }
            }
        }
    }

    private fun projectiles(dt: Float) {
        for (p in projs) {
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            if (p.x < 0f || p.y < 0f || p.x > WORLD || p.y > WORLD) p.life = 0f
            if (p.life <= 0f) continue
            for (e in enemies) {
                if (e.dead || p.hit.contains(e)) continue
                if (hypot(e.x - p.x, e.y - p.y) < e.type.r + p.r) {
                    if (p.splash > 0f) {
                        explode(p)
                        p.life = 0f
                        break
                    }
                    hitEnemy(e, p.dmg, kb = 40f, fromX = p.x, fromY = p.y)
                    p.hit.add(e)
                    p.pierce--
                    if (p.pierce <= 0) {
                        p.life = 0f
                        break
                    }
                }
            }
        }
        projs.removeAll { it.life <= 0f }
    }

    private fun explode(p: Proj) {
        fx.add(Fx(0, p.x, p.y, 0f, 0f, p.splash, 0.22f, 0.22f, p.color))
        for (e in enemies) {
            if (!e.dead && hypot(e.x - p.x, e.y - p.y) < p.splash + e.type.r) {
                hitEnemy(e, p.dmg, kb = 60f, fromX = p.x, fromY = p.y)
            }
        }
    }

    private fun collectGems(dt: Float) {
        for (gm in gems) {
            val dx = px - gm.x
            val dy = py - gm.y
            val dd = hypot(dx, dy)
            if (dd < pickup && dd > 0.001f) {
                val s = 300f * dt
                gm.x += dx / dd * s
                gm.y += dy / dd * s
            }
            if (dd < PR + 4f) {
                gm.taken = true
                addXp(gm.xp)
            }
        }
        gems.removeAll { it.taken }
    }

    private fun tickFx(dt: Float) {
        for (f in fx) f.life -= dt
        fx.removeAll { it.life <= 0f }
        for (t in texts) { t.life -= dt; t.y -= 26f * dt }
        texts.removeAll { it.life <= 0f }
    }

    // ---------------------------------------------------------------- progression

    private fun addXp(n: Int) {
        xp += n
        while (xp >= xpNeed) {
            xp -= xpNeed
            level++
            xpNeed = need(level)
            pending++
        }
        if (pending > 0 && phase == Phase.PLAY) openLevelUp()
    }

    private fun openLevelUp() {
        phase = Phase.LEVELUP
        options = Boon.values()
            .filter { stacks[it.ordinal] < it.maxStacks }
            .shuffled(rnd)
            .take(3)
        if (options.isEmpty()) { // everything maxed: free heal instead
            heal(maxHp * 0.3f)
            pending = 0
            phase = Phase.PLAY
        }
    }

    fun choose(i: Int) {
        if (phase != Phase.LEVELUP || i !in options.indices) return
        applyBoon(options[i])
        heal(maxHp * 0.1f)
        pending--
        if (pending > 0) openLevelUp() else phase = Phase.PLAY
    }

    private fun applyBoon(b: Boon) {
        stacks[b.ordinal]++
        when (b) {
            Boon.DAMAGE -> dmgMul += 0.15f
            Boon.FRENZY -> atkMul += 0.15f
            Boon.VITALITY -> { maxHp += 25f; hp += 25f }
            Boon.SWIFT -> speedMul += 0.10f
            Boon.BLOOD -> lifesteal = min(0.6f, lifesteal + 0.05f)
            Boon.KEEN -> crit = min(0.8f, crit + 0.08f)
            Boon.MAGNET -> pickup += 40f
            Boon.HASTE -> cdr = min(0.6f, cdr + 0.12f)
            Boon.IRON -> dmgTaken = max(0.3f, dmgTaken * 0.92f)
            else -> {} // passives are driven by their stack count
        }
    }

    private fun onDeath() {
        if (stacks[Boon.WIND.ordinal] > 0 && !usedWind) {
            usedWind = true
            hp = maxHp * 0.6f
            invuln = 2.5f
            fx.add(Fx(0, px, py, 0f, 0f, 300f, 0.5f, 0.5f, Color.rgb(255, 215, 90)))
            for (e in enemies) {
                if (!e.dead && hypot(e.x - px, e.y - py) < 300f + e.type.r) hitEnemy(e, 80f, kb = 500f, allowCrit = false)
            }
            return
        }
        hp = 0f
        phase = Phase.DEAD
        deadTime = 0f
    }
}
