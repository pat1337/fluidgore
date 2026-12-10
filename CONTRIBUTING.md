# Contributing to Fluid Gore

This file covers how to build and test the mod and the rules the code follows. For a map of the code, see
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Setup
- **JDK 25.** Older JDKs will not build it. Gradle 9.7 (wrapper included), Fabric Loom 1.18, Fabric Loader 0.19.5,
  Fabric API 0.162.0+26.3. Mod Menu 21.0.0 is a compile-only, optional dependency.
- Any IDE that imports Gradle works. In IntelliJ, set both the project SDK and the Gradle JVM to JDK 25.

## Commands
```
./gradlew build                 # build/libs/fluidgore-<version>.jar
./gradlew runClient             # development client, with the Cobble Tank (compiled from ../CobbleTank)
./gradlew installMod            # build, then copy the jar into the game's mods folder (-PmodsDir=<dir>; by default
                                # the vanilla launcher's, %APPDATA%\.minecraft\mods or ~/.minecraft/mods), deleting
                                # older fluidgore-*.jar there (two copies crash the game)
./gradlew runClientGameTest     # the automated in-game test (singleplayer, then a dedicated server)
java tools/Gate.java            # the jar gate: the full suite ten times on the commit checked out (see below)
```

The Cobble Tank is its own project, `../CobbleTank` (build and install it there). Fluid Gore's dev client, showcase
runs and game test compile its sources from that folder (`-PcobbleTankDir=<dir>` to point elsewhere), so it must be
checked out beside this one.

Game test options:

| Option | Effect |
|---|---|
| `-PonlyTests=a,b` | Run only the named tests, e.g. `-PonlyTests=keptBodies,stairs`. |
| `-PonlyDemos=a,b` | With `-PonlyTests=demos`: play only these demos. |
| `-Pdedicated` | Run the picked tests against a dedicated server instead of singleplayer. |
| `-PragdollOn` | Run the picked tests with Ragdoll Physics on. |
| `-PextraMods=<dir>` | Load the jars in `<dir>` too, for compatibility checks (add `--no-configuration-cache`). |
| `-Pshaders=<zip>` | With Iris in `-PextraMods`: switch that shader pack on in `bugLook` (close-ups of reported glitches). |
| `-PshotScale=<n>` | Draw every screenshot at n times the window's size (854x480): more detail, the same framing. |
| `-PhideHud` | Leave the hotbar, hearts and hand out of every screenshot taken in the world. |
| `-PserverPort=<n>` | Put the test's dedicated server on port n instead of 25599, so that runs in two worktrees at once do not clash. |

A run passes when Gradle exits with 0, the log shows `[FluidGoreTest]` lines and there is no `AssertionError`.
Screenshots go to `build/run/clientGameTest/screenshots/`. Look at them after any visual change. The full suite is
long, so while you work on one feature, run just that feature's tests. Before a jar is released or installed in a
game, run the full suite ten times: every run must pass every test (see "Docs and releases").

Every screenshot gets a JSON file of the same name beside it: the camera, each body and loose piece in the picture
(where it is on the screen, whether a block hides it, the blood it holds and has lost, its wounds and what they reach,
pallor, burns, missing parts) and the blood in the world in litres, on the ground and in view. `tools/Lens.java` reads
them back:
```
java tools/Lens.java look build/run/clientGameTest/screenshots stuck_pig   # lens/<picture>/: marked.png (each subject
                                                                         # boxed and numbered, the facts under it), a
                                                                         # full-size crop of each subject, facts.txt
java tools/Lens.java sheet lens/orbit.png build/run/clientGameTest/screenshots orbit   # tile pictures into one
java tools/Lens.java diff <saved screenshots> build/run/clientGameTest/screenshots     # what changed since a run
```
A run wipes the screenshots folder, so copy it first to compare against it with `diff`, which lists each picture by
how much of it changed, writes before, after and where it changed side by side, and prints the facts that changed.
Every hit's dice are seeded from the animal's UUID, so two runs of the same code draw the same blood only when the
animals have the same UUIDs: summon them with a fixed one (`UUID:[I;a,b,c,d]`) in a test you compare across runs.
In a test, `Lens.orbit` photographs a spot from four sides and `Lens.frames` takes a filmstrip; `-PonlyTests=lens`
checks the facts against a picture.

A live session keeps the test's world open, frozen between commands, to look at a change while it is being made:
```
./gradlew runClientGameTest -Plive          # leave it running (another terminal, or in the background)
java tools/Live.java wait                   # until it answers (the world takes a while to open)
java tools/Live.java help                   # cmd, client, tick, tp, look, where, shot, facts, orbit, frames, hit,
                                            # set scale|hud, config, clear, quit
java tools/Live.java cmd summon minecraft:sheep ~ ~ ~4    # a server command as the player, and what it said
java tools/Live.java shot                   # a screenshot with its facts, marked and cropped by tools/Lens.java
java tools/Live.java swap                   # compile the sources changed since the session began, swap them in
java tools/Live.java quit                   # end it (the game test then passes)
```
Run the tool from the project folder. Commands go over a socket on this machine only, with a random token the
session writes to `build/run/clientGameTest/live.json`. Time stands still between commands: `tick 20` lets a second
pass. `config pallor false` changes a setting for the session only. `swap` replaces the code of loaded classes in the
running game through a debugger port on this machine (5006; `-PdebugPort=<port>` if that is taken). The JVM only
takes new method bodies: a new or changed field, method or lambda, and any mixin, needs `quit` and a new session, and
`swap` names each one.

Generators (plain single-file Java programs, run with the JDK):
```
java tools/GenerateTextures.java src/main/resources/assets/fluidgore              # every PNG
java tools/VerifyTextures.java check src/main/resources/assets/fluidgore tools/texture-manifest.txt
java tools/SheepAnatomyModels.java art/sheep_anatomy                               # sheep art + sheep_trunk.bin, sheep_head.bin, SheepLegs,
                                                                                   # SheepSheet and docs/sheets/sheep.md, from sheets/sheep.sheet
java tools/Sheet.java sheets/sheep.sheet                                           # check the sheep's data sheet alone
java tools/CowAnatomyModels.java art/cow_anatomy                                   # cow art and piece tables, then:
powershell -File tools/ExportCowAnatomy.ps1                                        # cow_trunk.bin from them
```
The anatomy tools write Blockbench models to `art/` (open them in Blockbench to review the art) and the generated
Java tables the mod uses. Both anatomy tools pull in `tools/AnatomyKit.java` and `tools/Quadruped.java` (the
shared modelling kit and four-legged body plan); a new species extends `Quadruped` and gives its own `Body`. After a
change to the shared files, re-run both and check that `git status` shows only the changes you meant.

The sheep's data sheet is `sheets/sheep.sheet`: its live weight, its blood, the weight of every part of it, what its
tissues are made of and the colour its bone takes heated, each with the reference the number was read from and where it stands there. A number may be
written as the arithmetic that works it out from the numbers read (a mean, a share), so each number read stands in the
sheet as it was read. The sheep tool stops with an error if a number has no source, if the parts do not add up to the
live weight, if a named piece of the anatomy tables belongs to no part, or if a tissue's water, protein, fat and ash do
not come to about 100 g. A number goes into the sheet only when it has been read in its source; a value remembered or
estimated does not. [docs/sheets/sheep.md](docs/sheets/sheep.md) is the sheet as a page, with the litres each part is
drawn with beside the kilograms it weighs.

## What the mod is for
Fluid Gore shows farm animals the way they are: the work of a farm and a butcher's yard (slaughter, jointing, the
organs of a ewe, a ram and a lamb, blood and how it pools) inside the vanilla world. Its subjects are agriculture,
husbandry and livestock biology. It aims to be true to the animal the way a good flight simulator is true to flight,
inside the game's own blocks and pixels.

### The primitive: one measured animal
Each species is one data sheet: what it weighs, how much blood it holds, what lies under each patch of skin and how
deep, with a source for every number. Everything a player sees is read from that sheet, and everything that leaves
the body is taken off it. Four laws follow.

1. **Read, never drawn.** A wound shows what the sheet says lies there at that depth. A severed part is that part of
   the sheet. A pool is the litres that left. What cannot be read from the sheet is not shown.
2. **It adds up.** Litres and kilograms. Blood on the floor, in the ground, in a bucket and lost to the air sums to
   what left the animal. The pieces of a body sum to its weight.
3. **Sourced and bounded.** Every number names its reference, from veterinary and meat-science texts. Every
   compromise the block grid or game time forces (a hide drawn half a pixel thick, a death compressed to five seconds,
   a lamb's skull drawn with the adult shape) goes in the README's known limitations, with its size. It is not hidden.
4. **Observed, not told.** Nothing in the world is captioned or scored. A body is read by looking at it; Identify
   Remains is the opt-in way to name a piece. Behaviour is described as what an observer sees (a call, flight, where
   the head turns), not as what the animal feels.

**The test for a feature:** which line of the sheet does it read, what does it conserve, and where is its source? A
feature with no answer is an extra that is off by default, or it belongs in an add-on (rule 1 below).

**The sheep first.** The laws are made true on the sheep before any other animal: one sheet, every number sourced,
the sums checked by the game test. The other farm animals follow by the same route, then the game's mobs. The aim is
that another mod can bring its own animal and use the engine (the blood, the question of what lies under a point,
the pieces) exactly as the sheep does.

**Not there yet.** Shorten this list as it comes true.
- The sheep has its sheet (`sheets/sheep.sheet`), and its weight and blood are read from it. No other animal has
  one: theirs are still rows of `physics/BodyMass` and `blood/BloodSupply`, and `ragdoll/Weights` shares their
  weight out by hand. A sheep's head and legs weigh what its sheet says; its neck's share is set by hand. Add no new
  place that tests for a species by name; put a number or a table beside the others of its kind.
- The sheet's animal is the ewe. The ram and the lamb have no weights of their own (a lamb is 15% of the ewe), and
  a third of the ewe's muscle and what the reference leaves unlisted are weighed together, not piece by piece.
- Only a sheep's wounds are read from its anatomy. Other animals show a stock picture of fat, meat and bone, and so
  does a sheep's wound on a Gore Level below Full, which draws it shallower than it is.
- The Gore Level only decides how much is drawn (the `goreLevels` game test holds it to that). What a blow does is the
  same at every level, but it is still tuned, not measured: how fast blows deepen a wound, and when a part comes off.
- Blood is drawn from each body's real volume and is conserved on the ground. A sheep's loose pieces weigh their
  share of its sheet (`SheepSheet.cubeKg`, `Anatomy.kg`), and a whole ewe's add up to the parts the anatomy draws
  (`SheepSheet.DRAWN_KG`, 36.1 of her 49.0 kg; the `pieceHeap` game test holds them to it): the rest is in no piece.
  Every other animal's piece, and a scrap of plain tissue, weighs what its drawn box would full of its tissue, and
  those do not add up to the body. The sheep's tables are drawn bigger than they weigh, and `docs/sheets/sheep.md`
  gives the size of the difference part by part.
- The sheep's weight, its blood volume, what ten of its tissues are made of and the colour of its bone heated name
  their source, and so do the temperatures of the heat rule and the heat reaching and going through a loose piece.
  Every other animal's tissues are the sheep's. Set by hand still: how most tissues catch fire (all but fat and wool),
  the colour of cooked meat, how pieces bounce, how fast a piece sags and how far at most, how fast pieces part in
  water and lava, how fast fat renders, water soaks back in and loose blood sets, how dry a surface must be to catch,
  the density of bone and lung, and all of a gut, cud, horn, gland and eye. How a body's own fire goes with its size,
  and how fast a fleece burns away, are not measured.

### What also holds
- **Shown, not scored.** The core changes how things look and sound, never how the game plays (rule 2 below).
  Gameplay realism (injuries that slow an animal, bleeding that drains health, husbandry effects) belongs in a separate
  opt-in add-on with its own mod id, the way the Cobble Tank is.
- **Say only what is drawn.** Docs, changelog entries and demo text describe what a player can see in the game today,
  checked against a screenshot. Leave out anything that is planned or only true in the art files.
- **Small servers, modest machines.** It is built for a few players together (2 to 10) on a GTX 1050 Ti class
  machine with 16 GB of RAM, and it needs no shader pack.

## Project rules

1. **Client first.** Everything visual must work on a vanilla server, and when the server lacks the mod. Use vanilla
   sound events and particle types only, and do not register blocks, items, entities, particles or sounds. The
   one deliberate exception is the server half (`server/`, `net/`), which keeps bodies, reports hits and relays player
   actions. Anything that needs registered content is an add-on with its own mod id and jar, like the Cobble Tank
   (its own project, `../CobbleTank`, mod id `cobbletank`). An add-on may use Fluid Gore's public hooks
   (`net/VesselBurstPayload`, `net/VesselBursts`, `Demos.add`, `GoreSettingsScreen.addSection`, damage-type tags such
   as `fluidgore:gas_jet`), and should run without Fluid Gore, as the Cobble Tank does. Fluid Gore never refers to an
   add-on's classes.

   Every client feature must still work when `GoreSync.serverKeepsBodies()` and `GoreSync.serverReportsHits()` are
   false.
2. **Visual by default.** Never change health, damage, drops, loot, AI or game rules. The exceptions are listed in the
   README under "Run": kept bodies, stained cleaning tools and fire from burning bodies, and the
   Cobble Tank's own damage. A new exception has to be a deliberate decision, added to that list.
3. **The server half stays small.** The server says only what it knows (damage, weapon, ray, seed, what a player did)
   and never works out gore. Its work must be cheap and capped. Treat every packet as hostile: check that numbers are
   finite, check distances and ownership, and rate-limit per player (`server/Throttle`).
4. **Every screen must agree.**
   - Any random choice that changes what a hit looks like must use a `Fate.stream(name)`, never
     `RandomSource.create()`.
   - What a body does over time uses `Corpse.random`, because per-tick draws differ between clients.
   - A new way of acting on a body goes through `GoreSync.act`, and a piece is always found by its `GorePart.key`.
5. **26.3 is not 1.21.** Names are Mojang's unobfuscated ones, and many APIs changed: render states,
   `SubmitNodeCollector`, `LevelRenderEvents`, `GuiGraphicsExtractor`, `Identifier`. Check the real source before
   guessing (see below).
6. **Every tunable lives in `config/GoreConfig.java`** (an add-on's in its own config, such as `TankConfig`) and is
   sanitised in `sanitize()`. A user-facing setting also goes in the settings screen, with an `en_us.json` name and a
   `.tooltip` key.
7. **No TODOs or stubs in delivered code.** Build and run the relevant game tests before calling something done.
8. **Anything you can see gets a demo.** Add a demo to `Demos.OWN` (newest first, tagged with its version); an add-on
   registers its own with `Demos.add`. Base it on the feature's game-test scene, placed with `Stage` relative to the
   player. Use only tag-scoped commands:
   never `kill @e` without `tag=fluidgore_demo`, and never `item replace` (use `Script.hold`). A demo that changes
   terrain sets `destructive = true`. The `demos` game test plays every demo.
9. **Generated files are never edited by hand.** This covers every PNG in `assets/fluidgore/textures`,
   `assets/fluidgore/anatomy/sheep_trunk.bin`, `sheep_head.bin` and `cow_trunk.bin` (packed by `tools/AnatomyPack.java`),
   `anatomy/SheepLegs.java`, `anatomy/SheepSheet.java`, `docs/sheets/sheep.md`, and the READMEs in `art/`. Change the generator and re-run
   it. After a texture generator change, run `VerifyTextures check`: existing PNGs and anatomy tiles must not change
   unless that is the point (then re-record the manifest with `write`).

## Looking up Minecraft and Fabric APIs
Run `./gradlew genSources`. The decompiled 26.3 source is then in
`.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/26.3/*-sources.jar`. Extract it to a scratch folder
and search it. For Fabric API, download `<module>-<version>-sources.jar` from maven.fabricmc.net. The module versions
are listed in the fabric-api 0.162.0+26.3 POM.

## Docs and releases
- Update `README.md` for anything a player sees, `CHANGELOG.md` for every release (Keep a Changelog headings:
  Added, Changed, Fixed, Removed, Security), and `docs/ARCHITECTURE.md` when you add or move a system.
- The version is in `gradle.properties`. A release is a git tag `vX.Y.Z`. Built jars go in `releases/` (git-ignored).
- **The jar gate.** No jar is released, put in `releases/`, or installed in a game (`installMod`) until the full
  game-test suite (`./gradlew runClientGameTest`, no `-PonlyTests`) has passed ten runs on the commit it is built
  from, every run 5/5: Gradle exits with 0, the log has its `[FluidGoreTest]` lines, there is no `AssertionError`, the
  dedicated-server half ran, and the screenshots of what changed have been looked at. One failure starts the count
  again after the fix. `java tools/Gate.java` runs the ten and applies the first four checks: it needs a clean working
  tree, stops at the first failure, keeps each run's log and the last run's screenshots in `build/gate/`, and writes
  the commit and each result to `build/gate/gate.txt` (`java tools/Gate.java 3` for three runs, `--port <n>` for
  `-PserverPort`).
- `notes/` is git-ignored and holds private working notes; nothing in the public docs should depend on it.
