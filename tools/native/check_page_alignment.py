#!/usr/bin/env python3
"""Check native libraries in APK/AAR files for 16 KB page-size support.

Usage: python tools/native/check_page_alignment.py FILE.apk|FILE.aar [...]

For every .so file it reports the smallest PT_LOAD segment alignment (must be at
least 16384 on 64-bit ABIs) and, inside APKs, whether the library is stored
uncompressed at a 16 KB boundary. Exit code 1 if any 64-bit library fails.
"""

import struct
import sys
import zipfile

PAGE = 16384
SIXTY_FOUR_BIT = ("arm64-v8a", "x86_64")


def load_alignments(data):
    if data[:4] != b"\x7fELF":
        return None
    is64 = data[4] == 2
    if is64:
        phoff, = struct.unpack_from("<Q", data, 0x20)
        phentsize, phnum = struct.unpack_from("<HH", data, 0x36)
    else:
        phoff, = struct.unpack_from("<I", data, 0x1C)
        phentsize, phnum = struct.unpack_from("<HH", data, 0x2A)
    aligns = []
    for i in range(phnum):
        base = phoff + i * phentsize
        p_type, = struct.unpack_from("<I", data, base)
        if p_type != 1:  # PT_LOAD
            continue
        align, = struct.unpack_from("<Q", data, base + 48) if is64 else struct.unpack_from("<I", data, base + 28)
        aligns.append(align)
    return aligns


def data_offset(raw, info):
    # Local file header: 30 fixed bytes, then the name and the extra field.
    name_len, extra_len = struct.unpack_from("<HH", raw, info.header_offset + 26)
    return info.header_offset + 30 + name_len + extra_len


def check(path):
    failures = 0
    with open(path, "rb") as handle:
        raw = handle.read()
    with zipfile.ZipFile(path) as archive:
        libs = [i for i in archive.infolist() if i.filename.endswith(".so")]
        if not libs:
            print(f"{path}: no native libraries")
            return 0
        for info in sorted(libs, key=lambda i: i.filename):
            parts = info.filename.split("/")
            abi = parts[-2] if len(parts) >= 2 else "?"
            aligns = load_alignments(archive.read(info))
            if aligns is None:
                print(f"  ?     {info.filename}: not an ELF file")
                continue
            elf_ok = min(aligns) >= PAGE
            notes = [f"LOAD align {min(aligns)}"]
            if path.endswith(".apk"):
                stored = info.compress_type == zipfile.ZIP_STORED
                zip_ok = stored and data_offset(raw, info) % PAGE == 0
                notes.append("stored at 16 KB" if zip_ok else ("compressed" if not stored else "stored, not 16 KB aligned"))
                elf_ok = elf_ok and (zip_ok or not stored)
            needed = abi in SIXTY_FOUR_BIT
            status = "ok" if elf_ok else ("FAIL" if needed else "n/a")
            failures += status == "FAIL"
            print(f"  {status:<5} {info.filename}: {', '.join(notes)}")
    return failures


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    total = 0
    for path in sys.argv[1:]:
        print(path)
        total += check(path)
    print(f"\n{total} 64-bit libraries without 16 KB support")
    return 1 if total else 0


if __name__ == "__main__":
    sys.exit(main())
