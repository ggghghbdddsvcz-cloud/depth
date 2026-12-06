package com.depth.game

import android.graphics.Color

enum class Phase { SELECT, PLAY, LEVELUP, DEAD }

enum class Hero(
    val title: String,
    val role: String,
    val blurb: String,
    val skillName: String,
    val skillText: String,
    val color: Int,
    val hp: Float,
    val speed: Float,
    val damage: Float,
    val interval: Float,
    val range: Float,
    val skillCd: Float,
    val lifesteal: Float,
    val crit: Float
) {
    KNIGHT(
        "Knight", "Tank / Melee",
        "Slashes everything around him. Tough, and sustains himself with built-in lifesteal.",
        "Shockwave", "Blasts nearby enemies away with heavy damage.",
        Color.rgb(90, 170, 255), 160f, 185f, 15f, 0.75f, 95f, 9f, 0.05f, 0.05f
    ),
    RANGER(
        "Ranger", "Fast / Ranged",
        "Rapid piercing arrows at the nearest enemy. Fragile but very mobile.",
        "Arrow Storm", "Fires a ring of piercing arrows in every direction.",
        Color.rgb(110, 220, 110), 95f, 225f, 9f, 0.32f, 430f, 8f, 0f, 0.15f
    ),
    MAGE(
        "Mage", "Burst / AoE",
        "Slow explosive bolts that splash on impact. Great against crowds.",
        "Frost Nova", "Freezes and damages everything around you.",
        Color.rgb(190, 120, 255), 105f, 200f, 17f, 0.95f, 360f, 10f, 0f, 0.08f
    )
}

enum class EType(
    val r: Float, val speed: Float, val hp: Float, val dmg: Float, val xp: Int, val color: Int
) {
    GRUNT(13f, 70f, 20f, 8f, 1, Color.rgb(210, 70, 70)),
    RUNNER(10f, 125f, 11f, 6f, 1, Color.rgb(240, 160, 50)),
    BRUTE(21f, 52f, 95f, 16f, 4, Color.rgb(150, 80, 200)),
    WRAITH(12f, 100f, 30f, 11f, 2, Color.rgb(70, 200, 200)),
    BOSS(42f, 48f, 1300f, 28f, 40, Color.rgb(120, 20, 40))
}

enum class BoonKind(val label: String, val color: Int) {
    PASSIVE("PASSIVE", Color.rgb(255, 190, 60)),
    BOOST("BOOST", Color.rgb(90, 200, 255))
}

enum class Boon(
    val title: String,
    val kind: BoonKind,
    val text: String,
    val maxStacks: Int
) {
    // Passives
    BLADES("Spinning Blades", BoonKind.PASSIVE, "Blades orbit you and shred anything close. +1 blade per stack.", 6),
    THORNS("Thorned Hide", BoonKind.PASSIVE, "Enemies that hit you take damage back.", 5),
    REGEN("Troll Blood", BoonKind.PASSIVE, "Regenerate 1.5 HP per second per stack.", 5),
    CHAIN("Storm Chain", BoonKind.PASSIVE, "Lightning arcs between nearby enemies. More stacks = more jumps and damage.", 5),
    AURA("Crimson Aura", BoonKind.PASSIVE, "A damaging aura surrounds you. Every tick feeds your lifesteal.", 5),
    WIND("Second Wind", BoonKind.PASSIVE, "Once per run, revive with 60% HP and blast enemies away.", 1),

    // Boosts
    DAMAGE("Sharpened Edge", BoonKind.BOOST, "+15% damage.", 99),
    FRENZY("Frenzy", BoonKind.BOOST, "+15% attack speed.", 99),
    VITALITY("Vitality", BoonKind.BOOST, "+25 max HP and heal 25.", 99),
    SWIFT("Fleet Foot", BoonKind.BOOST, "+10% move speed.", 8),
    BLOOD("Bloodthirst", BoonKind.BOOST, "+5% lifesteal. Heal from all damage you deal.", 12),
    KEEN("Keen Eye", BoonKind.BOOST, "+8% critical chance (crits deal double).", 8),
    MAGNET("Magnetism", BoonKind.BOOST, "+40 pickup range for XP gems.", 5),
    HASTE("Quickened", BoonKind.BOOST, "Skill cooldown -12%.", 5),
    IRON("Iron Skin", BoonKind.BOOST, "Take 8% less damage.", 6)
}
