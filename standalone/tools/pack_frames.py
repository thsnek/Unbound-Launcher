"""Build seekable resources for the 480x360, 30 fps source. Requires FFmpeg."""
import argparse
from pathlib import Path
import struct
import subprocess
import tempfile


def pack(folder, destination):
    # Offsets are relative to the end of the index. Identical frames share payload.
    frames = sorted(folder.glob('*.webp'))
    if len(frames) != 6572:
        raise ValueError('Expected 6572 frames')
    unique = {}
    index = bytearray()
    size = 0
    for path in frames:
        data = path.read_bytes()
        if data not in unique:
            unique[data] = size
            size += len(data)
        index.extend(struct.pack('>II', unique[data], len(data)))
    with destination.open('wb') as out:
        out.write(struct.pack('>II', len(frames), 30))
        out.write(index)
        for data in unique:
            out.write(data)


if __name__ == '__main__':
    args = argparse.ArgumentParser()
    args.add_argument('source')
    source = args.parse_args().source
    raw = Path(__file__).resolve().parents[1] / 'res/raw'
    with tempfile.TemporaryDirectory() as folder:
        subprocess.run(['ffmpeg', '-v', 'error', '-i', source, '-map', '0:v',
                        '-fps_mode', 'passthrough', '-c:v', 'libwebp', '-quality', '65',
                        '-compression_level', '2', '-start_number', '0', folder + '/%05d.webp'],
                       check=True)
        pack(Path(folder), raw / 'ub_frames.ubv')
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', source, '-map', '0:a', '-c:a',
                    'copy', raw / 'ub_track.m4a'], check=True)
