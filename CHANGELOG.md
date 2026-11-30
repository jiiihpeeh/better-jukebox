# Changelog

## 0.11.1

- Restore the rack double-click tooltip after the texture regeneration.

## 0.11.0

- Regenerated all block textures at 32x32 with bevels, wood grain, rivets, a speaker grille, a tonearm and record grooves.
- Rack textures now show metal rails, shelves and records in more detail.
- The top texture while a record is inserted is a 4-frame animation with a pulsing gold ring.

## 0.10.15

- Double-click an empty slot in the rack GUI to move the currently playing disc there, reordering the playlist without restarting the song.
- Added a tooltip for the rack double-click shortcut.

## 0.10.14

- Rack and looping jukeboxes now switch on wall-clock time, so a server running below 20 TPS no longer delays the track change behind the audio.
- The rack progress bar uses wall-clock elapsed time.
- On load, the wall-clock start is derived from the saved tick count.

## 0.10.13

- Added 200 ms to the `tears` and `wait` cutoffs (168.2s and 229.93s).

## 0.10.12

- Ear-tuned cutoff for `ward`: 245.81s.
- Final ear-tuned set: `tears` 168.0s, `pigstep` 139.44s, `far` 167.33s, `wait` 229.73s, `ward` 245.81s.

## 0.10.11

- Ear-tuned cutoff for `wait`: 229.73s.
- `ward` remains at 247.81s until it is tuned.

## 0.10.10

- Ear-tuned cutoffs: `tears` 168.0s, `pigstep` 139.44s, `far` 167.33s.
- Other discs keep the -45 dB measured cutoffs.

## 0.10.9

- Measured defaults now use a -45 dB cutoff, trimming long near-silent fades (for example `far` 4.3s and `pigstep` 2.8s earlier than before).
- `tears` uses a 170.0s cutoff for its long fade.
- Built-in measurements now act as a ceiling, so an existing timing file picks up shorter defaults while shorter custom values are still kept.

## 0.10.8

- Added `/betterjukebox lengths` (permission level 2) to print each disc's effective and declared timing on the server.
- The rack switch log now includes the effective length.

## 0.10.7

- Ship measured vanilla disc lengths as built-in defaults, so new installs trim trailing silence without running the tool.
- Existing timing files with edited values are kept; generated files that still contain the declared lengths are upgraded to the measured defaults.
- `tools/generate_disc_lengths.py` can now write the built-in defaults with `--bundled`.

## 0.10.6

- Disc timing clamp now allows up to the last tick before vanilla stops a song, so measured lengths just over the declared value are not cut short.
- Added `tools/generate_disc_lengths.py`, which uses ffmpeg to measure the last audible sample of each disc and remove trailing silence from the timing file.

## 0.10.5

- Added a song progress bar with elapsed/total time to the Jukebox with a Rack GUI.
- Added `config/better_jukebox/disc_lengths.json`, written when the server starts. It lists every registered jukebox song with its declared length, tick count, comparator output, sound event and matching disc items.
- Rack and looping jukeboxes now switch on the timings in that file, so `length_seconds` can be edited to shorten a track; values longer than the song's own declared length are clamped.
- Adjacent jukeboxes no longer pause each other through their own comparator signal.
- Added a rack advance log line (song length and slot transition) to diagnose playlist switching.

## 0.10.4

- Added per-player audio re-sync when a player enters hearing range or the jukebox chunk reloads.
- Re-sync sends the song start only to the player who entered, so existing listeners are not restarted.
- Verified the loop is continuous on a flat test world with the player standing next to the rack.

## 0.10.3

- Jukebox contents now drop together with the block item from the same break event, using vanilla chest behavior.
- Removed the separate upward disc eject when breaking a jukebox.
- Verified that eager redstone dust no longer pauses the jukebox, levers/redstone blocks still pause and resume, and buttons still skip/restart.

## 0.10.2

- Added loot tables, so mined jukeboxes drop their block item again.
- Buttons attached to a racked jukebox now skip to the next disc.
- Buttons attached to a looping jukebox now restart the current disc.
- Fixed redstone dust feedback: the jukebox's own redstone output no longer pauses itself through adjacent dust.
- Levers, redstone blocks, repeaters, and other direct redstone inputs still stop playback and resume when removed.

## 0.10.1

- Looping jukeboxes and rack playlists now advance at the declared song length instead of waiting for vanilla's 20-tick end padding.
- Removed the roughly one-second gap between loops and playlist tracks.

## 0.10

- Fixed a shutdown hang when a looping or racked jukebox was playing while the world was unloaded or the game/server was closing.
- Block entities no longer trigger neighbor updates during removal.
- Version bump for the fixed release.

## 0.9

Initial release.

- Added jukebox variants for all 13 wood types in Minecraft 26.3, including poplar.
- Added looping jukebox variants.
- Added Jukebox with a Rack variants with 54 disc slots and playlist looping.
- Added active-slot highlighting in the rack GUI.
- Added disc-only storage filtering.
- Added lever/redstone stop and resume support.
- Added hopper automation, comparator output, and redstone signal support.
- Added wood-variant rack models that fill visually as discs are stored.
