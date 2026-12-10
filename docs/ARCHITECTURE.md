# Architecture

A map of the code in `src/main/java/dev/fluidgore/`, for anyone changing it. For the rules the code follows, see
[CONTRIBUTING.md](../CONTRIBUTING.md). For what each feature looks like in game, see the [README](../README.md).

## The big picture

One jar holds a client half and a small common (server) half. The Cobble Tank is a separate mod with its own
project (`../CobbleTank`). It runs on its own, and plays the gore described here when Fluid Gore is installed.

- **Client** (`FluidGoreClient`): detects hits, decides what they look like, simulates blood, pieces and dying bodies,
  and draws all of it. It needs nothing from the server beyond what vanilla already sends.
- **Common** (`FluidGore`): runs only where the server has the mod. It keeps dead bodies, reports hits exactly,
  relays player actions on bodies and pieces, and counts rot. It registers no blocks, items or entities, and it
  never works out gore.

A hit flows through the client like this:

1. **Detect.** `trigger/DamageTracker` pairs vanilla's damage-event packet (who hit whom) with the victim's synced
   health drop. If the server has the mod, `net/HitReport` replaces the guess with the exact damage, weapon and ray.
2. **Seed.** `trigger/Fate.begin` reseeds every named random stream from the victim's UUID, its exact health after
   the hit and the attacker. Every client that sees the same hit rolls the same dice.
3. **Locate.** `wound/ModelHit` casts the blow against the victim's posed model cubes. `wound/Wounds` uses the
   player's own aim, captured at click time, or another player's synced view, or the server's ray.
4. **Apply.** Wounds deepen (`wound/WoundSet`), blood is emitted (`blood/BloodEmitter`), parts may come off
   (`dismember/Dismemberment`), sounds play (`wound/HitFeedback`), and the animal reacts or dies (`suffer/`).
5. **Draw.** `mixin/ModelFeatureRendererMixin` draws wounds, burns and rot inside the entity's own part transforms.
   `render/GoreRenderer` draws everything in the world: decals, puddles, droplets, loose parts and bodies the server
   has already removed.

`GoreSystems` owns all client state, runs it from the client tick, and clears it on a level change, on disconnect, or
when a feature is turned off.

## Configuration (`config/`)
- `GoreConfig`: one Gson JSON file (`config/fluidgore.json`), read live every tick. Every tunable lives here and is
  checked in `sanitize()`. `configVersion` migrates old files when a default changes.
- `GoreLevel`: Off to Full (the constant is `EXTREME`; Suffering uses the same steps and calls its top one Extreme).
  **A level decides how much is drawn, never what happens to a body.** Its factors are how many particles and scraps
  are drawn, how long pieces, blood and bodies stay, the deepest a wound is drawn (`woundDrawn`) and the deepest a
  living burn is drawn (`burnDrawn`; a body that burnt alive goes on from there, `drawnBurn(bare, handed)`). How deep a blow
  goes, what it reaches, whether a part comes off, how much blood leaves and how a body rots are the same at every
  level but Off; the tuned numbers behind them are constants beside the code that uses them (`Wounds.WOUND_RATE`,
  `BloodEmitter.RUN`, `Dismemberment.MAX_PARTS_PER_HIT`, `CorpseStrike.BLIND_CUT`). The `goreLevels` game test puts
  the same ewe through the same blows on Low and on Full and compares them. Dice whose count depends on what is drawn
  (drops in a spray) must not share a stream with dice that decide what happens: `BloodEmitter` keeps the second
  kind on its own `Fate` stream.
- `BloodColor` (colour and chunk block; ender blood is recognised by hue and glows), `BloodResolution` (how finely
  blood is drawn: 16, 32 or 64 pixels to a block, or smooth).

## Hits and dice (`trigger/`)
- `DamageTracker`: hit detection from health drops plus the damage event. With server reports it ignores both and
  holds each `Report` until the synced health reaches the reported value, then plays it. It also grades explosions:
  `ClientPacketListenerMixin` records each explosion's centre and radius, and the impact uses vanilla's own exposure
  formula (`SHRED_IMPACT`, `TEAR_IMPACT`).
- `Fate`: shared dice. `Fate.stream(name)` is the only allowed source of randomness for anything that changes what a
  hit looks like. `Fate.key()` names pieces made inside a hit's scope, so every client gives a piece the same key.
- `EntityFilter`: who bleeds, the blood colour, which items count as blades, and which bodies are rotten.
- `PressureVessel`: the experimental 2x2 TNT vessel and the shockwave effects (ear and lung injury) shared by every
  explosion. `BlastCloud`: the fireball or gas cloud of a blast, which sears, chills or moves what lies in it, standing blood
  included (`BloodFluidSim.blast`: a share of each cell's liquid is lifted and thrown as mist and droplets).
  `PressureVessel.dead` grades the bodies already lying dead by the same overpressure (shred, tear, throw through
  `Suffering.blasted`): a dead body has no health for `DamageTracker` to see drop.
- `SurfaceBursts`: a charge in the air over water. The spray torn off the surface where the wave strikes, the column
  thrown up from under a charge close to it, and the spray falling back. Particles only.
- `GasBubbles`: a charge under water (`DamageTracker.onExplosion` finds the `Underwater.Site`). Its gas bubble's pulses,
  rebounds, rise and venting through the surface (dome, plume, falling spray), played out from the charge and the water
  alone. Its flow is added to the water's current through `Buoyancy.disturb`, so pieces, ragdolls and blood clouds ride
  it. The blast's `Events` scope carries the site (`Events.water`); `Events.overpressure` and `Events.throwSpeed` pick
  the open-air or the underwater rules, and a scope under water has no fireball or cold cloud.

## Wounds (`wound/`)
- `ModelHit`: raycasts against the posed model cubes. It mirrors `LivingEntityRenderer` plus the mod's ragdoll offsets
  and returns the part, cube, face and point in part-local pixels. `ModelParts.pose(entity)` poses the shared model
  for one entity, using the model that entity was actually drawn with (recorded at submit time; babies and variants
  differ).
- `WoundSet`: one body's wounds in flat arrays (cap 32). Each wound is a spot on a cube face with a radius and a
  severity from 0 to 1 through four layers: bruise, gash (0.25), meat (0.5) and bone (0.75). It also holds the morph
  (round, slash, incised, sticking, cut face), the game time each wound was opened (a bruise darkens with it),
  fracture masks, plucked patches, and up to 24 `Run`s: stretches of blood on one cube face, in part space.
- `Sticking`: a blade or flint on the head of a `QuadrupedModel` goes to the throat instead, on the skull's
  underside at the end against the trunk, the first spot clear of every other cube.
- `Runs`: follows blood from a wound down the posed cubes (`ModelHit.boxes`), keeping to skin within about a pixel
  and dropping off where there is none; undersides shed it and upturned faces hold it. A wound that has ended up inside
  another cube (a cut throat with the head arched back into the chest) bleeds from the nearest clear skin of its own
  face. `Wounds` traces a wound a second after it opens or deepens (not mid-flinch) and once more when the body has
  lain for 30 ticks.
- `Wounds`: resolves blows, deepens the wound as far as the weapon goes, decides targeted cuts (a blade through a
  wound already at its deepest), heals with health, and clots after `woundClotSeconds`. Only aimed blows sever
  precisely; guessed spots keep random severing.
- `WoundRenderer`: draws a wound as a stack of layers from `wounds.png`, in the same part transforms as the model, so
  wounds follow the animation. It and `WoundAnatomy`'s floor draw a wound at `WoundAnatomy.drawn`: its own severity,
  or as deep as this screen's Gore Level draws. Everything else (the organ reached, bleeding, severing, the codec)
  reads the wound's own severity. Rotten flesh adds pus and maggot layers. `WoundCodec` serialises a body's wounds, their ages,
  runs and the organ each reached for sync (format 3 in `PieceCodec` and `Evidence`; formats 1 and 2 still read).
- `WoundAnatomy`: a wound as a window into the body. Where the body has an anatomy table (`WoundSet.beast`, bound from
  the entity by `WoundAnatomy.bind`), the stock fat, meat and bone layers of a round or cut wound are replaced by a
  floor drawn from the table: for every half-pixel cell of the wound's footprint, the tissue `Probe` finds at the
  wound's depth under that cell, in its own `anatomy.png` tile, shaded by depth and wetted with blood. The depth grows
  with severity to a third of the cube's thickness. The bruise round the wound and the split skin stay. A wound keeps
  the organ it has reached (`WoundSet.reached`); the first time a blow reaches one, `answer` plays what it lets out
  (cud from the rumen as `Giblets.leak`, gut, froth from a lung, a `Spurts` jet from the heart or a great vessel). A
  body with a pierced lung dies the chest death (`Suffering`), as a cut throat dies of bleeding.
- `Weapon` (blunt, flint, blade, chop, pick, pierce, bite, blast) and `Flesh` (meat, bone, dried, rotten, poultry,
  pork, beef, mutton, ender) pick the look and sound. `HitFeedback`: per-weapon, per-flesh hit sounds and directional
  blood.
- Fire: `Burns` (living char), `Cremation` + `CremationRenderer` (dead bodies burning, by `material/Carcass`), `BurntBone` (the
  one rule for bone colour in fire: the heat is the hottest the bone has been, 20 to 900 C, and its colour is the
  sheep sheet's for that temperature, under cover while flesh lies over it and in the air once bare), `BodyFlames`
  (vanilla flames moved onto a lying body). `BloodyWool`: blood on coats, per region (head, each leg, body) as a soak
  (its own wounds, lying in blood),
  a spatter per face (neighbours' blows and blasts, on the faces turned to them, in the model's space) and a wade (how
  high blood has climbed from a pool). A `Kind` says how a coat takes it: a fleece drinks from
  the pool and blood climbs it, feathers less, hide holds a film that water rinses off. `CoatRenderer` draws it on the
  body's model and on a fleece over it, measured from the body's own ground line. A piece cut off takes its region's
  blood with it (`BloodyWool.Piece` on `GorePart.coat`), drawn by `CoatRenderer.drawPiece`. Bodies lying against each other
  smear each other (`BloodyWool.contacts`, every 10 ticks, by `Suffering.footprint`).

## Blood (`blood/`)
- `BloodWorld`: the container for all blood state.
- `BloodEmitter`: turns a hit into droplets, redstone dust, chunks, spurts and crunch sounds. `BoneEmitter` does the
  same for bony mobs.
- `DropletSystem`: ballistic droplets. `DecalManager` + `Decal`: splats cut into pieces that follow stairs and slabs;
  a floor mark that a pool runs over is lost in it. Runs (`BloodTextures.RUN`) are decals that creep down a wall
  while they still carry blood, and hand what reaches the foot to the fluid. `MarkPixels` cuts a mark into the block's
  pixel grid at the chosen resolution from `MarkMasks` (generated by `tools/GenerateTextures.java` from blood.png's
  mark tiles), so marks and pools share one grid. `SurfaceProbe`: exact surface heights on what a block draws (its
  collision shape cut to its outline: a fence's collision box stands half a block above its rails), and the top face a
  mark lies on. Floor marks are cut to that face, and blood landing on one too narrow for a pool (a rail, a wall top)
  runs off its edge, or, where another arm joins on that side (a corner post), on along that arm. Giblets and ragdolls rest on the same shape. `Spurts`: arterial jets. `Footprints`. `Gush`:
  rate-limited blood sounds.
- `BloodFluidSim` + `BloodCell`: blood on the ground as a fluid of a fixed amount, in litres. A cell is one block of
  space cut into 8 by 8 sub-cells. Each sub-cell has a floor height, read from the shapes of the block and the one
  under it (so stairs, slabs, carpets and the inside of a cauldron are followed; a gap under a box lower than 0.3 of
  a block counts as sealed, a higher one lets blood run under it), and a depth of blood in millimetres (a millimetre
  over a whole block is a litre). A sub-cell passes blood to any neighbour whose head (floor plus depth)
  is lower. Down a step it pours; over a drop of more than a block it spills as droplets; a pit fills from the bottom
  and runs over its rim. A film thinner than the floor holds does not move, and blood thickens with age until it no
  longer runs. A cell lasts as long as Persistence says for a film, and up to 21 times as long the more blood stands
  in it (`BloodCell.keeps`). **Litres are conserved**: a sub-cell's `mm` (liquid) and `soak` (soaked in or dried on) only change
  when blood is added or taken away, or moves from one to the other. Only queued cells are stepped, at most
  `maxActiveCellsPerTick` a tick. Floors measured for blood to flow onto are kept apart from cells that hold blood, and
  forgotten when unused.
- `Surface` + `Surfaces`: what a floor does with blood (how thin a film stops spreading, how fast and how much it
  soaks in, how shiny and how slippery a wet film is, how uneven the floor lies). A block is sorted from its tags, the
  sound it makes underfoot, its friction and its name, so other mods' blocks are sorted too.
- `Buckets` + `Pours`: a bucket dipped in standing blood (`BloodFluidSim.take`) and tipped out again (a stream that
  feeds `BloodFluidSim.pour` over a second or so). Both go through `GoreSync.act` as `SCOOP` and `POUR`. What the
  bucket holds is on the stack when the server runs the mod (`server/BloodBuckets`); otherwise `Buckets` keeps a local
  reckoning.
- `WaterClouds`: blood that reaches water (a drop, a flooded pool, a rinsed tool) becomes a cloud that joins nearby
  clouds, sinks, drifts with the current and thins away. `GoreRenderer` draws each as a few soft puffs.
- `BloodAmount` + `BloodSupply`: how much blood each body holds in litres and how much has come out. Pool volume is
  tied to litres, so a body cannot bleed more than it has.
- `Pallor`: the share of blood a body has lost, scaled by how much bare skin the species shows. On the body's own model
  only (the one `ModelParts.drawn` recorded, not wool or armour): a tint takes the flush out
  (`ModelFeatureRendererMixin.fluidgore$char`) and vanilla's white overlay lifts it toward white (`fluidgore$pallid`).
- `Cleaning`: sponge and brush scrubbing (take up a share of each decal, of the liquid within reach and of what has
  dried on, drag the rest along the stroke), rinsing in water, cleaning a body away. `ToolSoak` reads a tool's stain
  from the item when the server runs the mod, and keeps a local one otherwise.
- `BrokenBlocks`: blocks that just lost their collision, so resting gore drops at once.

## Dismemberment and pieces (`dismember/`)
- `Dismemberment`: decides when a part comes off, spawns the piece, tracks each body's missing-part mask, and runs
  explosion shredding (`vaporize`) and tearing (`tear`).
- `GorePart` + `GorePartManager`: severed parts and organs as rigid bodies. Each is keyed by `GorePart.key`; that key is
  how every client finds the same piece. `PartInteraction`: punching, grabbing, throwing, kicking and stomping pieces.
  With a blade it calls `Butchery.cut`.
- `Giblets` + `Tissue`: small flesh, bone and organ scraps in flat arrays (cap `Giblets.CAPACITY`), drawn by
  `render/GibletRenderer` with `flesh.png`, the animal's own skin, or an organ's shape.
- `Butchery`: plucking, jointing, splitting a carcass (the trunk lifts off as a `GorePart`), cutting pieces in half
  along their longest side, a sheep's butcher's joints, and cutting organs along the line of sight.
- `Viscera`: puts a body's anatomy into the world. It places every organ by the body's real pose chain, then throws
  whole organs as `GorePart`s (`OrganModel`, at most 56 cubes) and everything else as shaped giblets.
  `Viscera.taken` reads what each part took from a blast (near side, and far side shielded by the body), and
  `Dismemberment.vaporize` and `tear` go by it part by part: a trunk whose far side held stays a torn carcass, a limb
  whose far side held is torn off whole (`tearOff`, thrown at `Blast`'s impulse over its weight), one that did not is
  blown into its own pieces (`Viscera.blowPart`). `Viscera.tearWall` merges the patches of body wall into pieces sized
  by `Fragmentation` (Grady's energy balance over measured tissue toughness) at the rate the wall is pulled apart there:
  each part's wall (trunk, each limb, the head) about its own middle, from the speeds the blast gives the patches before
  `Viscera.FASTEST` caps how fast a piece is thrown. A slab is named for the heaviest muscle in it.
  `Identify` names the piece you look at.
- `PieceCodec`: serialises a piece's whole model tree, identity and condition for sync and evidence. `ModelParts`
  clones and measures model parts. `BodyPart` maps parts to names. `Feathers`: loose feathers. `ArmorPieces`: armour
  on severed parts, and a sheep's undercoat and fleece in the sheep's colour.

## Anatomy (`anatomy/`)
- `Anatomy`: the inside of a body in the vanilla model's own pixels. A `Region` is a canonical cube with fat and muscle
  layers under the skin. `Piece`s are bones and organs, and `Kind` gives each one its tile in `anatomy.png` and how it
  cooks. There are human regions (head, torso, arm, leg) and beast regions (head, trunk, foreleg, hindleg) for sheep,
  pigs and cows. A grown beast's trunk cube is stood on end in the vanilla model, so its pieces are pre-turned.
- `Probe`: the one question wounds, fire and arrows ask of a table: what lies under a point on the surface, and how
  deep. `at` finds the piece holding a canonical point through a per-table grid index; `under` the piece at a depth
  below a face; `layers` every tissue inward in order; `underSkin` reads a column from outside the cube (where a
  sheep's real skin can lie, in the fleece) inward and asks what the first stretch under the skin holds.
- `SheepSheet` is **generated** from the sheep's data sheet, `sheets/sheep.sheet`: the live weight and the blood per
  kilogram that `physics/BodyMass` and `blood/BloodSupply` use for a sheep, and the water, protein, fat and ash of ten
  of its tissues (`material/Composition`) that `material/Material` builds its tissues from. The sheet itself holds the
  weight of every part of the animal and what its tissues are made of, with the reference for each number;
  `tools/Sheet.java` reads and checks it (sources, sums, a part for every named piece of the tables, a tissue's four
  coming to about 100 g; a number may be the arithmetic that works it out from the numbers read), and the sheep tool
  writes [sheets/sheep.md](sheets/sheep.md) from it, the parts' kilograms beside the litres they are drawn with.
- The sheep's trunk and head and the cow's trunk are **generated** tables, packed as data into
  `assets/fluidgore/anatomy/*.bin` and read by `AnatomyData` (each table only when first used); `SheepLegs` is
  generated Java (see `tools/`). A sheep's trunk table holds
  the whole ewe under her skin (skin, fat, named muscles, organs, bones) at one scale, framed in the fleece rather than
  the body cube: the vanilla fleece stands 1.75 px off the body cube on every side, and at 4.74 cm a pixel the ewe's
  45 cm of height fits that exactly, so she keeps her proportions and her back, belly, brisket and rump reach past the
  body cube into the wool (canonical pixels beyond the `Region`'s cube). Blasts throw all of it; drawing in place
  (`MeltRenderer.inside`) clips every piece to the body cube's faces, so a shorn sheep shows nothing floating. The skin,
  fat and muscles carry owners that tear them into patches and chunks in a blast (`Viscera.wall`: they fly as giblets,
  never as carried pieces), and the burning shell draws the skin and fat itself, reading the fat's presence under each
  cell from the table (`Probe.underSkin`, from the real skin inward), and clips the lean to below it. The sheep's head table is
  the head skin to skin in the vanilla head box at the head's own scale (about 2.2 cm a pixel across, against the
  trunk's 4.74; the muzzle squashed harder along than the braincase so the eyes and the jaw's hinge fall where the mod
  burns and swings them): the skull with its skin, the fat of the cheeks and throat, the muscles of chewing and the
  lean between them, and, outside the box round its back, the wool of the fleece's head (`Kind.WOOL`, which
  `Viscera` leaves out of a shorn sheep and `Probe.underSkin` passes over). The burning shell reads the head's table for
  fat and for muscle under each cell, so the skull is bared first where bone lies right under the skin. A lamb's table
  has no wool: the game paints a lamb's wool on its body cubes. `SheepLegs` is a
  sheep's own right fore and hind leg; other beasts still use the hand-made `beastLeg`. The generators share two
  files in `tools/`: `AnatomyKit` (shapes, tissues, the voxel grid, Blockbench export and previews) and `Quadruped`
  (the trunk frame and the axial skeleton, written once and sized by each species' `Body`). A species file adds its
  own organs, head and output tables. The sheep's tables are mixed: half
  pixels, with small organs (heart, great vessels, kidneys; brain, eyes, teeth) recut at quarter pixels inside the cells
  their half-pixel selves filled. `Anatomy.Detail` picks the even grains the `resolution` demo compares; only drawing
  uses them, and organ identity always comes from the mixed table. A sheep's trunk comes as a ewe's, a ram's, a ewe
  lamb's and a ram lamb's, and its head as a grown sheep's and a lamb's. `Anatomy.male(UUID)` picks the sex, so every
  client agrees, and `isBaby()` picks the lamb. Both are carried in `Melt` and used by `Viscera`. `Kind.section()` is
  the tile a blade's cut face shows on a loose organ (the liver, lung, heart, kidney, brain and bone have their own).
  A beast's severed head of one block carries a `HeadSection` (beast, sex, age, its cube). A blade splits it at the
  middle (`Butchery.halve`) into two halves whose `HeadSection.draw` lays the head's anatomy pieces that cross the
  midline over the raw cut face, each in its `section()` tile. `PieceCodec` saves it after the identity block.
  `Anatomy.objects` joins touching cubes of the same organ into one object. `Anatomy.shapes` gives each object an
  immutable shape. `MIDLINE_OWNERS` and `Piece.owner` decide which side a midline or disconnected lobe belongs to,
  by ownership rather than distance.
- `Melting`: burns on living people and beasts (depth from fire time and health lost, healing with health), handed to
  `Cremation` when the body dies, which keeps the depth it was handed (`handed`) for drawing. `MeltRenderer`: cuts every face into skin-texel cells with per-cell thresholds,
  seeded by UUID so every screen agrees, and draws the skin, the fat and muscle shells, the walls of holes, drips, and
  the fitted organs and bones inside. It draws in two passes, because a feature renderer can hold only one vertex
  builder at a time.

## Materials and events (`material/`, `event/`)
- `Material`: what a piece is made of (water, fuel, how it ignites and cooks, restitution, brittleness).
  `Composition`: a tissue's water, protein, fat and ash from an animal's sheet, and its density and thermal diffusivity
  worked out from them (Choi and Okos's models of each component). The tissues the sheep's sheet analyses (lean, fat,
  skin, liver, kidney, heart, spleen, brain) are built from theirs; bone and lung take only their water and fat.
  `Condition`: what has happened to one piece (moisture, temperature, cooked, charred, remaining fluid, burning).
  `Exposure` samples the surroundings (the flames of a fire 900 C, lava 1120 C, and the radiant heat of fires beside
  it, each fire sized by Heskestad's flame height from the game's flames), and `Thermal.step` is the single heat rule,
  in real seconds times Burning Speed: `Slab` carries the heat into the piece through six layers of its tissue
  (density, specific heat and conductivity from `Composition`, water boiled off at its latent heat), from the surface
  heat `Thermal.around` gives it (EN 1991-1-2 radiation and convection engulfed, free convection of a sphere in air or
  water). Cooking follows lamb's myoglobin from 48 C, charring starts at 237 C, fat runs from 41.2 C, a tissue catches
  at its own temperatures (`Material.ignites`, `catches`), and a burning piece burns in a 900 C flame while a fire or a
  flame feeds it, its fat going at lard's 4 mm a minute. The layers go with the piece in `Condition` (and in its sync).
  `Carcass` is a whole body in a fire, the same rule on the client (`Cremation`) and the server (`BurningBodies`, which
  keeps a kept body alight while it burns): the fleece burns away at the heat loose wool gave in the cone calorimeter
  and insulates what is left; `Slab` carries the heat through the hide and the fat under it (`Slab.solve` takes any
  stack of layers); the hide charred through splits, and the body then burns on its own fat at a measured carcass's
  rate until half of it is gone, and on to the bone at a fire's heat over what a wood fire spends on a kilogram of
  carcass while one goes on under it. `Exposure.kw` is the heat release of the fire a body lies in. The picture of a
  burning body follows its carcass: `Carcass.surface` (the hide's outside) and `fleeceBurnt` go into `Melt.seared` and
  `Melt.wool` for `MeltRenderer`, and into the `Burns` tint and `Cremation.Charred` for animals without an anatomy. A
  body handed over from `Melting` keeps a second carcass for its picture (`Cremation.Fire.shown`), started fresh when it
  dies, because its own carcass takes the hide as burnt through then.
  Everything except temperature and water is
  irreversible. A piece's condition is inherited when it is cut or severed, and synced with it.
- `Events`: source attribution. Every blast, jet or fire has a stable id derived from what it physically is, never from
  dice or the clock, plus a `Source` (charge, compressed gas, environment). Effects are recorded per channel (pressure,
  jet, fragment, collision, thermal) into a bounded trace. **Only a thermal source may sear a piece.**

## Animals, deaths and bodies (`suffer/`, `ragdoll/`, `physics/`)
- `Suffering`: per-animal fear and pain, herd panic, session memory of killing (`ecology`), predators' interest, flies,
  corpses, severed-head moans. `Personality`: voice, nerve and role, from species and UUID. `Bereavement`: mothers and
  their young. `ScreamManager` + `ScreamSound` + `Voice`: pitch-bent, layered vanilla sounds.
- `Corpse`: a dying or dead body the client keeps on screen. `Corpse.random` holds its per-body dice. **Use those, not
  a shared stream, for anything over time.** `Deaths` plans and plays death throes by cause, including chickens.
  `CorpseStrike`: blows on bodies. `SufferPose` + `BodyPose`: animation channels for the renderer. Use `SufferPose.CLOCK`,
  not `ageInTicks`, because removed entities stop ticking.
- `Ragdoll`: the coarse body every system reads (position, yaw, roll, on ground). With Ragdoll Physics on,
  `ragdoll/Rig` (XPBD, 8 substeps, joint limits, block contacts, friction, a small bounce on hard impacts, sleep)
  drives it through `Rigging`. `Weights` shares the body's kilograms out among the segments as the real animal's are
  (head, neck, each limb; the trunk has the rest), not by block volume; a sheep's head and legs from its sheet
  (`SheepSheet.kg`). Joints and contacts are solved four times a substep, so a heavy trunk does not pull away from
  light legs. Each tick
  `Rigging` hands a rig the segments of the rigged bodies near it (`Rig.Block`, oriented boxes), and its points are
  pushed out of them a little each substep, before the block contacts (blocks have the last word, so a body lying on a
  leg cannot press it into the ground), so bodies lie against each other; sleeping bodies skip this. `Skeleton`
  defines body plans and joints, `CubeSplit` splits cubes with the vanilla constructor (so Sodium draws them exactly),
  and `Poser` swaps split parts in for the draw only. `Bends` maps wounds and hits on a bent stretch. Gore data never
  moves: wounds, rot and char stay on the original part and cube.
  Block contacts test each segment's corners, edge middles and face middles, then every edge of the segment against the
  block box and every edge of the block box against the segment, so a fence or a step's edge cannot slip between the
  points. Each goes back out through the face it came in by (unless it came from inside the next block), else the
  shallowest face that opens onto the gathered space and not into another block. Friction is Coulomb's: a contact
  holds what it was pushed in by (on a wall, not counting the thin skin the solver leaves it clear by) and the share of
  the body's weight it bears (all of it on a floor, none on a wall), so walls alone never hold a body up. Joint limits
  are critically damped springs (XPBD compliance) as strong as the animal is heavy: stiff against a limb's own weight,
  they give under the body's, so a body caught across a gap folds and drops instead of standing its head and legs
  against both sides. A block's lower edge where it stands on another box (a fence post's foot, the foot of a riser) is
  an inside corner and is not tested. A segment a block beside it or over it has just pushed (a leg under a fence's
  lower rail, or against its side) takes a tenth of its share of each joint correction for a tick, so the trunk gives
  way to it instead of the hip pulling it back into the block, and a stiff leg so held is not driven straight against
  the block. A kept body's rig goes after the server's body through the world (`Rigging.follow`: a pull across the
  ground, over an edge and down) and is put there at once only when more than
  three blocks out of step. The game that leads a kept body's fall (`server/FallLeads`) does not: its rig moves on its
  own, slumps down a drop as one of its own bodies does (`Rigging.slide`), and `Rigging.lead` reports where it got to,
  unless the server moved the body elsewhere (a shove).
- `Suffering.footprint`: what a lying body covers of the ground, a capsule along its length. `Suffering.spread` eases
  bodies only this client has out of each other through the old ragdoll's velocity (a rig takes it up as a push);
  the server spreads its kept bodies itself (`KeptBodies.spread`). A rig's leg joints can be driven back to the
  model's standing pose (`Rig.stiffen`): a dead four-legged body on its side lies with its legs straight out.
- `physics/Blast` (common): pressure-vessel physics in plain numbers: expansion energy, TNT equivalent, overpressure
  by distance, thrust, choked flow and the injury thresholds. `physics/GasJet`: how far a gas jet reaches and how hard
  it pushes what it meets, plus the damage-type tags (`fluidgore:gas_jet`, `fluidgore:gas_embolism`) by which an
  add-on's jet damage is recognised.
- `physics/BodySlide` (common): pulls a body hanging over stairs or a ledge towards the drop, on the server for kept
  bodies and on the client for its own and for kept bodies whose fall it leads. `BodyMass`: weight, and so burn time.
- `dismember/PieceContacts` (client): loose pieces against each other, once a tick after `GorePartManager` and
  `Giblets` have moved them. Every piece is its drawn box turned to the world's axes; a grid of half-block cells finds
  the pairs (each once, in the cell where their overlap begins, over the height each passed through that tick). A
  piece that was above another as the tick began and came down onto it is set on top of it, all of the push its own;
  other overlaps are pushed apart along the shallowest axis by inverse weight, at most `MOST` a tick. The meeting speed
  is taken out with the softer piece's restitution (none below `SETTLE`), and friction (wet to dry by
  `Condition.moisture`) holds back sliding. A piece at rest is a floor (weight 0) unless met hard, and one that came to
  rest only this tick can still be moved; two at rest inside each other are eased apart (`shove`), the upper lifted,
  never the lower pushed down. What lies on a piece is flagged `onPiece` and rests there once still. In water or
  lava (`inLiquid`), a pair whose lower piece is not lying still on the bottom only parts sideways (`aside`): nothing
  rides on a piece afloat or sinking. Weight passes down the heap (`Giblets.carried`, `GorePart.carried`) and a scrap
  or a whole organ sags (`Giblets.sag`, drawn by `GibletRenderer`, kept in `Giblets.bottom`; `GorePart.sag`, drawn by
  `GoreRenderer`, its box lowered in `gather`) to what `material/Stiffness` gives its tissue under that stress. A
  piece's weight is `GorePart.kilograms` or `Giblets.kilograms`: what its animal's sheet gives it, else its box full
  of its tissue (`Material.boxKg`); under water it bears down with that less the water it displaces.
  `PieceContacts.deepest` is for the game test.
- Sheet weights: `tools/SheepAnatomyModels.java` writes `SheepSheet.cubeKg(table, name)`, the kilograms of one cubic
  unit of each named piece of the trunk, leg and head tables (its part's weight shared by drawn room), and
  `SheepSheet.DRAWN_KG`. `Anatomy.WEIGHED` names the tables a sheet weighs, `Anatomy.kg(table, object)` is an
  object's weight, `Viscera.Organ.kg` carries it out of the body (a young animal's times `BodyMass.YOUNG`), and it
  goes on to `GorePart.kg` (a severed limb's is `Viscera.kg(entity, part)`; a cut portion takes its share by volume;
  `PieceCodec` sends it) and to `Giblets`. An animal with a sheet gets a row in `WEIGHED`, nothing else.
- `physics/Buoyancy` (common): a body in water. How much of a span is under water, the current's pull, and the lift
  from how bloated it is (`RotClock.swell`, common, so the server can use it): below its weight fresh, above it
  bloated. Used by `Ragdoll.move`, by `Rig` per segment (with water drag, and a body asleep in water staying asleep
  while it floats or lies still on the bottom) and by `KeptBodies` for the server's own bodies. Pieces (`GorePartManager`,
  `Giblets`) use it too, sinking or floating by `Material.density` (lung and fat under 1, bone 1.5). In lava
  (`inLava`, `LAVA` twice water's density) everything moves at Stokes' settling speed (`settling`, lava's viscosity)
  towards the depth where it floats, and with the lava's flow (`lavaCurrent`, the game's own push): the same in
  `Ragdoll`, `Rig` (asleep while its lift balances, `inLava` kept out of the server-following rules like `inWater`),
  `KeptBodies` and the pieces. A rig instead takes the lava's lift at six points of each segment from the lava's own
  top there (`lavaSurface`), so a segment lying tilted is turned level and one over shallow lava lies on the bottom,
  with Stokes' drag on its motion and its turning (`lavaDrag`, `lavaTurnDrag`); it looks only when the blocks it
  gathers for its contacts hold lava (`Rig.lavaAround`).
- `physics/Air` (plain numbers): air drag on a flying piece by its size, weight and a tumbling fragment's drag
  coefficient, used by `GorePartManager` and `Giblets` in place of a fixed share kept each tick. A piece that comes to
  rest tips over onto a broad face (`GorePartManager.tipped`).
- `physics/Underwater` (common): a charge in water. Cole's shock wave, the surface cutoff, the gas bubble's radius and
  period, the lung-injury impulse, and the venting share. `Underwater.overpressure` gives the open-air overpressure that
  does the same, so the `Blast` bands (eardrums, lungs, torn, shredded) read it unchanged.
- `physics/solver/` (plain Java, no Minecraft types; **not used by the game yet**): one particle solver meant to take
  over the separate loops of `Giblets`, `DropletSystem`, `Feathers` and the loose pieces, each of which has its own
  gravity (0.045 to 0.08 blocks per tick per tick) and its own rules. `Particles` is XPBD in small steps in the ragdoll's
  units (blocks, seconds, gravity 32, 8 substeps): spheres with a `Material` (density, bounce, friction, air drag, a
  liquid's stick), blocks through `Terrain` (solid cells, liquid and its height), touching each other through a
  spatial hash with cells of two diameters (8 cells searched, not 27), mass scaling so a heap stacks, links with
  compliance and long-range tethers to a pinned particle (a gut still in the body hangs at its length), buoyancy and
  drag by the share under a liquid, no tunnelling (a centre that crosses into a block goes back to the face it
  crossed), sleep, blasts, and bit-for-bit determinism. `tools/SolverCheck.java` checks it with plain `javac`, no game.
  It moves over one system at a time, each with its game tests run.

## Rot (`rot/`)
- `Decay`: with Bodies Rot on, every dead body gets a `RotClock`, at every Gore Level (`Decay.active`); the rot's
  look, flies, maggots and pool are drawn on Full only (`Decay.shown`). **Decay-days are only ever added, never
  recomputed from age.** Each tick adds elapsed days times a degree-day rate where the body lies (biome temperature
  above 20 C, halved in water, zero when freezing) times Rot Speed, scaled by body size. Dry, hot places mummify
  instead, until the body reaches bloat; after that it bursts wherever it is.
- `Rot`: stages (bloat 1.5, active 4.5, advanced 10, dry 20 decay-days) and the render state: tint, swelling, rigor.
  `RotRenderer`: per-face patches seeded by UUID. Severed pieces rot the same way.
- With the mod on the server, `server/KeptBodies` keeps the authoritative count, which is saved with the body and sent
  as `net/BodyRot`. Without the server, each client counts from the body's death time.

## The player (`player/`)
`PlayerInjuries`: the local player's own hurt (screen splats, hit flash, heartbeat, stagger, deafness). `Slick`: the
local player's footing on wet blood (`LivingEntityFrictionMixin` asks it for the floor's friction).
`HurtScreen`: the HUD layer. `Tinnitus`: ringing ears. `Injury` + `InjuryPose`: limp, hanging arm and held belly on any
humanoid. `GameRendererMixin` adds stagger and the limp hitch to the camera.

## Networking and the server half (`net/`, `server/`)
- `GoreAction` (STRIKE, PLUCK, CUT, CLEAN, SCRUB, IGNITE, WASH, VAPORIZED, SCOOP, POUR): a player's action on a body
  or on blood, sent as what
  they did (eye, look, weapon, damage). `GoreSync.act` performs it locally and sends it. `perform` reseeds `Fate` from
  the action and the body's UUID, so every client gets the same result.
- `PieceSync` + `PieceState`: the client of the player who moved a piece streams its pose until it settles.
  `Evidence` + `EvidenceRecord` + `server/EvidenceStore`: what was done to a body or piece, uploaded by the actor and
  sent to players who arrive later. It is restored only where the client saw nothing itself.
- `HitReport`: the server's account of each landed hit (`server/HitReports`, from `LivingEntityHurtMixin`).
- `server/KeptBodies`: holds dead bodies (from `LivingEntityDeathMixin`), up to Most Kept Bodies per dimension. It
  refuses interactions with them, relays actions to players within 96 blocks, shoves, spreads and unsticks bodies, and
  counts rot. `NaturalSpawnerMixin` leaves kept bodies out of the mob cap.
- `server/FallLeads`: who leads each kept body's fall. The nearest player with the mod is sent `net/BodyLead`; once
  their game reports (`net/BodyFall`, via `net/FallSync`), the server moves its body to each report (only its leader,
  only a kept body, a few blocks at a time, put beside walls its box would cut into by up to a quarter block, lifted out
  of the blocks under it and stood on top of any it only grazes, since vanilla movement lets a box that starts inside a
  block fall through it) and stops sliding, spreading
  and knocking it itself. Until then, and with nobody near, it moves the body as before.
- `server/BloodyTools`: stains on cleaning tools. `server/BloodBuckets`: the blood a bucket holds, written on the
  stack (it stays the game's own bucket). `server/BurningBodies`: vanilla fire from burning bodies.
- `server/ClearCommand`: `/fluidgore clear` (operators and command blocks) removes the kept bodies and the records of
  pieces in a box and sends the box (`GoreClear`); each client takes away what it shows there (`GoreSystems.removeIn`).
- **Every packet is hostile.** Check `finite()`, distance, ownership and kept status, and rate-limit with
  `server/Throttle` (per-player token buckets for actions, poses and evidence bytes). Manual CLEAN needs a cleaning
  tool in the server's copy of the main hand at ordinary reach. VAPORIZED is the separate automatic report and never
  stains a tool.

## Pressure-vessel bursts (`fragment/`, `net/VesselBursts`)
- `fragment/`: `FragmentTrace` traces at most 256 seeded debris paths against body boxes and solid blocks on the server.
  The client projects contacts onto the drawn anatomy (`FragmentEffects`) and draws chips (`render/FragmentRenderer`).
  See [FRAGMENT_CONTACTS.md](FRAGMENT_CONTACTS.md).
- `net/VesselBurstPayload` is a burst reported by the server (wave, fragment paths); `net/VesselBursts` plays it
  through `trigger/PressureVessel`, so a burst looks the same whatever made it. Add-ons can listen before the gore.

## The Cobble Tank (`../CobbleTank`, mod id `cobbletank`)
- Its own project, documented there. With Fluid Gore installed it sends `net/VesselBurstPayload` from the server,
  listens through `VesselBursts.listen` to clear its block before the gore, adds its section with
  `GoreSettingsScreen.addSection` and its demos with `Demos.add`, and tags its jet damage `fluidgore:gas_jet` and
  `fluidgore:gas_embolism`.
- Fluid Gore never refers to its classes. The build compiles its sources from `../CobbleTank` (the `tank` source set)
  only so the dev client and the game test can play it.

## Rendering and mixins (`render/`, `mixin/`)
- `GoreRenderer` collects world geometry through `LevelRenderEvents.COLLECT_SUBMITS`. `GibletRenderer`,
  `FeatherRenderer` and `FragmentRenderer` draw their particles.
- `FluidRenderer` draws the blood on the ground. Each cell's mesh is built once from its sub-cells and the ring of its
  neighbours' round them, and rebuilt only when `BloodCell.version` or a neighbour's changes. The outline between wet
  and dry sub-cells is cut into pixels on the block-texture grid (16, 32 or 64 to a block) or as a clean line
  (marching squares) for Smooth. Colour, the sky's mirror image and the highlights are worked out per vertex each
  frame from the vanilla entity pipeline's vertex colours, so shader packs see ordinary geometry. `ShaderPacks` asks
  Iris by name whether a pack is on; the sun's glint is left to the pack then.
- Mixins (`fluidgore.mixins.json`; common: death, hurt, spawner; the rest client):
  - `ModelFeatureRendererMixin`: around `renderToBuffer`, it hides severed parts, poses limbs, and draws wounds, burns,
    melt and rot.
  - `LivingEntityRendererMixin`: copies gore state into render states, corpse overrides, whole-body motion.
  - `LivingEntityMixin`: the damage-event hook and the held-back death "poof".
  - `LivingEntityFrictionMixin`: the floor's friction for the local player on wet blood.
  - `MinecraftMixin`: routes attack and use clicks to pieces and bodies.
  - `ClientPacketListenerMixin`: explosion centre and radius.
  - `ClientLevelMixin`: blocks losing collision.
  - `SoundEngineMixin`: blast deafness.
  - `GameRendererMixin`: camera stagger and limp.
  - Accessors and invokers for model parts, sounds and screens.

## UI and demos (`ui/`, `demo/`)
- `GoreSettingsScreen` is built from vanilla `OptionInstance`s. Add-ons add sections with `addSection`. `OptionsScreenButton` puts "Fluid Gore..." on the
  Options screen, and `ModMenuIntegration` adds the Mod Menu button. `GoreCommand`: `/gore demo`.
  `SortButtons` + `InventorySorter`: sorting with ordinary inventory clicks.
- `Demos.all()` lists the in-game demos: Fluid Gore's own, then those add-ons registered with `Demos.add`. A `Script` is a series of steps (vanilla commands sent as the player, client
  actions, narration, pauses), placed with `Stage`. `DemoPlayer` runs them and can fake the held item for the gore.

## Assets
- `textures/misc/blood.png`: an 8x8 atlas of 64 px tiles, tinted by vertex colour. Tiles 0-9 are smooth splats and
  10-15 pixel-art ones. From tile 16 are the fluid's own tiles (surface, stain, cracks, pouring ribbon, highlights),
  which cover their whole tile and repeat once a block: one set at 64 pixels to a block from tile 16, at 32 from tile
  24 and at 16 from tile 32 (`BloodTextures.fine`).
- `textures/item/bucket_blood_*.png` and `assets/minecraft/items/bucket.json`: the blood shown in a bucket that holds
  some, by how full it is, tinted by its colour.
- `wounds.png`: 8x21 tiles of 16 px, eight variants per row (round layers, slash layers, pus, maggots, plucked skin,
  crushed bone, stove-in ribs, cut-meat grain, marbling, fat rim, blood smear, runs of blood, eight nested levels of
  blood soaked into a coat, blood wicked up a coat to a ragged line). The row count is
  `WoundRenderer.TILE_V`, shared by the rot and cremation renderers.
- `anatomy.png`: 8x8 tiles of 16 px in full colour, in `Anatomy.Kind` order. Tiles 61-63 are free.
- All of them come from `tools/GenerateTextures.java` with fixed seeds. `tools/texture-manifest.txt` records them so
  `VerifyTextures` can show nothing changed by accident.
- `art/` holds Blockbench models of the sheep and cow anatomy written by the anatomy tools, for reviewing the art.

## Tests
`src/gametest/java/dev/fluidgore/test/FluidGoreClientTest.java` is a Fabric client game test. It plays through the mod
in singleplayer and then against a dedicated server: kills, wounds, severing, deaths, kept bodies, rot, fire,
explosions, the Cobble Tank, the settings screens and every demo. It loads both mods. Each feature has a named test that can be run
on its own (see CONTRIBUTING.md).

`Lens` wraps the test's context so that every screenshot is followed by the facts of that frame, read from the client
state (`GoreSystems`, `BloodSupply`, the wound sets, the corpses and pieces) and placed on the screen with
`GameRenderer.projectPointToScreen`. It only reads, and a frame whose facts fail is logged, not failed.
`tools/Lens.java` turns the pictures and facts into marked pictures, crops, contact sheets and run-to-run differences.
`Live` (only with `-Plive`) runs no tests: it opens a world and answers commands from `tools/Live.java` over a local
socket, one per connection, using the same context, so its screenshots get facts too.
`tools/SolverCheck.java` checks the particle solver (`physics/solver/`) with no game: free fall, landing and sleeping,
no tunnelling at the fastest speed, bounce by material, a heap of 400 settling, floating and sinking in water and
lava, a pinned gut holding its length, a blast and the heap settling again, determinism, and the time a tick takes
for 5000 particles. Build and run it with plain `javac` and `java` (see the tool's header).

`tools/Gate.java` runs the full suite again and again for the jar gate. It knows a run reached the end from the line
`[FluidGoreTest] dedicated server passed`, which the test prints after the dedicated server's part.
