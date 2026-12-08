# Telekinesis icon

## The icon

`docs/icon/icon.png` is the current icon. Its SHA-256 is `ce455da29766644688936df069b6eef0144121ed2871b9618bc8633b8b299b81`.

## Making the icon

The icon is a headless Blender Cycles render. Its regeneration reads only telekinesis/02-right-sweep.py, render_variants.py and telekinesis/approved-source.blend. The committed output scene or metadata is kept when the render writes one. Files for rejected candidates, earlier icons, capture harnesses, verification runs and duplicate round-3 copies were removed because this render does not read them.

## Regenerating

```sh
cd docs/icon/provenance && nix shell nixpkgs#blender --command blender --background -noaudio --python telekinesis/02-right-sweep.py
```

Compare the regenerated pixels with the committed icon. Blender renders in this repository were run headless on CPU.
