#!/usr/bin/env python3
"""Play a disc's actual audio so you can hear the timing.

The game switches the rack at the length in
``config/better_jukebox/disc_lengths.json``. This tool resolves the disc to its
OGG and plays the window around that switch point with mpv/ffplay, so you can
hear whether the music ends exactly there.

Examples:
    # Play the 20 seconds before the switch and stop at the switch
    python3 tools/audition_disc.py --song minecraft:pigstep

    # Hear the full tail, including the silence after the switch point
    python3 tools/audition_disc.py --song minecraft:pigstep --full

    # Test what the server reports with /betterjukebox lengths
    python3 tools/audition_disc.py --song minecraft:pigstep --effective 149.0

    # Just print the resolved file and player command
    python3 tools/audition_disc.py --song minecraft:pigstep --dry-run
"""

from __future__ import annotations

import argparse
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

from generate_disc_lengths import (
    audible_duration,
    build_packs,
    find_assets,
    find_index,
    find_sound_entry,
    probe_duration,
    resolve_ogg,
)


def load_database(instance: Path, explicit: str | None) -> tuple[Path, dict]:
    if explicit:
        path = Path(explicit).expanduser()
    else:
        path = instance / "config/better_jukebox/disc_lengths.json"

    if not path.is_file():
        raise SystemExit(
            f"{path} does not exist. Launch the world once with Better Jukeboxes 0.10.5+ "
            "so the mod generates it, or pass --db."
        )

    import json

    return path, json.loads(path.read_text())


def pick_song(database: dict, song: str | None, disc: str | None) -> str:
    if song:
        if song not in database:
            close = [key for key in database if song in key]
            hint = f" Close matches: {', '.join(close[:5])}" if close else ""
            raise SystemExit(f"Unknown song {song}.{hint}")
        return song

    if disc:
        for song_id, entry in database.items():
            if disc in entry.get("items", []):
                return song_id
        raise SystemExit(f"No song entry lists the disc {disc}.")

    raise SystemExit("Pass --song <jukebox song id> or --disc <item id>.")


def choose_player(requested: str) -> list[str]:
    if requested == "auto":
        for candidate in ("mpv", "ffplay", "vlc"):
            if shutil.which(candidate):
                return [candidate]
        raise SystemExit("No mpv, ffplay or vlc found in PATH.")

    if not shutil.which(requested):
        raise SystemExit(f"{requested} is not installed.")

    return [requested]


def player_command(player: str, file: Path, start: float, end: float) -> list[str]:
    if player.endswith("mpv"):
        return [
            player,
            "--no-video",
            "--force-window=no",
            "--really-quiet",
            f"--start={start:.3f}",
            f"--end={end:.3f}",
            str(file),
        ]

    if player.endswith("ffplay"):
        return [
            player,
            "-nodisp",
            "-autoexit",
            "-loglevel",
            "error",
            "-ss",
            f"{start:.3f}",
            "-t",
            f"{end - start:.3f}",
            str(file),
        ]

    return [
        player,
        "--play-and-exit",
        "--intf",
        "dummy",
        f"--start-time={start:.3f}",
        f"--stop-time={end:.3f}",
        str(file),
    ]


def list_songs(database: dict) -> None:
    for song_id, entry in sorted(database.items()):
        print(f"{song_id:32s} {float(entry.get('length_seconds', 0.0)):8.2f}s")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--instance", default=os.environ.get("MINECRAFT_INSTANCE", "."), help="Minecraft instance (.minecraft) folder")
    parser.add_argument("--db", help="disc_lengths.json path (default: <instance>/config/better_jukebox/disc_lengths.json)")
    parser.add_argument("--assets", help="launcher assets folder (default: auto-detect)")
    parser.add_argument("--index", help="asset index JSON (default: auto-detect)")
    parser.add_argument("--song", help="jukebox song id, e.g. minecraft:pigstep")
    parser.add_argument("--disc", help="disc item id, e.g. minecraft:music_disc_pigstep")
    parser.add_argument("--effective", type=float, help="override the switch time in seconds")
    parser.add_argument("--start", type=float, help="start time in seconds (default: 20s before the switch)")
    parser.add_argument("--full", action="store_true", help="play past the switch to the end of the file")
    parser.add_argument("--player", default="auto", choices=["auto", "mpv", "ffplay", "vlc"])
    parser.add_argument("--list", action="store_true", help="list song ids and effective lengths")
    parser.add_argument("--dry-run", action="store_true", help="print the player command without playing")
    args = parser.parse_args()

    instance = Path(args.instance).expanduser().resolve()
    db_path, database = load_database(instance, args.db)

    if args.list:
        list_songs(database)
        return 0

    song_id = pick_song(database, args.song, args.disc)
    entry = database[song_id]
    effective = args.effective if args.effective is not None else float(entry.get("length_seconds", 0.0))
    if effective <= 0.0:
        raise SystemExit(f"No usable length for {song_id}; pass --effective.")

    event = entry.get("sound_event")
    if not event:
        raise SystemExit(f"{song_id} has no sound_event in {db_path}.")

    assets = find_assets(instance, args.assets)
    index = find_index(instance, assets, args.index)
    packs = build_packs(instance, assets, index)

    sound = find_sound_entry(packs, event)
    target = resolve_ogg(packs, sound) if sound is not None else None
    if target is None:
        raise SystemExit(f"Could not resolve the sound file for {event}.")

    pack, path = target
    with tempfile.TemporaryDirectory() as temp_dir:
        ogg = Path(temp_dir) / Path(path).name
        ogg.write_bytes(pack.read(path))
        file_duration = probe_duration(ogg)
        audible = audible_duration(ogg, "-60dB", 0.3)

        start = args.start if args.start is not None else max(0.0, effective - 20.0)
        start = min(max(0.0, start), file_duration)
        end = file_duration if args.full else min(effective, file_duration)
        if end <= start:
            raise SystemExit(f"Empty playback window ({start:.2f}s .. {end:.2f}s).")

        player = choose_player(args.player)[0]
        command = player_command(player, ogg, start, end)

        print(f"song:      {song_id}")
        print(f"source:    {pack.name}:{path}")
        print(f"effective: {effective:.2f}s ({round(effective * 20):d} ticks)")
        print(f"file:      {file_duration:.2f}s")
        print(f"audible:   {audible:.2f}s (trailing silence {max(0.0, file_duration - audible):.2f}s)")
        print(f"window:    {start:.2f}s .. {end:.2f}s" + (" (full tail)" if args.full else " (stops at the switch)"))
        print(f"player:    {player}")

        delta = effective - audible
        if abs(delta) <= 0.15:
            print("           switch matches the audible end")
        elif delta > 0:
            print(f"           switch is {delta:.2f}s after the music ends")
        else:
            print(f"           switch cuts the last {-delta:.2f}s of music")

        if args.dry_run:
            print("command:   " + " ".join(command))
            return 0

        print()
        try:
            subprocess.run(command, check=False)
        except KeyboardInterrupt:
            pass

    return 0


if __name__ == "__main__":
    sys.exit(main())
