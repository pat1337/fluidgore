# Sheep anatomy at 32x

The same veterinary model of a ewe as `../sheep_anatomy`, at the scale of the game: at one scale (4.74 cm a pixel)
inside the vanilla sheep's fleece, which is its 8x6x16 body grown 1.75 px each way, so the ewe keeps her proportions
and the wool hides what reaches past the body (the top of the back, the floor of the belly, the brisket and the
rump); cut into voxels of 16/32 of a pixel and drawn with the mod's own `anatomy.png` tiles, exactly as the game
draws them. The mod's ruminant trunk (`src/main/resources/assets/fluidgore/anatomy/sheep_trunk.bin`) is generated from `sheep_trunk_32x`.

| File | What | Cubes |
|---|---|---|
| `sheep_trunk_32x.bbmodel` | Sheep trunk at 32x (as the mod draws it) | 2189 |
| `sheep_organs_32x.bbmodel` | Sheep organs at 32x (skeleton and diaphragm left out) | 1926 |
| `sheep_liver_32x.bbmodel` | Sheep liver at 32x | 24 |
| `sheep_heart_lungs_32x.bbmodel` | Sheep heart and lungs at 32x | 129 |
| `sheep_stomachs_32x.bbmodel` | Sheep stomachs at 32x | 136 |
| `sheep_guts_32x.bbmodel` | Sheep intestines, kidneys, spleen at 32x | 92 |
| `sheep_skeleton_32x.bbmodel` | Sheep trunk skeleton at 32x | 228 |

- Blockbench units are the vanilla sheep's own model pixels: the body is x -4..4, 12..18 up, z -8..8, the head
  towards north (-Z). As in the game's model, the sheep's right is -X.
- The `vanilla_sheep_reference` group (hidden) is the vanilla body, head and legs: show it to see where the organs sit.
- Every cube is named by its tissue; groups are organs and their parts, as in the full-size files.
- At this grain the thinnest vessels and ducts may be left out, and only every second rib is kept, so a gap shows between them.
