# 🐱🐱 Catppuccino 🐱🐱

**English** | [简体中文](README.zh-CN.md)

![Cat skins](doc/cats_preview.png)

A lightweight and adorable desktop virtual pet cat. It will roam freely on your desktop, play, sleep, and keep you
company during your work or study time, bringing a touch of relaxation and delight.

## Preview

![video.gif](doc/video.gif)

![Cat skins](doc/cats_preview.png)

## Feature

- **Adorable Interactions**: The kitten has multiple states, including walking, stretching, napping.
- **Mood & Reactions**: A new kitten starts with **50 / 100** mood, and loses one point for every two minutes
  that pass, including time while the app is closed. Mood never goes below 0. Below 50, a click gets the tousled
  **messy** bubble; at 50 or above it gets the **heart** bubble. Petting restores 5 mood, adding a portion of
  food restores 10, and finishing a meal restores 5 more, up to 100.
- **Desktop Roaming**: It intelligently moves around the edges of your screen without interrupting your work.
- **Follow Pointer**: Turn on **Follow pointer** from the tray menu or Settings window and the kitten walks toward
  the mouse pointer. When the pointer stops, the kitten settles at that spot, lies down and curls up or falls asleep.
  Moving the pointer wakes it again. A due meal, dragging the cat and **Do not disturb** temporarily take priority;
  following resumes once they are done.
- **Low Resource Usage**: Built with Java **Swing**, it uses minimal system resources.
- **Cross-Platform**: Supports Windows, macOS and Linux.
- **Chooseable Skins**: calico cat, grey tabby cat, orange cat and white cat can be picked from the tray menu or the
  Settings window. The food bowl can also use the Lavender, Mint, Pumpkin or Sakura skin. Saved selections are
  restored on the next launch; the `Random` option keeps the original random-skin behaviour.
- **Settings & Tray Menu**: Double-click the tray icon to open the Settings window, or right-click it to use the menu
  for **Cat skin**, **Bowl skin**, **Always on top**, **Do not disturb**, **Follow pointer** and **Exit**. Every
  change is saved immediately.
- **Do Not Disturb**: Enabling this mode puts the kitten to sleep straight away and keeps it asleep: feeding, roaming,
  following, animation transitions and pointer reactions are suspended, and petting or feeding cannot raise its mood.
  Disable it to return to normal behaviour. Mood still ages while resting.
- **Scheduled Feeding**: There is no fullness score or cap. A meal becomes due 15 minutes after the previous meal began; for a new pet, the first meal is due 15 minutes after launch. Click the cat bowl to add a portion of kibble, and a kitten whose meal is due will walk over and play its dedicated eating animation for the full meal duration. If the bowl is empty when the meal is due, the kitten waits and eats as soon as food is added. If the bowl is moved mid-meal, the kitten pauses eating, catches up to the bowl and finishes its remaining time there.
- **No dependencies**: No additional third-party library dependencies, run out of box.

## Project Structure

The production code is split into focused packages under `src/main/java/dev/cdh`:

| Package | Responsibility |
| --- | --- |
| `dev.cdh` | `Main`, the minimal executable entry point |
| `dev.cdh.app` | Application composition root and timer-driven runtime |
| `dev.cdh.cat` | Cat state, behaviour rules, animation, mood, movement, feeding behaviour, pointer following, window and painting |
| `dev.cdh.feeding` | Feeding schedule, bowl model and window, and feeding events |
| `dev.cdh.settings` | Settings model, persistence, runtime application, settings window and tray menu |
| `dev.cdh.persistence` | Pet state storage and periodic saving |
| `dev.cdh.resources` | Sprite-sheet loading and skin metadata |
| `dev.cdh.event` | Asynchronous event delivery |
| `dev.cdh.constants` | Shared animation, layout and state constants |

Tests mirror these packages. `Main` only delegates to `CatppuccinoApplication`, so startup wiring and lifecycle
concerns stay out of the entry point.

## Sprite Resources

- `src/main/resources/sprites/cats/*.png`: one sprite sheet per cat, holding all of that cat's animation frames. Cat types are discovered from the PNG file names in this directory.
- `src/main/resources/sprites/common.png`: frames shared by every cat (`zzz`, `heart`, `messy`), stored only once.
- `src/main/resources/sprites/bowls/*.png`: one two-frame 32×32 food-bowl sheet per bowl skin (empty and filled), scaled up with nearest-neighbour interpolation in game. Bowl types are discovered from the PNG file names in this directory.
- `src/main/resources/sprites.properties`: the sheet layout read by `ResourcesLoader`; frame counts come from `Behave` and `BubbleState`.

The original sheets were packed from the previous per-frame images by `tools/build_sprite_sheets.py`; the new
`EATING` row (row 10) was then added to every skin as described below.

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

- **Interact**: Try clicking or dragging the kitten with your mouse to see its reactions! A click looks at the mood
  before its reward is applied: below 50 shows the **messy** bubble, while 50 or above shows the **heart** bubble.
  Each click then adds 5 mood. Dragging the kitten and releasing it adds 5 mood once; a release that did not move the
  kitten does not count as another interaction. Right-click the tray icon and choose **Exit** to quit.

- **Feed**: Click the bowl beside the kitten to add one portion of kibble, up to 3 portions. The small gold pips under
  the bowl show how many portions are left. Feeding follows a 15-minute schedule instead of a fullness value: once
  15 minutes have passed since the previous meal began, the kitten stops what it is doing and walks to the bowl
  if food is available. If the bowl is empty at that time, it remains due and eats as soon as you add food. One
  portion is eaten over the full `EATING` animation, and the next 15-minute interval starts when that
  meal begins. If you drag the bowl away while the kitten is eating, its meal timer pauses, it walks to the bowl's
  new position, and then resumes eating for the time that was left. You can also drag the bowl before a meal to
  choose where the kitten should go. Successfully adding one portion restores 10 mood; finishing that meal restores
  another 5. A click on an already full bowl adds no food and therefore no mood.

- **Ignore It**: Don't worry, it will entertain itself happily without getting in your way.

- **Settings & Tray Menu**: Double-click the tray icon to open the Settings window, or right-click it to use the menu.
  The Settings window and tray menu both provide **Cat skin** and **Bowl skin** selection, **Always on top**,
  **Do not disturb** and **Follow pointer**, and toggling either one updates the other. A bowl change repaints the
  existing bowl immediately; **Random** picks another available bowl. **Always on top** applies to both the cat and
  the bowl windows. **Do not disturb** makes the kitten sleep immediately and ignores clicks, drags, wandering,
  feeding and following until the mode is turned off. **Follow pointer** makes the kitten walk toward the mouse
  pointer; when the pointer rests in one place for a moment, the kitten lies down there and curls up or falls asleep.
  Move the pointer again to wake it and continue following. The tray menu also has **Exit**.

The last meal time, leftover food, bowl position, current mood and its two-minute decay anchor are saved in
`~/.catppuccino/state.properties`, so time spent closed counts towards both the 15-minute feeding interval and mood
decay. State files from older versions are accepted: their satiety fields are ignored, a fresh 15-minute interval
starts, and a missing or corrupt mood pair defaults to 50 with a fresh decay interval. Delete that file to start again
with a fresh schedule, an empty bowl and 50 mood. The selected cat and bowl skins, always-on-top, do-not-disturb and
follow-pointer preferences are saved separately in `~/.catppuccino/settings.properties`.

Food-added and meal-finished notifications are published asynchronously through `AsyncEvent` on Swing's single
event-dispatch thread and persisted by `PetStatePersister`; no worker threads or executors are created for these events.

Enjoy!

![Cat skins](doc/cats_preview.png)
