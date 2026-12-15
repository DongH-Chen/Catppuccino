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
- **No dependencies**: No additional third-party library dependencies, run out of box.

## Sprite Resources

- `src/main/resources/sprites/cats/*.png`: one sprite sheet per cat, holding all of that cat's animation frames. Cat types are discovered from the PNG file names in this directory.
- `src/main/resources/sprites/common.png`: frames shared by every cat (`zzz`, `heart`), stored only once.
- `src/main/resources/sprites.properties`: the sheet layout read by `ResourcesLoader`; frame counts come from `Behave` and `BubbleState`.

The sheets were packed from the previous per-frame images by `tools/build_sprite_sheets.py`; the script expects that legacy layout as its input.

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

## How to Use

- **Interact**: Try clicking or dragging the kitten with your mouse to see its reactions! Right-click the kitten (or use the tray icon) to exit.

- **Ignore It**: Don't worry, it will entertain itself happily without getting in your way.

Enjoy!

![Cat skins](doc/cats_preview.png)
