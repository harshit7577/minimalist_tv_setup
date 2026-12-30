# minimalist_tv_setup

A calm, ad-free home screen for an Android TV: frosted glass, big logos, art on the wall and nothing else.

![The home screen: a clock over a neon city, and a glass dock with app logos](../setup/vu-55qmp/screenshot.jpg)

This is a personal version of **[CleanYourTV](https://github.com/Gathin23/cleanyourtv)** by Gathin and its contributors, who
made the launcher, the tools and the safe way to remove a TV's bloat. If you want to clean up your own TV, start with the
original: it knows hundreds of models. It is not affiliated with this version.

## What this version adds

- **Dock:** every logo enlarged to fill its tile, no app names, and a gentle Mac-like magnification of the selected tile.
- **Now playing:** a small glass pill with cover, title and a moving waveform. OK opens a player with progress and
  previous / pause / next, tinted by the album cover; holding OK opens the app.
- **Clock screensaver:** the greeting and clock grow out of the corner into the middle, over the dimmed wallpaper, with the
  music below. Any key shrinks them back.
- **Console tile:** switches to the console's HDMI input, pauses the music first, and shows a green dot while the console is on.
- **Glass menus** that blur the wallpaper behind them, and a soft navigation tick in place of the TV's click.

The launcher has no internet permission, no ads and no analytics.

## Use it

It was built for and tested on **one TV, a VU 55QMP on Android 10**. The steps, the settings and the undo script are in
**[setup/vu-55qmp](../setup/vu-55qmp/README.md)**. On another Android TV the launcher may work, but nobody has tried it.

You need JDK 17 and the Android SDK to build it ([launcher guide](../docs/launcher.md)). There is no ready-made APK here.

## Differences from the original

- The launcher is slightly over the original's 640 KB limit (raised to 700 KB here), and it declares one more optional permission (`DUMP`, for the
  console's dot). For these reasons it is not meant to go back upstream as it is.
- The original's review bot and sponsor link are removed. The other documents, including the main `README.md`, are the
  original's and describe the original.

## Licence and credits

[MIT](../LICENSE), like the original, whose copyright notice and full history are kept. The five wallpapers were made with
Canva's image generator. App names and logos belong to their owners.
