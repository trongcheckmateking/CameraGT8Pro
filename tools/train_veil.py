"""Fit a small on-device regressor for a synthetic white veil in sRGB.

Only randomized colour patches are used. The target is the added neutral
offset in 8-bit code values, not distance, depth or atmospheric visibility.
Run with Python and NumPy. Results are embedded in Optics.Veil.
"""
import numpy as np


def samples(seed, blocks):
    rng = np.random.default_rng(seed)
    features, targets = [], []
    for _ in range(blocks):
        n = 192
        base = rng.uniform(.0, .32, (n, 1, 1))
        shape = rng.uniform(.56, 2.1, (n, 1, 1))
        light = base + (1-base)*rng.uniform(.47,1.23,(n,1,1))*rng.random((n, 384, 1))**shape
        rgb = light + rng.normal(size=(n,384,3))*rng.uniform(.01, .19, (n,1,1))
        rgb = np.clip(rgb,0,1)
        veil = np.maximum(0,rng.uniform(-.12,.32,(n,1,1)))
        rgb = np.rint(255*(veil*rng.uniform(.82,1,(n,1,1)) + rgb*(1-veil)))
        y = np.floor((rgb @ [54,183,19] + 128)/256)
        lo, mid, hi = np.sort(y,axis=1)[:,[7,191,376]].T
        dark = np.sort(rgb.min(axis=2),axis=1)[:,7]
        spread = np.ptp(rgb,axis=2).mean(axis=1)
        features.append(np.column_stack([np.ones(n),lo,mid,hi,dark,spread,lo*dark/255]))
        targets.append(veil.ravel()*255)
    return np.vstack(features),np.hstack(targets)


if __name__=="__main__":
    x,y=samples(5200,48)
    coefficients=np.linalg.solve(x.T@x+np.diag([0]+[10]*6),x.T@y)
    xx,yy=samples(1702300,12)
    err=np.abs((xx@coefficients).clip(0,82)-yy).mean()
    baseline=np.abs(np.median(y)-yy).mean()
    print('fit',len(x),'validation',len(xx),'MAE',round(err,3),'baseline',round(baseline,3))
    print(', '.join(f'{v:.7f}' for v in coefficients))
    assert err<baseline*.78
