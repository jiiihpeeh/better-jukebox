#!/usr/bin/env python3
"""Measure real music-disc lengths and update the Better Jukeboxes timing file.

The game switches rack and looping jukeboxes on the lengths in
``config/better_jukebox/disc_lengths.json``. Vanilla's song JSON is often longer
than the music because the OGG carries trailing silence, which sounds like a
pause before the next disc.

This tool resolves every song's ``sound_event`` to its OGG file, measures the
last audible sample with ``ffmpeg``'s silencedetect filter (below -45 dB for
0.3 s by default), and writes the result back to the timing file. It reads the vanilla asset index, mod jars,
resource packs and downloaded server packs on the local machine; nothing is
uploaded.

Usage (PolyMC):
    python3 tools/generate_disc_lengths.py \
        --instance ~/.local/share/PolyMC/instances/26.3/.minecraft

Requires ``ffmpeg`` and ``ffprobe`` in PATH. Close the world before the next
launch so the mod reads the updated file on server start.
"""

from __future__ import annotations

import argparse
import json
import math
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

SILENCE_START = re.compile(r"silence_start: ([0-9.]+)")
SILENCE_END = re.compile(r"silence_end: ([0-9.]+)")


class Pack:
    """A resource source that can answer ``assets/...`` lookups."""

    name = "pack"

    def has(self, path: str) -> bool:
        raise NotImplementedError

    def read(self, path: str) -> bytes:
        raise NotImplementedError


class ZipPack(Pack):
    def __init__(self, path: Path, name: str | None = None) -> None:
        self.path = path
        self.name = name or path.name
        self.zip = zipfile.ZipFile(path)
        self.names = set(self.zip.namelist())

    def has(self, path: str) -> bool:
        return path in self.names

    def read(self, path: str) -> bytes:
        return self.zip.read(path)

    def close(self) -> None:
        self.zip.close()


class DirPack(Pack):
    def __init__(self, root: Path) -> None:
        self.root = root
        self.name = root.name

    def has(self, path: str) -> bool:
        return (self.root / path).is_file()

    def read(self, path: str) -> bytes:
        return (self.root / path).read_bytes()


class AssetPack(Pack):
    """The vanilla assets from a launcher asset index and its objects folder."""

    name = "vanilla assets"

    def __init__(self, assets: Path, index: Path) -> None:
        self.assets = assets
        self.index = index
        data = json.loads(index.read_text())
        self.objects = data.get("objects", {})

    def has(self, path: str) -> bool:
        if path.startswith("assets/"):
            path = path[len("assets/"):]
        return path in self.objects

    def read(self, path: str) -> bytes:
        if path.startswith("assets/"):
            path = path[len("assets/"):]
        digest = self.objects[path]["hash"]
        return (self.assets / "objects" / digest[:2] / digest).read_bytes()


def split_id(value: str, default_namespace: str = "minecraft") -> tuple[str, str]:
    if ":" in value:
        namespace, path = value.split(":", 1)
        return namespace, path
    return default_namespace, value


def build_packs(instance: Path, assets: Path, index: Path) -> list[Pack]:
    packs: list[Pack] = []

    for directory, pattern in (
        (instance / "server-resource-packs", "*"),
        (instance / "resourcepacks", "*.zip"),
    ):
        if not directory.is_dir():
            continue
        for candidate in sorted(directory.glob(pattern), reverse=True):
            if candidate.is_dir():
                packs.append(DirPack(candidate))
            elif zipfile.is_zipfile(candidate):
                packs.append(ZipPack(candidate))

    mods = instance / "mods"
    if mods.is_dir():
        for candidate in sorted(mods.glob("*.jar")):
            if candidate.name.endswith(".disabled"):
                continue
            try:
                if zipfile.is_zipfile(candidate):
                    packs.append(ZipPack(candidate))
            except OSError:
                continue

    packs.append(AssetPack(assets, index))
    return packs


def find_sound_entry(packs: list[Pack], event_id: str):
    namespace, key = split_id(event_id)
    path = f"assets/{namespace}/sounds.json"

    for pack in packs:
        if not pack.has(path):
            continue
        try:
            data = json.loads(pack.read(path))
        except (json.JSONDecodeError, OSError, KeyError):
            continue
        if key in data:
            return data[key]
    return None


def resolve_ogg(packs: list[Pack], entry, depth: int = 0) -> tuple[Pack, str] | None:
    if depth > 4 or entry is None:
        return None

    sounds = entry.get("sounds", []) if isinstance(entry, dict) else entry
    for sound in sounds:
        if isinstance(sound, str):
            name, kind = sound, "file"
        elif isinstance(sound, dict):
            name, kind = sound.get("name"), sound.get("type", "file")
        else:
            continue
        if not name:
            continue

        if kind == "event":
            nested = find_sound_entry(packs, name if ":" in name else f"minecraft:{name}")
            found = resolve_ogg(packs, nested, depth + 1)
            if found:
                return found
            continue

        namespace, path = split_id(name)
        for candidate in (f"assets/{namespace}/sounds/{path}.ogg", f"assets/minecraft/sounds/{path}.ogg"):
            for pack in packs:
                if pack.has(candidate):
                    return pack, candidate

    return None


def probe_duration(path: Path) -> float:
    output = subprocess.check_output(
        [
            "ffprobe",
            "-v",
            "error",
            "-show_entries",
            "format=duration",
            "-of",
            "default=nw=1:nk=1",
            str(path),
        ],
        text=True,
    )
    return float(output.strip())


def audible_duration(path: Path, noise: str, min_silence: float) -> float:
    duration = probe_duration(path)

    result = subprocess.run(
        [
            "ffmpeg",
            "-hide_banner",
            "-nostats",
            "-i",
            str(path),
            "-af",
            f"silencedetect=noise={noise}:d={min_silence}",
            "-f",
            "null",
            "-",
        ],
        capture_output=True,
        text=True,
        check=False,
    )

    intervals: list[tuple[float, float]] = []
    start: float | None = None
    for line in result.stderr.splitlines():
        match = SILENCE_START.search(line)
        if match:
            start = float(match.group(1))
            continue
        match = SILENCE_END.search(line)
        if match and start is not None:
            intervals.append((start, float(match.group(1))))
            start = None
    if start is not None:
        intervals.append((start, duration))

    if intervals:
        tail_start, tail_end = intervals[-1]
        if tail_end >= duration - 0.25 and duration - tail_start >= min_silence:
            return tail_start

    return duration


def measure(pack: Pack, path: str, trim: bool, noise: str, min_silence: float) -> float:
    data = pack.read(path)
    with tempfile.NamedTemporaryFile(suffix=".ogg") as temp:
        temp.write(data)
        temp.flush()
        if not trim:
            return probe_duration(Path(temp.name))
        return audible_duration(Path(temp.name), noise, min_silence)


def find_index(instance: Path, assets: Path, explicit: str | None) -> Path:
    if explicit:
        return Path(explicit).expanduser()

    # PolyMC / Prism: the component version names the asset index.
    try:
        pack = json.loads((instance.parent / "mmc-pack.json").read_text())
        version = next(component["version"] for component in pack["components"] if component.get("uid") == "net.minecraft")
        meta = instance.parent.parent.parent / "meta" / "net.minecraft" / f"{version}.json"
        index_id = json.loads(meta.read_text())["assetIndex"]["id"]
        candidate = assets / "indexes" / f"{index_id}.json"
        if candidate.is_file():
            return candidate
    except (OSError, KeyError, StopIteration, json.JSONDecodeError):
        pass

    indexes = assets / "indexes"
    if not indexes.is_dir():
        raise SystemExit(f"No asset indexes found in {indexes}; pass --index")

    candidates = sorted(indexes.glob("*.json"), key=lambda path: path.stat().st_mtime, reverse=True)
    if not candidates:
        raise SystemExit(f"No asset indexes found in {indexes}; pass --index")

    return candidates[0]


def find_assets(instance: Path, explicit: str | None) -> Path:
    if explicit:
        return Path(explicit).expanduser()

    candidates = [
        instance / "assets",
        instance.parent.parent.parent / "assets",
        Path.home() / ".local/share/PolyMC/assets",
        Path.home() / ".minecraft/assets",
        Path.home() / "Library/Application Support/minecraft/assets",
    ]
    for candidate in candidates:
        if (candidate / "indexes").is_dir() and (candidate / "objects").is_dir():
            return candidate

    raise SystemExit("Could not find the assets folder; pass --assets")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--instance", default=os.environ.get("MINECRAFT_INSTANCE", "."), help="Minecraft instance (.minecraft) folder")
    parser.add_argument("--db", help="disc_lengths.json path (default: <instance>/config/better_jukebox/disc_lengths.json)")
    parser.add_argument("--assets", help="launcher assets folder (default: auto-detect)")
    parser.add_argument("--index", help="asset index JSON (default: newest in <assets>/indexes)")
    parser.add_argument("--no-trim", action="store_true", help="use the full OGG duration instead of trimming trailing silence")
    parser.add_argument("--silence-db", default="-45dB", help="silence threshold for trailing-silence detection (default: -45dB)")
    parser.add_argument("--silence-seconds", type=float, default=0.3, help="minimum trailing silence to trim (default: 0.3)")
    parser.add_argument("--bundled", help="also write a flat song -> seconds map for bundling in the mod")
    parser.add_argument("--exclude", action="append", default=[], help="song id to leave out of --bundled (repeatable)")
    parser.add_argument("--dry-run", action="store_true", help="print measurements without writing the timing file")
    args = parser.parse_args()

    instance = Path(args.instance).expanduser().resolve()
    db_path = Path(args.db).expanduser() if args.db else instance / "config/better_jukebox/disc_lengths.json"
    if not db_path.is_file():
        raise SystemExit(
            f"{db_path} does not exist. Launch the world once with Better Jukeboxes 0.10.5+ "
            "so the mod generates it, then run this tool."
        )

    assets = find_assets(instance, args.assets)
    index = find_index(instance, assets, args.index)
    packs = build_packs(instance, assets, index)

    database = json.loads(db_path.read_text())
    measured = 0
    unresolved = 0
    trimmed_total = 0.0
    measured_ids: list[str] = []

    print(f"{'song':32s} {'previous':>9s} {'measured':>9s} {'silence':>8s}")
    for song_id, entry in sorted(database.items()):
        previous = float(entry.get("length_seconds", 0.0))
        event = entry.get("sound_event", "")
        sound = find_sound_entry(packs, event) if event else None
        target = resolve_ogg(packs, sound) if sound is not None else None

        if target is None:
            unresolved += 1
            print(f"{song_id:32s} {previous:9.3f} {'unresolved':>9s}")
            continue

        pack, path = target
        try:
            seconds = measure(pack, path, not args.no_trim, args.silence_db, args.silence_seconds)
        except (OSError, ValueError, subprocess.SubprocessError) as error:
            unresolved += 1
            print(f"{song_id:32s} {previous:9.3f} {'error':>9s}  {error}")
            continue

        seconds = max(0.05, round(seconds, 3))
        entry["length_seconds"] = seconds
        entry["length_ticks"] = max(1, math.ceil(seconds * 20.0))
        measured += 1
        measured_ids.append(song_id)
        trimmed_total += max(0.0, previous - seconds)
        print(f"{song_id:32s} {previous:9.3f} {seconds:9.3f} {previous - seconds:8.3f}")

    print(f"\nmeasured {measured} songs, {unresolved} unresolved, {trimmed_total:.2f}s of trailing silence removed")

    if args.dry_run:
        print("dry run: timing file not changed")
        return 0

    db_path.write_text(json.dumps(database, indent=2) + "\n")
    print(f"updated {db_path}")

    if args.bundled:
        bundled = {
            song_id: database[song_id]["length_seconds"]
            for song_id in sorted(measured_ids)
            if song_id not in args.exclude
        }
        bundled_path = Path(args.bundled).expanduser()
        bundled_path.parent.mkdir(parents=True, exist_ok=True)
        bundled_path.write_text(json.dumps(bundled, indent=2) + "\n")
        print(f"wrote {len(bundled)} built-in defaults to {bundled_path}")
    print("Restart the world so the mod reloads the timings.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
