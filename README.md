# Depth

A small roguelike for Android written in Kotlin (plain Canvas, no dependencies).

- Pick one of 3 heroes: **Knight** (melee tank), **Ranger** (piercing arrows), **Mage** (explosive bolts)
- Each hero has an active skill button (Shockwave / Arrow Storm / Frost Nova)
- Enemies charge you in growing hordes, with bosses every 75 seconds
- Kill enemies -> XP gems -> level up -> choose 1 of 3 boon cards (passive or boost, permanent for the run)
- Lifesteal heals you from every damage source, including blades, aura, chain lightning and thorns
- Drag anywhere to move (floating joystick), attacks are automatic

## Build

GitHub Actions builds a debug APK on every push (Actions tab -> latest run -> `depth-debug-apk`).

Locally: open in Android Studio, or run `gradle assembleDebug` (Gradle 8.7, JDK 17).

## Push

Run `push.bat` (optionally with a commit message: `push.bat my message`).
