# Vector2D

A small 2D game engine for Kotlin, built to be **easy to read and easy to write**. One short file is a whole game. It runs on desktop, Android, iOS and the web (Kotlin Multiplatform + Compose Multiplatform), and on desktop it also runs **without Gradle** through plain Swing.

```kotlin
import vector2d.*

fun myGame() = game("Falling ball", 800, 500) {
    background = Color.hex("1b2238")
    gravity = 1400f

    rectangle(0, 230, 800, 40) { color = Color.GREEN; solid() }     // static floor

    circle(0, -100, 40) {                                            // falling red ball
        color = Color.RED
        physics()
        bounce = 0.6f
    }
}
```

## Features

- **Short, readable API.** `rectangle`, `circle`, `sprite`, `text`, `onUpdate`, `onKey`, `after`, `every`.
- **Real physics.** Box2D (vendored KBox2D) behind a simple wrapper: mass, density, bounce, friction, air drag, forces and impulses, center of mass, one-way platforms, collision layers and groups.
- **Joints.** Hinge, piston, spring, rod, rope, weld, wheel, pulley, mouse and friction joints.
- **Hitboxes.** Boxes, circles, polygons by local points, compound shapes, shapes baked from an image's alpha channel, and JSON import/export.
- **Sprites.** Sprite sheets with margins and spacing, cropping, named animations, and animated GIF playback (own GIF decoder, no dependencies).
- **Drawing groups**, camera, HUD pinning, rays, debug view (F1), tweens and timers.
- **Documentation** with every class, property and function and copy-ready recipes: open [`docs.html`](docs.html) in a browser.

## Run it

Desktop without Gradle (Java 17+ and `kotlinc`):

```bash
./run.sh            # Windows: run.bat
./run.sh mygame     # your own game from app/src/commonMain/kotlin/mygame/MyGame.kt
```

With Gradle (Compose Multiplatform, Gradle 8.10+):

```bash
gradle :app:run                      # desktop
gradle :app:assembleDebug            # Android APK
gradle :app:jsBrowserDevelopmentRun  # web
```

The repository also has a GitHub Actions workflow (`.github/workflows/build.yml`) that runs the tests, builds a desktop fat jar, an Android debug APK and the web distribution on every push.

## Project layout

| Folder | What is inside |
| --- | --- |
| `core` | The engine itself, pure Kotlin (`commonMain`), no UI dependencies. Includes the vendored Box2D port. |
| `compose` | Compose Multiplatform view and renderer: Android, iOS, desktop, web. |
| `swing` | Desktop launcher that needs no Gradle. |
| `app` | Examples (platformer, clicker, sandbox) and your game template (`mygame/MyGame.kt`). |
| `iosApp` | Minimal Xcode host for the iOS build. |

## Status

| Platform | State |
| --- | --- |
| Desktop (Swing, no Gradle) | Used and tested daily |
| Desktop (Compose) | Builds and runs |
| Android | APK builds, not yet tested on a device |
| Web | Under work: the build is being fixed |
| iOS | Compiles only on macOS CI, not tested |

The engine core has an automated test suite (`gradle :core:desktopTest`).

## License

MIT, see [`LICENSE`](LICENSE). The bundled Box2D port keeps its own license in [`core/THIRD_PARTY`](core/THIRD_PARTY/box2d-LICENSE.txt).
