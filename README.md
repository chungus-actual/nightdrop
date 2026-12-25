<div align="center">

# Nightdrop

**A music visualizer and screensaver for Android TV.**

Every frame is the last one, warped a little by the music, faded, and drawn over: the feedback loop
MilkDrop made famous, written from scratch for a TV. Fifty-one presets, colours pulled from the album
art, a new scene with every song, and a screensaver that knows whether the room is listening.

![License: MIT](https://img.shields.io/badge/license-MIT-blue)
![Android 9+](https://img.shields.io/badge/Android%20TV-9%2B-3DDC84?logo=android&logoColor=white)
![OpenGL ES 3](https://img.shields.io/badge/OpenGL%20ES-3.0-5586A4)
![No dependencies](https://img.shields.io/badge/dependencies-none-lightgrey)

<img src="docs/img/tour.webp" width="800" alt="Nightdrop cycling through City, Weenies, Singularity, Jelly, Critters and Pendulum" />

<sub>Rendered offline with <code>tools/preview.py</code>: a made-up cover, synthetic music at 124 BPM.</sub>

</div>

---

## On the TV

<img src="docs/img/screens/screensaver-petals.jpg" width="100%" alt="The screensaver: Petals behind a plate with the time, weather, three headlines and the playing track, and a pop fact card" />

| | |
|:---:|:---:|
| <img src="docs/img/screens/screensaver-shards.jpg" width="100%" alt="The screensaver over Shards" /><br><sub>The screensaver while music plays: Shards cut from the cover, the plate, a pop fact</sub> | <img src="docs/img/screens/screensaver-reels.jpg" width="100%" alt="The screensaver over a reel" /><br><sub>The music stops: after 20 s a reel takes over behind the plate</sub> |
| <img src="docs/img/screens/app-track.jpg" width="100%" alt="The app with a track card over Tunnel" /><br><sub>The app: a track card on each new song</sub> | <img src="docs/img/screens/app-popfact.jpg" width="100%" alt="A pop fact card over Tunnel" /><br><sub>A pop fact, tinted from the cover</sub> |

<sub>Captured on an NVIDIA SHIELD TV Pro: a made-up track (The Demo Tapes, sine waves and a generated cover)
and <code>examples/feed_server.py</code> serving <code>examples/items.json</code> and <code>examples/facts.json</code>.</sub>

## Contents

[On the TV](#on-the-tv) · [Features](#features) · [The presets](#the-presets) · [How it works](#how-it-works) ·
[Install](#install) · [Configure](#configure) · [Watch a page](#watch-a-page) · [The feed](#the-feed) · [Reels](#reels) · [Build](#build) ·
[Writing a preset](#writing-a-preset) · [Troubleshooting](#troubleshooting) · [License](#license)

## Features

| | |
|---|---|
| **Hears anything** | Taps the device's mixed audio output, so Spotify, YouTube Music, Plex or a radio app all drive it with no support from the playing app |
| **Fifty-one presets** | Tunnels and a wormhole, a synthwave horizon, nebulae, kaleidoscopes and a mandala, aurora, neon rain, fire, fireworks, a plasma globe, a lava lamp, a spinning record, a ringed planet, a Julia set, an oscilloscope, a radar sweep, stained glass, a black hole, a neon city, a disco ball, a koi pond, a cassette, a thunderstorm, tumbling hot dogs and more |
| **Colours from the cover** | Three colours pulled from the album art, weighted by saturation and lifted to glow on black; fourteen presets draw the cover itself |
| **Scene per song** | A new preset with every track; a long DJ mix moves on by itself. Left/Right or the remote's skip keys step by hand |
| **A screensaver with two moods** | Visuals while music plays; your own looping videos when it stops. Over either, a plate with the time, date, weather and a few headlines, drifting corner to corner so an OLED never holds it |
| **Pop facts** | Glass cards with facts about the song float over the visuals, the label and rim tinted from the cover |
| **A page to watch** | An optional second tile that shows one web page from your network full screen, driven by the remote |
| **Your data, your server** | One optional HTTP feed for the plate and the facts. The included example serves your own items, Open-Meteo weather and Wikipedia facts with no keys |
| **Small** | Kotlin, the Android SDK and OpenGL ES 3. No libraries, no analytics, no network unless you name a feed |

## The presets

| | | |
|:---:|:---:|:---:|
| <img src="docs/img/presets/tunnel.jpg" width="260" /><br>**Tunnel**<br><sub>the frame falls inward and turns; the waveform is a ring</sub> | <img src="docs/img/presets/horizon.jpg" width="260" /><br>**Horizon**<br><sub>a synthwave grid at the tempo, the cover as the sun, the spectrum as skyline</sub> | <img src="docs/img/presets/flow.jpg" width="260" /><br>**Flow**<br><sub>a nebula the frame drifts through, sparks on the beat</sub> |
| <img src="docs/img/presets/mirror.jpg" width="260" /><br>**Mirror**<br><sub>the cover in a six-way kaleidoscope that breathes with the bass</sub> | <img src="docs/img/presets/aurora.jpg" width="260" /><br>**Aurora**<br><sub>curtains whose brightness is the spectrum</sub> | <img src="docs/img/presets/rain.jpg" width="260" /><br>**Rain**<br><sub>neon rain down dark glass, each lane its own band</sub> |
| <img src="docs/img/presets/ridge.jpg" width="260" /><br>**Ridge**<br><sub>each frame's spectrum a new ridge; the old ones recede</sub> | <img src="docs/img/presets/warp.jpg" width="260" /><br>**Warp**<br><sub>stars born in the middle, flung out by the zoom</sub> | <img src="docs/img/presets/petals.jpg" width="260" /><br>**Petals**<br><sub>two polar roses turning against each other</sub> |
| <img src="docs/img/presets/ripple.jpg" width="260" /><br>**Ripple**<br><sub>a still pond; every beat drops a ring</sub> | <img src="docs/img/presets/shards.jpg" width="260" /><br>**Shards**<br><sub>the cover broken into slow glass cells, each lit by its own band</sub> | <img src="docs/img/presets/scope.jpg" width="260" /><br>**Scope**<br><sub>the waveform against itself, an XY trace on a phosphor screen</sub> |
| <img src="docs/img/presets/plasma.jpg" width="260" /><br>**Plasma**<br><sub>the demoscene plasma, its bands pushed about by the bass</sub> | <img src="docs/img/presets/vinyl.jpg" width="260" /><br>**Vinyl**<br><sub>the cover on a record at 33, the spectrum a ring of bars</sub> | <img src="docs/img/presets/fireworks.jpg" width="260" /><br>**Fireworks**<br><sub>shells burst and fall; the trails are the feedback</sub> |
| <img src="docs/img/presets/contour.jpg" width="260" /><br>**Contour**<br><sub>a survey map of drifting terrain; the bass raises a hill</sub> | <img src="docs/img/presets/tesla.jpg" width="260" /><br>**Tesla**<br><sub>a plasma globe, an arc for each band</sub> | <img src="docs/img/presets/wormhole.jpg" width="260" /><br>**Wormhole**<br><sub>a tunnel lined with the cover (a checkerboard without one)</sub> |
| <img src="docs/img/presets/harp.jpg" width="260" /><br>**Harp**<br><sub>two dozen strings, each plucked by its own band</sub> | <img src="docs/img/presets/lava.jpg" width="260" /><br>**Lava**<br><sub>a lava lamp; each blob swells with its band</sub> | <img src="docs/img/presets/spiro.jpg" width="260" /><br>**Spiro**<br><sub>three spirograph pens; the gears change every 16 s</sub> |
| <img src="docs/img/presets/planet.jpg" width="260" /><br>**Planet**<br><sub>the cover on a turning globe, its rings lit by the spectrum</sub> | <img src="docs/img/presets/flame.jpg" width="260" /><br>**Flame**<br><sub>fire fed by the spectrum, cooling through the cover's colours</sub> | <img src="docs/img/presets/moire.jpg" width="260" /><br>**Moire**<br><sub>two sets of fine rings; where they cross, the interference glows</sub> |
| <img src="docs/img/presets/glitch.jpg" width="260" /><br>**Glitch**<br><sub>the cover in slipping strips, its colour channels pulled apart</sub> | <img src="docs/img/presets/helix.jpg" width="260" /><br>**Helix**<br><sub>a double helix turning, its rungs lit by the spectrum</sub> | <img src="docs/img/presets/mandala.jpg" width="260" /><br>**Mandala**<br><sub>the last frame folded eight ways; the waveform feeds it</sub> |
| <img src="docs/img/presets/radar.jpg" width="260" /><br>**Radar**<br><sub>a sweep that plots the spectrum round the scope</sub> | <img src="docs/img/presets/silk.jpg" width="260" /><br>**Silk**<br><sub>the waveform as two threads streaming into ribbons</sub> | <img src="docs/img/presets/prism.jpg" width="260" /><br>**Prism**<br><sub>a triangle struck on the beat; its colours fan apart</sub> |
| <img src="docs/img/presets/julia.jpg" width="260" /><br>**Julia**<br><sub>a Julia set riding the rim of the Mandelbrot set</sub> | <img src="docs/img/presets/city.jpg" width="260" /><br>**City**<br><sub>a night flight over downtown; each tower's height and windows are its band</sub> | <img src="docs/img/presets/disco.jpg" width="260" /><br>**Disco**<br><sub>a mirror ball tiled with the cover, its spots turning round the room</sub> |
| <img src="docs/img/presets/weenies.jpg" width="260" /><br>**Weenies**<br><sub>hot dogs tumbling through space, the waveform in mustard</sub> | <img src="docs/img/presets/bounce.jpg" width="260" /><br>**Bounce**<br><sub>the cover drifts, turns at the edges, and one day hits the corner</sub> | <img src="docs/img/presets/eclipse.jpg" width="260" /><br>**Eclipse**<br><sub>totality; the corona reaches as far as each band is loud</sub> |
| <img src="docs/img/presets/galaxy.jpg" width="260" /><br>**Galaxy**<br><sub>a spiral whose arms shine band by band from the core out</sub> | <img src="docs/img/presets/singularity.jpg" width="260" /><br>**Singularity**<br><sub>a black hole that bends the light round it; the spectrum is the glowing gas</sub> | <img src="docs/img/presets/storm.jpg" width="260" /><br>**Storm**<br><sub>a thunderhead lit from inside by the beat, and the odd bolt</sub> |
| <img src="docs/img/presets/tide.jpg" width="260" /><br>**Tide**<br><sub>the cover as a moon, its road breaking up on the swell</sub> | <img src="docs/img/presets/jelly.jpg" width="260" /><br>**Jelly**<br><sub>jellyfish, each bell squeezing with its own band</sub> | <img src="docs/img/presets/koi.jpg" width="260" /><br>**Koi**<br><sub>a pond from above, five fish in the cover's colours</sub> |
| <img src="docs/img/presets/snow.jpg" width="260" /><br>**Snow**<br><sub>six-armed flakes, no two alike; the drift is the spectrum</sub> | <img src="docs/img/presets/critters.jpg" width="260" /><br>**Critters**<br><sub>pixel creatures nobody drew, a new family every 16 s</sub> | <img src="docs/img/presets/eyes.jpg" width="260" /><br>**Eyes**<br><sub>a wall of them, all watching the same thing go by</sub> |
| <img src="docs/img/presets/clockwork.jpg" width="260" /><br>**Clockwork**<br><sub>a train of wheels in mesh, the cover on the big one</sub> | <img src="docs/img/presets/pendulum.jpg" width="260" /><br>**Pendulum**<br><sub>25 weights that drift from a line into waves and back each minute</sub> | <img src="docs/img/presets/tape.jpg" width="260" /><br>**Tape**<br><sub>a cassette with the cover on its label, winding as it plays</sub> |
| <img src="docs/img/presets/life.jpg" width="260" /><br>**Life**<br><sub>Conway's Game of Life, seeded by the beat</sub> | <img src="docs/img/presets/coral.jpg" width="260" /><br>**Coral**<br><sub>a reef pattern that grows itself, turning as it goes</sub> | <img src="docs/img/presets/circuit.jpg" width="260" /><br>**Circuit**<br><sub>a board carrying the spectrum; the cover is the chip</sub> |

## How it works

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/img/diagrams/how-it-works-dark.svg">
  <img src="docs/img/diagrams/how-it-works-light.svg" alt="How Nightdrop works: the device audio output feeds AudioTap, the media session feeds the palette, both drive the renderer, whose output feeds back into itself at 720p before the composite pass draws it on the TV; an optional feed server supplies the plate and the pop facts">
</picture>

Each preset is one fragment shader. It reads the previous frame, moves it a little (zoom, turn,
drift, all driven by the audio), lets it fade, and draws something new on top; the trails and
tunnels are that loop, not anything drawn on purpose. The loop runs at 720p (the trails are soft
anyway) and one composite pass scales it to the screen with a dither so the dark gradients never band.

When nothing has made a sound for three seconds, the inputs fall back to slow sines, so the screen
breathes instead of freezing on the last trail.

**The screensaver** picks its backdrop by what the room is doing:

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/img/diagrams/screensaver-dark.svg">
  <img src="docs/img/diagrams/screensaver-light.svg" alt="The screensaver: visuals while music plays, reels when it is quiet, switching after 20 s of pause or when music starts, the next reel every 5 minutes, and the plate always on top, moving corner to corner every 150 s">
</picture>

## Install

Grab the APK from [Releases](https://github.com/chungus-actual/nightdrop/releases) and sideload it.
On the TV: Settings > Device Preferences > About > Build, press seven times; then Developer options >
USB debugging or network debugging.

```sh
adb connect <tv-ip>:5555
adb install nightdrop-0.2.0.apk
```

| Step | How |
|---|---|
| 1. Permissions | Open Nightdrop once and allow both prompts. The microphone permission is what Android asks for the audio visualizer (nothing is recorded); the video one lets the screensaver play your reels |
| 2. Track names and covers | `adb shell cmd notification allow_listener io.github.chungus_actual.nightdrop/.MediaListener` |
| 3. Make it the screensaver | Settings > Device Preferences > Screen saver > Nightdrop. Google TV hides third-party screensavers there, so use `adb shell settings put secure screensaver_components io.github.chungus_actual.nightdrop/.Dream` |
| 4. Try it now | `adb shell am start -n com.android.systemui/.Somnambulator` |

Step 2 is there because Android lists the playing media sessions only to apps with notification
access. Nightdrop reads no notifications.

**Remote, in the app**

| Key | Does |
|---|---|
| Left / Right, media previous / next | previous / next preset |
| Up, Down, Center, Info | show the track card again |
| Back | leave |

## Configure

Everything is optional: with no config there is no feed and no pop facts, and the rest works. Put a
`nightdrop.json` ([example](examples/nightdrop.json)) in the app's folder; open the app once first,
which creates it.

```sh
adb push nightdrop.json /sdcard/Android/data/io.github.chungus_actual.nightdrop/files/
adb push ca.pem         /sdcard/Android/data/io.github.chungus_actual.nightdrop/files/   # only for your own CA
```

```json
{
  "feed": "https://192.0.2.10:8891",
  "ca": "ca.pem",
  "popFacts": true,
  "reels": "Movies/Reels",
  "sceneMinutes": 5
}
```

| Key | Default | Meaning |
|---|---|---|
| `feed` | `""` | base URL of your feed server; `""` = none |
| `ca` | `""` | a CA to trust for the feed instead of the system store: a file beside the config, or inline PEM. If it is named but missing, the feed is off |
| `token` | `""` | sent as `Authorization: Bearer <token>` |
| `popFacts` | `true` | ask the feed for pop facts |
| `reels` | `"Movies/Reels"` | the screensaver's video folder, under shared storage |
| `sceneMinutes` | `5` | how long one reel loops before another is picked |
| `plateItems` | `3` | feed items on the plate (0 to 6) |
| `driftSeconds` | `150` | how often the plate moves to another corner |
| `cycleMinutes` | `6` | a track longer than this (a DJ mix) changes preset by itself |
| `watch` | `""` | a web page to show full screen from its own tile ([Watch a page](#watch-a-page)); `""` = none |
| `watchMinutes` | `30` | how long that page holds the screen on after the last key press; `0` = never |

Changes apply the next time the app or the screensaver starts.

## Watch a page

A second launcher tile that opens one web page from your network full screen: a 3D printer's
camera page, a dashboard, anything worth a look from the couch. It is left out of a stock build;
build with `-PwatchLabel=<name>` to get the tile, and name the page in `watch`.

| On the remote | The page gets |
|---|---|
| Arrows, OK | `ArrowLeft` `ArrowRight` `ArrowUp` `ArrowDown` and `Enter` key events |
| Play/pause, fast forward, rewind, next, previous | `keydown` events named `MediaPlayPause`, `MediaFastForward`, `MediaRewind`, `MediaTrackNext`, `MediaTrackPrevious` |
| Back | back through the page's own history, then out |

| Behaviour | |
|---|---|
| Telling it is a TV | the user agent ends `Nightdrop/<version> TV` |
| Music already playing on the box | left alone: the transport keys go to that player, and the page gets a `nightdrop:media` event on `window` with `detail` `{playing, title, artist, album, art}` (`art` a small JPEG as a `data:` address) so it can name the song and keep its own sound off. Needs the same notification access as the track card |
| As the screensaver | while the feed's `/ambient` says `"watch": true`, the screensaver shows this page instead of its visuals and reels; the user agent then ends `TV Dream` |
| Staying put | links off the page's own site are not followed |
| The screen | held on for `watchMinutes` after the last key press, then the screensaver may start |
| Leaving | the page is unloaded, so its video and sound stop; coming back loads it fresh |

## The feed

Two GET endpoints on a server you run: `/ambient` for the plate, `/popfacts` for the cards. Full
shapes in **[docs/feed.md](docs/feed.md)**.

```json
{
  "items": [
    {"kicker": "Calendar", "headline": "Dinner with the neighbours at 7", "tone": "live", "tier": 1},
    {"kicker": "Bins", "headline": "Recycling goes out tonight", "tone": "needs"}
  ],
  "weather": {"temp": 72, "sky": "Sunny"}
}
```

No server yet? The example needs only Python:

```sh
python3 examples/feed_server.py --items examples/items.json --facts examples/facts.json \
    --lat 40.71 --lon -74.01 --wikipedia
```

| Flag | Gives you |
|---|---|
| `--items file.json` | your own headlines; edit the file and the next poll picks them up |
| `--lat`, `--lon`, `--units f\|c` | current weather from [Open-Meteo](https://open-meteo.com) (no key) |
| `--facts file.json` | your own pop facts, keyed `"artist\|title"`, `"artist\|*"` or `"*"` ([example](examples/facts.json)) |
| `--wikipedia` | pop facts: up to three sentences about the artist from Wikipedia |
| `--token`, `--cert`, `--key` | a bearer token and https |

A richer server can say much more: when a song was first played in the house, the calendar, the
chores, the pool temperature. Anything that answers the same JSON works.

## Reels

Any `.mp4`, `.mkv`, `.webm` or `.mov` in the reels folder joins the rotation. One loops, muted, for
`sceneMinutes`, then another at random.

```sh
adb shell mkdir -p /sdcard/Movies/Reels
adb push city-night.mp4 /sdcard/Movies/Reels/
```

A reel loops for minutes, so it should loop without a seam. `tools/make_reel.py` makes one from any
video: it crossfades the end into the start, crops to fill 16:9 and encodes HEVC 4:2:0 at 4K.

```sh
python3 tools/make_reel.py rain-window.mp4 rain-window-reel.mp4                  # NVIDIA GPU (hevc_nvenc)
python3 tools/make_reel.py rain-window.mp4 out.mp4 --encoder libx265 --size 1920x1080
python3 tools/make_reel.py loop.mp4 out.mp4 --seamless --pixel                   # pixel art that already loops
```

On a SHIELD, stay with 4:2:0: the Tegra X1 cannot decode 4:4:4 HEVC at 4K, and an encoder fed RGB
frames picks 4:4:4 unless told otherwise.

## Build

JDK 17 and the Android SDK (platform 34). The Gradle wrapper fetches the rest.

```sh
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk, debug-signed
```

| Switch | Effect |
|---|---|
| `-PappId=<id>` | another package id, to install beside a release build |
| `-Pbake=<dir>` | build a folder's `nightdrop.json` (and the CA file it names) in as the default config; one pushed to the device still wins |
| `-PwatchLabel=<name>` | add the [watch page](#watch-a-page) tile to the launcher under this name |
| `-PwatchBanner=<drawable>`, `-PextraRes=<dir>` | that tile's banner, and a resource folder to find your own in (320 x 180 px in `drawable-xhdpi`) |
| `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | sign the release with your key |

## Writing a preset

Presets live in [`Shaders.kt`](app/src/main/java/io/github/chungus_actual/nightdrop/Shaders.kt).
Each is `COMMON` plus a `main()` that writes `o`:

| Input | What it is |
|---|---|
| `prevAt(p)` | the previous frame at a centred, aspect-correct point (`p.x` about -0.9 to 0.9, `p.y` -0.5 to 0.5) |
| `art(uv)` | the album art (a gradient of the cover colours when there is none) |
| `wave(x)`, `spec(x)` | waveform (-1 to 1) and log-spaced spectrum (0 to 2) for `x` in 0 to 1 |
| `uBass`, `uMid`, `uTreb`, `uBeat` | smoothed band levels, and a beat pulse that decays from 1 |
| `uC1`, `uC2`, `uC3` | the three cover colours |
| `rot`, `hash`, `noise`, `fbm`, `seg` | the usual helpers (`seg` is the distance to a line segment) |
| `decay(c, k)`, `decaySlow(c, k)` | fade the last frame by `k` and still reach black: in an 8-bit buffer a dim pixel times 0.98 rounds back to itself, so a plain multiply leaves a grey haze. The slow one dithers half a step a frame |

The feedback buffer's alpha channel is never shown, so a preset can keep its own state there. Flame
keeps its heat in it, as `1 - heat`, so a switch to it starts cold; Life keeps its board there and Coral its growth. Every other
preset writes 1.

Add it to `NAMES` and `PRESETS`, then render it on your desktop before you sideload anything:

```sh
pip install -r tools/requirements.txt
python tools/preview.py --demo-art MyPreset       # preview/mypreset.png + sheet.png
python tools/preview.py --art cover.jpg --anim tour.webp
```

Two lessons from a Tegra X1. `mediump` is a 16-bit float there (max 65504), so keep `highp` for
anything that multiplies screen coordinates: an overflow is a NaN, and a NaN is a black wedge across
the screen. And dynamically indexed uniform arrays past 32 entries read as zero, which is why the
audio arrives as a 64x2 texture.

Each preset is compiled the first time it is shown, so one that a driver refuses shows its error and
the others keep working. Leaving a preset logs the frame rate it ran at (`adb logcat -s Nightdrop`).
On a 2019 SHIELD TV Pro the presets added in 0.2.0 and 0.4.0 all hold 60 fps. A helper called ten
times is compiled as ten copies: Clockwork's first version took 0.7 s to compile there, and a loop fixed it.

## Troubleshooting

| Symptom | Cause, fix |
|---|---|
| "No track info" on screen | notification access missing: step 2 of Install |
| "Audio tap: ..." on screen, visuals only breathe | this device refuses the global audio visualizer (audio session 0); nothing to be done in the app |
| The screensaver shows only visuals, never reels | no videos in the reels folder, or the video permission was declined: open the app once and allow it |
| A reel is skipped | the device cannot decode it; re-encode it with `tools/make_reel.py` (`--size 1920x1080` for a 1080p box) |
| No plate headlines | check `feed` with `curl <feed>/ambient` from another machine; with `ca`, the file must sit beside `nightdrop.json` |
| Settings has no Nightdrop screensaver | Google TV: use the adb line in step 3 |

`adb logcat -s Nightdrop` shows what it is doing: the config it loaded, feed errors, the reels it plays.

## Companion launcher

[**chungus-actual/couchy-launcher**](https://github.com/chungus-actual/couchy-launcher) is a fork of
Couchy Launcher that uses the same reels folder as its wallpaper, shows the same feed in its status
bar, and has a now-playing chip whose last button starts the screensaver: the visuals, straight away.

## License

MIT, see [LICENSE](LICENSE). Nightdrop is an homage to Ryan Geiss's MilkDrop and shares no code
with it or with projectM.
