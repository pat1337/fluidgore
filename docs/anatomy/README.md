# Anatomy models: how they are made, and how to add an animal

Every animal's insides are Blockbench models generated from Java, never drawn by hand. The `.bbmodel` files, their
textures and previews are committed under `art/` so they can be opened straight from a clone, but the source of truth is
the generator: change the generator and re-run it, never edit a `.bbmodel`, texture, preview or `piece_table.json`.

## The tools

| File | Role |
|---|---|
| `tools/AnatomyKit.java` | the shared kit: signed-distance shapes (ellipsoids, tubes, unions, cuts), tissues, the named-parts list, the voxel grid, box merging and the preview ray caster |
| `tools/Quadruped.java` | the four-legged body plan: trunk frame and axial skeleton (vertebrae, ribs, breastbone, shoulder blades, pelvis, spinal cord), driven by a species' `Body` (measurements, vertebral formula, tissues) |
| `tools/SheepAnatomyModels.java` | the sheep (ewe, ram, ewe lamb, ram lamb): organs, head, legs; writes `art/sheep_anatomy*` **and** the mod's sheep tables (`sheep_trunk.bin`, `sheep_head.bin`, `SheepLegs.java`, `SheepSheet.java`, `docs/sheets/sheep.md`) |
| `tools/CowAnatomyModels.java` | the cow, built from the sheep's method; writes only `art/cow_anatomy*` |
| `tools/ExportCowAnatomy.ps1` | packs `art/cow_anatomy_32x/piece_table.json` into the mod's cow table |
| `tools/AnatomyPack.java` | turns a generated Java table into the compact `.bin` the mod reads (`AnatomyData`) |

```
java tools/SheepAnatomyModels.java art/sheep_anatomy   # about 1.5 minutes, also rewrites the sheep tables in src/
java tools/CowAnatomyModels.java art/cow_anatomy       # about 2 minutes, art only
```

Both are deterministic (fixed seeds, name-based uuids): a re-run with no source change gives byte-identical files, so
`git status` after a run shows exactly what a change did.

## Adding an animal (chicken, pig, goat, ...)

Follow the cow; `cow.md` is the full write-up of how it was derived from the sheep.

1. **Start a generator** `tools/<Animal>AnatomyModels.java` beside the cow's, pulling in `AnatomyKit`. A quadruped
   gives `Quadruped` a `Body`; a two-legged bird (the chicken) does not fit `Quadruped`'s frame and needs its own
   body plan (keel, fused synsacrum, air sacs, crop, gizzard, cloaca), reusing `AnatomyKit` for shapes and grid.
2. **Sculpt in centimetres** in the animal's own frame (+x its right, +y up, -z towards the head), every organ once,
   where it lies in a standing adult. Write the sources used and what each informed into the art README, as
   `cow.md` does.
3. **Fit to the vanilla model.** Read the vanilla mob's model class (`createBodyLayer`) for its part boxes, fit each
   part independently, inside the hide and cover the mod draws itself. Export full-size, 16x (1 voxel = 1 model
   pixel) and 32x (the mod's own grain).
4. **Write a manifest and piece table** like `art/cow_anatomy/manifest.json` and `piece_table.json`: ids, bounds,
   pivots, materials, art states. Tissue names map to `Anatomy.Kind`; organ names to the `fluidgore.organ.*` keys.
5. **Validate**: re-run and compare (no differences), no zero-size or duplicate cubes, every organ wins voxels in
   the 32x overlap report, laterality right in both frames, previews looked at from every side.
6. **Wire it in** only after the art is right: pack the 32x table into a `.bin` and add the species to
   `Anatomy` / `Beast`.

## Reference notes

- `cow.md` - coordinate systems, manifest format, one-organ-as-one-object rules, art states, sources, simplifications
  and validation, as done for the cow.
- `sheep-checklist.md` - which parts of a sheep are geometry, cut face or name only, at the mod's grain.
- `sheep-gaps.md` - what the sheep still lacks (2026-12-01), and what to fix before treating it as the template.
