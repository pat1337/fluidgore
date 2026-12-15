# The sheep: what is missing, and how deep the breakdown goes (2026-12-01)

The question: *are any biological parts missing from the sheep, and is this all the breakdown the sheep can take
before other mobs are built the same way?*

Short answer: **the numbers are as deep as the references go; the body is not.** Twelve parts a sheep has are in no
table at all, a dozen more are drawn but carry a parent's name, and five are built in the model yet cut off by the
head box before they reach the game.

Checked against `sheets/sheep.sheet`, `docs/sheets/sheep.md`, `tools/SheepAnatomyModels.java` and the generated
`anatomy/Sheep*.java`. Each claim names where it can be seen.

## 1. In the sheet (the numbers)

- 94 rows in `[parts]`, 91 of them weighed, closing at **49.000 kg**. 37 parts are a share of the live weight, the rest
  are shares of a parent (nine muscle groups, the named muscles, the bones, the organs).
- 122 rows in `[objects]`, 67 parts with pieces. **36.127 kg and 142 L** of the animal are drawn (`SheepSheet.DRAWN_KG`).
- What is left is honest: `unitemised` **2.058 kg (4.2 %)** for the tail, bladder and urine, reproductive tract,
  diaphragm, thymus, adrenals, great vessels, cord and what the tables do not name; `fleece` and `space` outside the
  live weight; the ram outside until his own organs are weighed.
- 10 tissue analyses (`[tissues]`): lean, separable fat, liver, kidneys, heart, lungs, brain, spleen, skin, bone.
  Five materials still carry round hand-set numbers instead of an analysis: organ, gut, cud, keratin, wool
  (`material/Material.java`).

So on weights the answer is yes, this is the bottom of *these* sources. The ewe tables of Butterfield 1988 have no
finer row for most of what is left; the head is one 1.717 kg row, the udder one 0.37 kg fat row, the carpus is not
weighed at all (the sheet says so at `bone_radius_ulna`), and the blood the body holds (2.89 L) is only partly the
1.676 kg `blood_let` — the rest is inside the organs and muscle and is counted there.

## 2. Drawn, but not its own piece (8 sub-organs and the head's 16 names)

The model sculpts these as separate shapes and then names them after their parent, so they exist as flesh but can
never be picked up or identified alone:

| drawn as | named |
|---|---|
| gallbladder, portal vein, caudal vena cava in the liver | `liver` |
| rectum with its pellets | `large_intestine` |
| tracheal and principal bronchi | `lung` |
| pulmonary trunk, both pulmonary arteries, cranial/caudal venae cavae, brachiocephalic trunk | `heart` / `aorta` |
| coronary fat | `heart` |
| scapular cartilage | `shoulder_blade` |
| 16 head names (cheekbone, cranium, eye socket, jawbone, molars, tongue, masseter, temporalis, salivary gland, skin, fat, …) | `head/*` |

They are weight-true (each takes its parent's kg a litre), but the breakdown stops at the parent. Naming them is free:
no new number is needed, they keep the parent's weight.

## 3. In the model, cut off before the game (4 pieces, and the muzzle)

`headGrid` clips the head to `CLIP_LO[2] = HEAD_WOOL_FRONT - HEAD_WOOL_PX = -6.6` px
(`tools/SheepAnatomyModels.java:835`), where the box itself starts at `BEAST_HEAD` z = -8 (`Anatomy.java:266`). The
head's own pixels run -8 (nose) to 0, so **1.4 px of the face, about 7 cm (the cut is at about -93 cm), is dropped**:

- the lower incisors (model z -95.5 to -96.9 cm, i.e. px -7.1 to -7.4),
- the dental pad and the front of the hard palate,
- the incisive bone and the front of the maxilla and nasal bones,
- the nose pad and nostrils.

The generated `SheepHead.java` has cheek teeth but no `incisors` and no `dental_pad` — while its own javadoc, the
tool's `HEAD_HERO` (`:807`), `headLine`'s jaw set (`:924`) and the CHANGELOG all say the lower incisors bite on a
dental pad. The lamb's milk incisors are gone the same way. Likely fix: clip at `HEAD_LO[2] - HEAD_WOOL_PX` like x and
y already do, regenerate, and look at the muzzle in the dev client.

## 4. Not in the model at all (12 parts a sheep has)

| part | why it matters |
|---|---|
| ear (pinna, canal, middle/inner ear) | the only match for "ear" in the tool is the heart's ear-shaped auricle |
| horn / horn bud | the material `b.horn` exists for hooves; the ewe's scurs and the ram's horns are absent |
| eyelids, third eyelid, lacrimal gland | only a bare `eye` ball; no lids to blink or cut |
| nostrils, muzzle, lips, philtrum | the face is a bare outline; the nose pad is in the model but clipped (above) |
| hyoid apparatus | named in `sheep-checklist.md` as G, absent here |
| pituitary, pineal | checklist head (N): pituitary; brain is three parts only |
| parathyroid glands | checklist (N); thyroid is there |
| lymph nodes and lymphatics | checklist G at 4x "(thyroid and lymph nodes)"; no lymph anywhere |
| peripheral nerves | spinal cord only; no sciatic, brachial plexus or optic nerve |
| mammary gland | the udder is drawn as GLAND tissue but its 0.37 kg is a **fat depot** (`fat_udder`, "a dry ewe as a depot of fat"); the gland and the milk have no weight |
| anus | the rectum stops inside the large intestine; no anus, no pellets leaving |

Also absent, by design rather than by oversight: the wool's weight (fleece outside the live weight, no reference
weighed it), the eye's internals, pleura/pericardium/peritoneum, bone marrow as its own tissue (counted in bone), and
the carpus as a bone of its own (folded into radius and ulna).

## What could be done next, in order of cost

1. **Free: name what we already draw.** Give the gallbladder, rectum, bronchi, pulmonary trunk and venae cavae their
   own pieces, each keeping its parent's kg a litre. No new sources, no new numbers, and Identify Remains gets richer.
2. **Cheap: the muzzle.** Raise the head's front clip one term (see §3), regenerate, and check the incisors, pad and
   nose pad in a `sheepblast` demo. Fix the head javadoc either way.
3. **Free-ish: split the udder** from `fat_udder` into gland and fat (the ewe's table only gives the fat; the gland
   would need a source, or a stated share).
4. **Needs sources: the head** (one 1.717 kg row today; a butchered-head dissection would break it into skull, jaw,
   tongue, glands, skin and fat), **the carpus** (~1 % of bone), **the blood held in the carcass** (2.89 L against
   1.676 kg let), **the fleece** (no weight at all), and tissue analyses for the gut wall, udder, cartilage/tendon,
   wool/horn, blood and milk — the five hand-set materials in `Material.java`.
