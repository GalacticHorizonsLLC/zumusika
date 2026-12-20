#!/usr/bin/env python3
"""Pulls an official Material Symbols Sharp icon from Google's material-design-icons
(https://fonts.google.com/icons?icon.style=Sharp) and converts it to an Android VectorDrawable
in metroui/src/main/res/drawable/ic_ms_<name>.xml.

Usage:
    python3 fetch_material_icon.py calendar_today bookmark check_circle
"""
import os, re, sys, urllib.request

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAWABLE_DIR = os.path.join(BASE_DIR, "src", "main", "res", "drawable")

def fetch(name: str):
    url = f"https://raw.githubusercontent.com/google/material-design-icons/master/symbols/web/{name}/materialsymbolssharp/{name}_24px.svg"
    svg = urllib.request.urlopen(url).read().decode("utf-8")
    paths = re.findall(r'<path[^>]*d="([^"]+)"', svg)
    if not paths:
        raise RuntimeError(f"No SVG path found for {name}")
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    android:width="24dp"',
        '    android:height="24dp"',
        '    android:viewportWidth="960"',
        '    android:viewportHeight="960">',
        '    <group android:translateY="960">',
    ]
    for p in paths:
        lines.append('        <path')
        lines.append('            android:fillColor="#FFFFFFFF"')
        lines.append(f'            android:pathData="{p}" />')
    lines.append('    </group>')
    lines.append('</vector>')
    out = os.path.join(DRAWABLE_DIR, f"ic_ms_{name}.xml")
    with open(out, "w") as f:
        f.write("\n".join(lines) + "\n")
    print(f"Wrote {out}")

if __name__ == "__main__":
    for icon_name in sys.argv[1:]:
        fetch(icon_name.strip().lower())
