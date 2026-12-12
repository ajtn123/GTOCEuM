"""Reads GTOCore's multiblock structure files (src/main/resources/pattern/*.mbs).

The format is GTOLib's, which is not available, so it is read from the files: a gzip stream holding the int -1, a
version byte (15), a byte 1, the char, string and aisle directions as RelativeDirection ordinals (UP, DOWN, LEFT,
RIGHT, FRONT, BACK), a varint aisle count, and per aisle a varint string count and its strings, each a big-endian
unsigned short length and the characters.
"""
# SPDX-License-Identifier: MIT
import gzip
import pathlib
import struct

DIRECTIONS = ['UP', 'DOWN', 'LEFT', 'RIGHT', 'FRONT', 'BACK']


class Piece:
    def __init__(self, char_dir, string_dir, aisle_dir, aisles):
        self.char_dir, self.string_dir, self.aisle_dir, self.aisles = char_dir, string_dir, aisle_dir, aisles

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


if __name__ == '__main__':
    import sys
    sizes = []
    for p in sorted(pathlib.Path(sys.argv[1]).glob('*.mbs')):
        piece = read(p)
        sizes.append((len(piece.aisles) * len(piece.aisles[0]) * len(piece.aisles[0][0]), p.stem))
        widths = {len(r) for a in piece.aisles for r in a}
        heights = {len(a) for a in piece.aisles}
        if len(widths) > 1 or len(heights) > 1:
            print('ragged', p.stem, widths, heights)
    print(len(sizes), 'files read; largest', sorted(sizes)[-3:])
