# AcceleratedDamage icon

## The icon

`docs/icon/icon.png` is the current icon. Its SHA-256 is `d05b9159a3bb46f5f3020a808a9e79e0bab2ee892ddecf592b87dec12ec9a1d6`.

## Making the icon

The icon is deterministic Pillow pixel art. Its regeneration reads only pixel2/render.py and the vanilla sprites under pixel/sources/ and pixel2/sources/. The committed output scene or metadata is kept when the render writes one. Files for rejected candidates, earlier icons, capture harnesses, verification runs and duplicate round-3 copies were removed because this render does not read them.

## Regenerating

```sh
cd docs/icon/provenance && python3 pixel2/render.py
```

Compare the regenerated pixels with the committed icon. Blender renders in this repository were run headless on CPU.
