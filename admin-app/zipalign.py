#!/usr/bin/env python3
"""Minimal zipalign: rewrite a zip so every entry's data starts on a 4-byte
boundary (padding via local-header extra field). Usage: zipalign.py in.apk out.apk"""
import struct
import sys
import zipfile


def main() -> int:
    if len(sys.argv) != 3:
        print("usage: zipalign.py <in.zip> <out.zip>", file=sys.stderr)
        return 2
    src_path, dst_path = sys.argv[1], sys.argv[2]
    zin = zipfile.ZipFile(src_path, "r")
    zout = zipfile.ZipFile(dst_path, "w", allowZip64=True)
    offset = 0
    for info in zin.infolist():
        data = zin.read(info.filename)
        name_bytes = info.filename.encode("utf-8")
        base = offset + 30 + len(name_bytes)
        rem = base % 4
        if rem == 0:
            extra = b""
        else:
            data_len = (4 - rem) % 4
            extra = struct.pack("<HH", 0xFFFF, data_len) + b"\x00" * data_len
        new_info = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        new_info.compress_type = info.compress_type
        new_info.external_attr = info.external_attr
        new_info.internal_attr = info.internal_attr
        new_info.create_system = info.create_system
        new_info.extra = extra
        zout.writestr(new_info, data)
        offset = zout.fp.tell()
    zout.close()
    zin.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
