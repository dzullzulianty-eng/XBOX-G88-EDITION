#!/usr/bin/env python3
"""Check a native Android shared library's ABI and 16 KiB ELF alignment."""
from __future__ import annotations

import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

PAGE_SIZE = 16 * 1024


@dataclass(frozen=True)
class LoadSegment:
    start: int
    end: int
    writable: bool


def run_readelf(readelf: str, *args: str) -> str:
    result = subprocess.run(
        [readelf, *args], check=False, capture_output=True, text=True
    )
    if result.returncode != 0:
        message = result.stderr.strip() or result.stdout.strip()
        raise RuntimeError(f"readelf {' '.join(args)} failed: {message}")
    return result.stdout


def verify(readelf: str, path: Path) -> list[str]:
    header = run_readelf(readelf, "--file-header", str(path))
    if not re.search(r"Class:\s+ELF64\b", header):
        raise ValueError("not an ELF64 library")
    if not re.search(r"Machine:\s+AArch64\b", header):
        raise ValueError("not an ARM64/AArch64 library")
    if not re.search(r"Type:\s+DYN\b", header):
        raise ValueError("not an ELF shared object (expected Type DYN)")

    program_headers = run_readelf(readelf, "--program-headers", "--wide", str(path))
    loads: list[LoadSegment] = []
    relro: tuple[int, int] | None = None

    for line in program_headers.splitlines():
        fields = line.split()
        if not fields:
            continue
        if fields[0] == "LOAD":
            if len(fields) < 8:
                raise ValueError(f"cannot parse LOAD program header: {line.strip()}")
            offset = int(fields[1], 16)
            start = int(fields[2], 16)
            memory_size = int(fields[5], 16)
            align = int(fields[-1], 16)
            if align < PAGE_SIZE:
                raise ValueError(
                    f"PT_LOAD alignment {align:#x} is below 16 KiB ({PAGE_SIZE:#x})"
                )
            if (offset - start) % PAGE_SIZE != 0:
                raise ValueError(
                    "PT_LOAD file offset and virtual address are not congruent at 16 KiB"
                )
            flags = "".join(fields[6:-1])
            if "W" in flags and "E" in flags:
                raise ValueError("writable-executable PT_LOAD segment violates W^X")
            loads.append(LoadSegment(start, start + memory_size, "W" in flags))
        elif fields[0] == "GNU_RELRO":
            if len(fields) < 7:
                raise ValueError(f"cannot parse GNU_RELRO program header: {line.strip()}")
            start = int(fields[2], 16)
            memory_size = int(fields[5], 16)
            relro = (start, start + memory_size)

    if not loads:
        raise ValueError("no PT_LOAD program headers found")

    if relro is None:
        raise ValueError("missing PT_GNU_RELRO segment")

    relro_start, relro_end = relro
    relro_loads = [
        segment for segment in loads
        if segment.writable
        and segment.start <= relro_start
        and segment.end >= relro_end
    ]
    if not relro_loads:
        raise ValueError("PT_GNU_RELRO is not contained in a writable PT_LOAD segment")
    if relro_end % PAGE_SIZE != 0 and any(
        segment.end > relro_end for segment in relro_loads
    ):
        # When writable data follows GNU_RELRO inside the same PT_LOAD, the
        # end must be page-aligned or the linker may make that tail read-only.
        raise ValueError(
            "GNU_RELRO end must be 16 KiB aligned when writable data follows "
            "inside the same PT_LOAD segment"
        )

    return ["ELF64", "AArch64 shared object", "PT_LOAD 16 KiB aligned", "W^X clean", "GNU_RELRO valid"]


def main() -> int:
    if len(sys.argv) < 3:
        print(
            f"usage: {Path(sys.argv[0]).name} <llvm-readelf> <library.so> [library.so ...]",
            file=sys.stderr,
        )
        return 2

    readelf, *files = sys.argv[1:]
    failed = False
    for name in files:
        path = Path(name)
        try:
            details = verify(readelf, path)
            print(f"OK {path}: {', '.join(details)}")
        except (OSError, RuntimeError, ValueError) as exc:
            failed = True
            print(f"FAIL {path}: {exc}", file=sys.stderr)
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
