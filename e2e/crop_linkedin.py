"""Crop a screenshot to LinkedIn's 1200x628 (1.91:1) from the top, per linkedInRules.md.

Usage: python -I e2e/crop_linkedin.py <raw.png> <out.png>
"""
import sys
from PIL import Image

src, dst = sys.argv[1], sys.argv[2]
im = Image.open(src).convert("RGB")
w, h = im.size
crop_h = min(h, round(w / 1.91))
im.crop((0, 0, w, crop_h)).resize((1200, 628), Image.LANCZOS).save(dst)
print(f"{src} {w}x{h} -> {dst} 1200x628")
