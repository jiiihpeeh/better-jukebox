#!/usr/bin/env python3
"""Play a disc's actual audio so you can hear and pin the timing.

The game switches the rack at the length in
``config/better_jukebox/disc_lengths.json``. This tool resolves the disc to its
OGG, plays the window around the switch point with mpv/ffplay/vlc, and can
report the level at a chosen time.

Examples:
    # Play the 20 seconds before the switch and stop at the switch
    python3 tools/audition_disc.py --song minecraft:pigstep

    # Hear the full tail, including the silence after the switch point
    python3 tools/audition_disc.py --song minecraft:pigstep --full

    # Show a level table for the last 30 seconds
    python3 tools/audition_disc.py --song minecraft:tears --levels

    # Play around a time you picked by ear, and report its level
    python3 tools/audition_disc.py --song minecraft:tears --at 169.5

    # Save the picked time as the local cutoff
    python3 tools/audition_disc.py --song minecraft:tears --at 169.5 --save

    # Just print the resolved file and player command
    python3 tools/audition_disc.py --song minecraft:pigstep --dry-run
"""

from __future__ import annotations

import argparse
import json
import math
import os
import shutil
import struct
import subprocess
import sys
import tempfile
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

SAMPLE_RATE = 8000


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
        f"--start-time={start:.3f}",
        f"--stop-time={end:.3f}",
        str(file),
    ]


def decode(path: Path, start: float, duration: float) -> tuple[bytes, int]:
    return (
        subprocess.check_output(
            [
                "ffmpeg",
                "-v",
                "error",
                "-ss",
                f"{max(0.0, start):.3f}",
                "-t",
                f"{max(0.001, duration):.3f}",
                "-i",
                str(path),
                "-f",
                "s16le",
                "-ac",
                "1",
                "-ar",
                str(SAMPLE_RATE),
                "-",
            ]
        ),
        SAMPLE_RATE,
    )


def db_from_pcm(raw: bytes) -> float:
    if len(raw) < 2:
        return float("-inf")
    samples = struct.unpack("<%dh" % (len(raw) // 2), raw)
    mean_square = sum(sample * sample for sample in samples) / len(samples)
    if mean_square <= 0.0:
        return float("-inf")
    return 20.0 * math.log10(math.sqrt(mean_square) / 32768.0)


def level_at(path: Path, seconds: float, window: float = 0.4) -> float:
    raw, _ = decode(path, seconds - window / 2.0, window)
    return db_from_pcm(raw)


def print_levels(path: Path, file_duration: float, center: float, seconds: float, current: float) -> None:
    start = max(0.0, center - seconds)
    end = min(file_duration, center + 2.0)
    raw, rate = decode(path, start, end - start)
    samples = struct.unpack("<%dh" % (len(raw) // 2), raw)

    print(f"levels {start:.1f}s .. {end:.1f}s (1s RMS):")
    step = rate
    for offset in range(0, max(1, len(samples)), step):
        time = start + offset / rate
        chunk = samples[offset:offset + step]
        mean_square = sum(sample * sample for sample in chunk) / max(1, len(chunk))
        level = float("-inf") if mean_square <= 0.0 else 20.0 * math.log10(math.sqrt(mean_square) / 32768.0)
        marker = "  <-- current" if abs(time - current) < 0.5 else ""
        print(f"  {time:7.2f}s {level:7.1f} dB{marker}")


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
    parser.add_argument("--levels", type=float, nargs="?", const=30.0, help="print a 1s level table for this many seconds before the switch or --at (default: 30)")
    parser.add_argument("--at", type=float, help="center the playback window on this time and report its dB level")
    parser.add_argument("--window", type=float, default=3.0, help="seconds on each side of --at (default: 3)")
    parser.add_argument("--save", action="store_true", help="with --at, write that time into the timing file")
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
        audible = audible_duration(ogg, "-45dB", 0.3)

        if args.levels:
            print_levels(ogg, file_duration, args.at if args.at is not None else effective, args.levels, effective)
            if args.at is None:
                return 0

        if args.at is not None:
            start = max(0.0, args.at - args.window)
            end = min(file_duration, args.at + args.window)
            level = level_at(ogg, args.at)
        else:
            start = args.start if args.start is not None else max(0.0, effective - 20.0)
            start = min(max(0.0, start), file_duration)
            end = file_duration if args.full else min(effective, file_duration)
            level = None

        if end <= start:
            raise SystemExit(f"Empty playback window ({start:.2f}s .. {end:.2f}s).")

        player = choose_player(args.player)[0]
        command = player_command(player, ogg, start, end)

        print(f"song:      {song_id}")
        print(f"source:    {pack.name}:{path}")
        print(f"effective: {effective:.2f}s ({round(effective * 20):d} ticks)")
        print(f"file:      {file_duration:.2f}s")
        print(f"audible:   {audible:.2f}s (-45 dB, trailing {max(0.0, file_duration - audible):.2f}s)")
        if level is not None:
            print(f"at:        {args.at:.2f}s = {level:.1f} dB")
        print(f"window:    {start:.2f}s .. {end:.2f}s" + (" (full tail)" if args.full else ""))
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
        else:
            print()
            try:
                subprocess.run(command, check=False)
            except KeyboardInterrupt:
                pass

        if args.save:
            if args.at is None:
                raise SystemExit("--save needs --at <seconds>.")
            if args.dry_run:
                print(f"would save {song_id} = {args.at:.3f}s in {db_path}")
                return 0
            entry["length_seconds"] = round(args.at, 3)
            entry["length_ticks"] = max(1, math.ceil(args.at * 20.0))
            db_path.write_text(json.dumps(database, indent=2) + "\n")
            print(f"saved {song_id} = {args.at:.3f}s in {db_path}")
            if args.at > audible + 0.15:
                print(f"note: {args.at - audible:.2f}s past the -45 dB end; the mod clamps to its built-in value on boot")

    return 0


if __name__ == "__main__":
    sys.exit(main())
