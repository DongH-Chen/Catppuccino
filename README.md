# 🐱🐱 Catppuccino 🐱🐱

![Cat skins](doc/cats_preview.png)

A lightweight and adorable desktop virtual pet cat. It will roam freely on your desktop, play, sleep, and keep you
company during your work or study time, bringing a touch of relaxation and delight.

## Preview

![video.gif](doc/video.gif)

![Cat skins](doc/cats_preview.png)

## Feature

- **Adorable Interactions**: The kitten has multiple states, including walking, stretching, napping.
- **Desktop Roaming**: It intelligently moves around the edges of your screen without interrupting your work.
- **Low Resource Usage**: Built with Java **Swing**, it uses minimal system resources.
- **Cross-Platform**: Supports Windows, macOS and Linux.
- **Four Skins Are Randomly Selected**: calico cat, grey tabby cat, orange cat and white cat.
- **Scheduled Feeding**: There is no fullness score or cap. A meal becomes due 15 minutes after the previous meal began; for a new pet, the first meal is due 15 minutes after launch. Click the cat bowl to add a portion of kibble, and a kitten whose meal is due will walk over and play its dedicated eating animation for the full meal duration. If the bowl is empty when the meal is due, the kitten waits and eats as soon as food is added. If the bowl is moved mid-meal, the kitten pauses eating, catches up to the bowl and finishes its remaining time there.
- **No dependencies**: No additional third-party library dependencies, run out of box.

## Sprite Resources

- `src/main/resources/sprites/cats/*.png`: one sprite sheet per cat, holding all of that cat's animation frames. Cat types are discovered from the PNG file names in this directory.
- `src/main/resources/sprites/common.png`: frames shared by every cat (`zzz`, `heart`), stored only once.
- `src/main/resources/sprites/bowl.png`: the two-frame 32×32 food-bowl sheet (empty and filled), scaled up with nearest-neighbour interpolation in game.
- `src/main/resources/sprites.properties`: the sheet layout read by `ResourcesLoader`; frame counts come from `Behave` and `BubbleState`.

The original sheets were packed from the previous per-frame images by `tools/build_sprite_sheets.py`; the new
`EATING` row (row 10) was then added to every skin as described below.

### Cat Bowl Art

![Empty and filled cat bowl](art/cat_bowl_preview.png)

The bowl is a 32×32 pixel-art sprite with a mint ceramic body, cream rim and a small fish emblem. The editable
two-frame Pixelorama project lives in `art/cat_bowl.pxo`; `art/cat_bowl_in_pixelorama.png` shows it opened in
Pixelorama v1.2.4. Frame 1 is the empty bowl and frame 2 adds the golden kibble mound.

### Cat Eating Animation

![Eating animation for all four cat skins](art/cat_eating_preview.png)

Every cat sheet is now 128×352 pixels: the original ten rows are unchanged, and row 10 holds a new four-frame
`EATING` animation (32×32 per frame). The frames alternate between an upright ready pose and a lowered head with a
little pink tongue and closed eyes, forming a one-second head-bob loop at 8 game ticks per frame. The editable
Pixelorama projects used to update the four sheets are in `art/eating/`; `art/cat_eating_in_pixelorama.png` shows
the updated orange sheet opened in Pixelorama v1.2.4.

## Quick Start

### Prerequisites

- Java 25

## Installation & Running

**Run the application**

```cmd
    # powershell
    .\gradlew.bat run
```
```
    # bash
    ./gradlew run
```

The Gradle run task and generated start scripts use `-XX:+UseSerialGC -Xms16m -Xmx64m`, configured in
`build.gradle.kts`. A single-threaded collector and a compact heap keep the JVM's committed memory low for this small
desktop pet. Pass the same options as JVM arguments if you launch the jar or a jpackage image directly.

## How to Use

- **Interact**: Try clicking or dragging the kitten with your mouse to see its reactions! Right-click the kitten (or use the tray icon) to exit.

- **Feed**: Click the bowl beside the kitten to add one portion of kibble, up to 3 portions. The small gold pips under
  the bowl show how many portions are left. Feeding follows a 15-minute schedule instead of a fullness value: once
  15 minutes have passed since the previous meal began, the kitten stops what it is doing and walks to the bowl
  if food is available. If the bowl is empty at that time, it remains due and eats as soon as you add food. One
  portion is eaten over the full `EATING` animation, and the next 15-minute interval starts when that
  meal begins. If you drag the bowl away while the kitten is eating, its meal timer pauses, it walks to the bowl's
  new position, and then resumes eating for the time that was left. You can also drag the bowl before a meal to
  choose where the kitten should go.

- **Ignore It**: Don't worry, it will entertain itself happily without getting in your way.

The last meal time, leftover food and bowl position are saved in `~/.catppuccino/state.properties`, so time spent
closed counts towards the 15-minute interval. State files from older versions are accepted: their satiety fields are
ignored and a fresh 15-minute interval starts. Delete that file to start again with a fresh schedule and an empty bowl.

Food-added and meal-finished notifications are published asynchronously through `AsyncEvent` on Swing's single
event-dispatch thread and persisted by `PetStatePersister`; no worker threads or executors are created for these events.

Enjoy!

![Cat skins](doc/cats_preview.png)
