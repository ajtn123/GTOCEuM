# SPDX-License-Identifier: MIT
"""Reads GTOCore's multiblock structure files (src/main/resources/pattern/*.mbs).

The format is GTOLib's, which is not available, so it is read from the files: a gzip stream holding the int -1, a
version byte (15), a byte 1, the char, string and aisle directions as RelativeDirection ordinals (UP, DOWN, LEFT,
RIGHT, FRONT, BACK), a varint aisle count, and per aisle a varint string count and its strings, each a big-endian
unsigned short length and the characters.
"""
import gzip
import struct
from typing import NamedTuple

DIRECTIONS = ['UP', 'DOWN', 'LEFT', 'RIGHT', 'FRONT', 'BACK']


class Piece(NamedTuple):
    char_dir: str
    string_dir: str
    aisle_dir: str
    aisles: list

    def symbols(self):
        return sorted({c for aisle in self.aisles for row in aisle for c in row})


def read(path):
    data = gzip.open(path).read()
    pos = 0

    def byte():
        nonlocal pos
        pos += 1
        return data[pos - 1]

    def varint():
        value, shift = 0, 0
        while True:
            b = byte()
            value |= (b & 0x7f) << shift
            if not b & 0x80:
                return value
            shift += 7

    magic, = struct.unpack_from('>i', data, 0)
    pos = 4
    version, flag = byte(), byte()
    if magic != -1 or version != 15 or flag != 1:
        raise ValueError(f'{path}: unknown header {data[:6].hex()}')
    dirs = [DIRECTIONS[byte()] for _ in range(3)]
    aisles = []
    for _ in range(varint()):
        rows = []
        for _ in range(varint()):
            length, = struct.unpack_from('>H', data, pos)
            pos += 2
            rows.append(data[pos:pos + length].decode('utf-8'))
            pos += length
        aisles.append(rows)
    if pos != len(data):
        raise ValueError(f'{path}: {len(data) - pos} bytes left over')
    return Piece(*dirs, aisles)


def copy(source, target):
    """Copies a structure file unless the target has the same bytes already."""
    data = source.read_bytes()
    if not target.exists() or target.read_bytes() != data:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
