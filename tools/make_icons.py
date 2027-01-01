# -*- coding: utf-8 -*-
"""构建前把设计好的图标切成 Android 需要的五种尺寸。"""
import io
import os
import urllib.request

from PIL import Image, ImageDraw

ICON_URL = "https://aka.doubaocdn.com/s/OX3tyzdqdj"
BASE = os.path.join("app", "src", "main", "res")
SIZES = [
    ("mipmap-mdpi", 48),
    ("mipmap-hdpi", 72),
    ("mipmap-xhdpi", 96),
    ("mipmap-xxhdpi", 144),
    ("mipmap-xxxhdpi", 192),
]


def download():
    req = urllib.request.Request(ICON_URL, headers={"User-Agent": "Mozilla/5.0"})
    raw = urllib.request.urlopen(req, timeout=30).read()
    if len(raw) < 20000:
        raise ValueError("图标体积异常")
    return Image.open(io.BytesIO(raw)).convert("RGB")


def fallback():
    im = Image.new("RGB", (512, 512), (18, 33, 63))
    d = ImageDraw.Draw(im)
    d.polygon(
        [(256, 96), (372, 212), (306, 212), (306, 336), (206, 336), (206, 212), (140, 212)],
        fill=(64, 160, 255),
    )
    return im


def main():
    try:
        im = download()
        print("图标来源：在线设计稿", im.size)
    except Exception as e:
        im = fallback()
        print("图标下载失败，改用兜底图：", e)
    for folder, side in SIZES:
        path = os.path.join(BASE, folder)
        os.makedirs(path, exist_ok=True)
        im.resize((side, side), Image.LANCZOS).save(
            os.path.join(path, "ic_launcher.png"), optimize=True
        )
        print(folder, side, "ok")


if __name__ == "__main__":
    main()
