#!/usr/bin/env python3
"""Generate the independently synthesized .29 WP7.8-inspired warm key click.

No firmware audio is read. Parameters are original: a damped resonator bank
plus seeded filtered noise, informed only by approximate duration/register.
Runtime ships a generated PCM constant, not a copy of any firmware asset.
Reproducible using Python 3, NumPy 2.3.5 and SciPy 1.17.0.
"""
from pathlib import Path
import argparse, hashlib, io, wave

import numpy as np
from scipy import signal

RATE = 44100

def samples():
    n = round(RATE * .031)
    t = np.arange(n) / RATE
    rng = np.random.default_rng(1701)
    attack = np.minimum(1, t / .00045)
    envelope = np.exp(-t / .003)
    tone = (.95 * np.sin(2*np.pi*670*t)
            + .12 * np.sin(2*np.pi*940*t + .2)
            + .055 * np.sin(2*np.pi*1460*t + .6))
    noise = signal.sosfilt(signal.butter(2, [250,4500], fs=RATE, btype='bandpass',
                                       output='sos'), rng.normal(0,1,n))
    transient = signal.sosfilt(signal.butter(2, [900,6500], fs=RATE, btype='bandpass',
                                           output='sos'), rng.normal(0,1,n)) * np.exp(-t/.0008)
    surface = signal.sosfilt(signal.butter(1, [400,2100], fs=RATE, btype='bandpass',
                                         output='sos'), rng.normal(0,1,n)) * np.exp(-t/.009)
    x = attack*(envelope*(tone+.075*noise)+.11*transient+.035*surface)
    x -= np.mean(x)*np.exp(-t/.004)
    x *= np.clip((n-1-np.arange(n))/(.0025*RATE),0,1)
    x = x/max(np.max(np.abs(x)),1e-12)*.68
    return np.rint(np.clip(x,-.999969,.999969)*32767).astype('<i2').tobytes()

def wav(data):
    b = io.BytesIO()
    with wave.open(b, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE); w.writeframes(data)
    return b.getvalue()

def kotlin(data):
    # Chunked, pure ASCII Kotlin constants are identical on host and Android.
    h = data.hex()
    chunks = [h[i:i+96] for i in range(0,len(h),96)]
    return ('    private const val WP78_WARM_PCM_HEX =\n'
            + ' +\n'.join('        "'+part+'"' for part in chunks))

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--wav',type=Path,help='Write the independently synthesized WAV.')
    parser.add_argument('--kotlin',type=Path,help='Write Kotlin PCM constant fragment.')
    args = parser.parse_args()
    pcm=samples(); rendered=wav(pcm)
    if args.wav: args.wav.write_bytes(rendered)
    if args.kotlin: args.kotlin.write_text(kotlin(pcm)+'\n')
    print('Generated',len(pcm)//2,'PCM frames;',len(rendered),'WAV bytes; SHA256',
          hashlib.sha256(rendered).hexdigest())
