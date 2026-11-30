# Better Jukeboxes

[![Minecraft](https://img.shields.io/badge/Minecraft-26.3-3c8527?style=flat-square)](https://minecraft.net/)
[![Fabric](https://img.shields.io/badge/Loader-Fabric-dbb69c?style=flat-square)](https://fabricmc.net/)
[![Version](https://img.shields.io/badge/Version-0.11.1-blue?style=flat-square)](#)
[![License](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-lightgrey?style=flat-square)](LICENSE)

Wood-variant jukeboxes, looping jukeboxes, and a **Jukebox with a Rack** that stores up to 54 discs and loops your playlist.

![Jukebox with a Rack GUI showing the highlighted active slot](docs/rack-gui.png)

## Features

- Jukebox variants for all **13 wood types** in Minecraft 26.3, including the new **poplar** wood.
- **Looping Jukebox** — repeats its current music disc forever.
- **Jukebox with a Rack** — a 54-slot disc rack that plays discs in slot order and loops the playlist.
- Active rack slot is highlighted in the GUI (gold while playing, gray while paused).
- Song progress bar with elapsed/total time in the rack GUI.
- Playlists advance on the disc timings in `config/better_jukebox/disc_lengths.json`, so a track whose audio is shorter than its declared length can be shortened without editing a datapack.
- Only playable music discs can be placed inside.
- Visible wooden rack on the block model that fills as discs are stored.
- 32x32 detailed textures: wood grain, bevels, rivets, speaker grille, tonearm and record grooves.
- Animated record-top texture with a pulsing gold ring while a disc is inserted.
- Lever/constant redstone support: a direct signal stops looping and racked jukeboxes; removing the signal resumes playback.
- Buttons: pressing a button attached to a rack skips to the next disc; on a looping jukebox it restarts the current disc.
- Redstone dust does not feed the jukebox's own signal back into it.
- Adjacent jukeboxes do not pause each other through their comparator signal.
- Audio re-syncs to players who enter range or load the chunk, without restarting it for everyone else.
- Playlist switching follows wall-clock time, so low server TPS does not add silence between discs.
- Vanilla-style comparator output and redstone signal while playing.
- Hopper automation with disc-only filtering.
- The block item and all stored discs drop together from the same break event, using the same contents-drop behavior as chests.
- Works with parrots and allays.

## Disc timings

On world/server start the mod writes `config/better_jukebox/disc_lengths.json` with every registered jukebox song:

```json
"minecraft:cat": {
  "length_seconds": 185.0,
  "length_ticks": 3700,
  "comparator_output": 2,
  "sound_event": "minecraft:music_disc.cat",
  "description": "C418 - cat",
  "items": ["minecraft:music_disc_cat"]
}
```

- Rack and looping jukeboxes switch on `length_seconds`; the GUI progress bar uses the same value.
- Edit the file while the world is closed. New songs are added on the next boot, and removed songs are dropped.
- Values longer than the song's own declared length are clamped to the last tick before vanilla stops the song.
- Built-in measured lengths cover the vanilla discs, so trailing silence is trimmed out of the box (a -45 dB cutoff trims long near-silent fades).
- Built-in values are a ceiling: edit a value to shorten it, but values longer than the built-in measurement are clamped.
- If a disc has silence at the end, measure the real audio length:

```bash
python3 tools/generate_disc_lengths.py \
    --instance ~/.local/share/PolyMC/instances/26.3/.minecraft
```

The tool needs `ffmpeg` and `ffprobe`. It scans the vanilla asset index, mods, resource packs and downloaded server packs, trims trailing digital silence, and updates `disc_lengths.json`.

Server admins can run `/betterjukebox lengths` (permission level 2) to print the effective and declared length of every disc on the server.

To hear the switch point with mpv/ffplay/vlc:

```bash
python3 tools/audition_disc.py --song minecraft:pigstep
```

- The default window is the 20 seconds before the switch and stops at the switch.
- `--full` plays past the switch to the end of the file, so you can hear any trailing silence.
- `--effective <seconds>` tests a value reported by the server, e.g. `--effective 149.0`.
- `--levels` prints a 1-second RMS dB table around the switch; `--at <seconds>` plays around a time you picked by ear and reports its level.
- `--at <seconds> --save` writes that time into the local timing file. On a server, edit its `config/better_jukebox/disc_lengths.json` too.

## Wood types

Oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, pale oak, **poplar**, bamboo, crimson, and warped.

## Recipes

### Plain wood variant

Shapeless:

```
1 × Jukebox
8 × matching planks
→ matching wood Jukebox
```

This keeps the vanilla jukebox recipe untouched.

### Looping Jukebox

```
R R R
R J R
R R R
```

- `R` = redstone
- `J` = vanilla jukebox or matching wood variant
- Vanilla jukebox input creates the oak looping jukebox.

### Jukebox with a Rack

Upgrade a looping jukebox:

```
H D H
C J C
```

- `H` = hopper
- `D` = dropper
- `C` = chest
- `J` = matching looping jukebox

## Usage

- **Right-click with a music disc** — insert it into the first empty slot.
- **Right-click with an empty hand** — open the rack.
- **Sneak + right-click with an empty hand** — skip to the next disc.
- **Lever or constant redstone signal** — stops playback; removing the signal resumes it.
- **Button attached to a rack** — skips to the next disc.
- **Button attached to a looping jukebox** — restarts the current disc.
- The playlist wraps back to the first non-empty slot after the last disc.
- Hoppers can insert into empty slots and extract from non-active slots.
- The active slot is highlighted while the rack GUI is open.
- Double-click an empty slot to move the playing disc there and change its playlist position without restarting it.

## Installation

1. Install **Fabric Loader 0.20.1+** for Minecraft **26.3**.
2. Install **Fabric API 0.166.2+26.3** (or a compatible 26.3 build).
3. Use **Java 25**.
4. Drop `better-jukebox-0.11.1.jar` into your `mods` folder.

## Compatibility

- Minecraft **26.3** only for this release.
- Minecraft 26.4 snapshots add vanilla jukebox playlists/looping; this mod targets 26.3 and is not yet ported to 26.4.
- Modded discs with the `minecraft:jukebox_playable` component work.
- The vanilla jukebox recipe is not overridden.

## Building

Requires JDK 25:

```bash
./gradlew build
```

The remapped jar is placed in `build/libs/`.

## Resource generation

All blockstates, models, item definitions, recipes, advancements, tags, textures, the GUI background, and the icon are generated from `tools/generate_assets.py`:

```bash
python3 tools/generate_assets.py
```

## Credits

Inspired by [More Jukebox/Noteblock Variants](https://modrinth.com/mod/more-jukebox-noteblock-variants) by pnku, which is also licensed under CC BY-NC-SA 4.0.

All code and generated textures in this project are original work. No textures or source code from the reference mod are bundled.

## License

This project is licensed under **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (CC BY-NC-SA 4.0)**.

You may share and adapt the project for non-commercial purposes with attribution, and derivative works must use the same license. See [LICENSE](LICENSE) for the full legal text.

## Status

Version **0.11.1** focuses on the jukebox families. Wood-variant noteblocks and additional GUI transport controls are not included yet.
