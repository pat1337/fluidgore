<p align="center"><img src="docs/images/banner.png" alt="Fluid Gore"></p>

<p align="center">
<b>Silver-age Minecraft as a butcher's yard.</b><br>
Wounds, dismemberment, blood as a liquid, and animal deaths for Minecraft Java 26.3 on Fabric.
</p>

<p align="center">
<a href="https://github.com/pat1337/fluidgore/releases"><b>Download</b></a> ·
<a href="#install">Install</a> ·
<a href="#features">Features</a> ·
<a href="docs/SETTINGS.md">Settings</a> ·
<a href="#demos">Demos</a> ·
<a href="CHANGELOG.md">Changelog</a> ·
<a href="#known-limitations">Known limitations</a>
</p>

```
name:       Fluid Gore (fluidgore)
version:    4.0.0
minecraft:  Java Edition 26.3
depends:    Fabric Loader >= 0.19.5, Fabric API (tested with 0.162.0+26.3), Java >= 25
suggests:   Mod Menu
side:       client; the server half is optional
license:    MIT
```

**This mod shows graphic violence against animals, on purpose.** At the Extreme setting it shows plainly what a kill
costs the animal. The Gore Level and Suffering sliders scale it down to something mild, or switch it off.

> **Content note:** GitHub recognizes there may be exceptional cases where content related to terrorism or extremism appears on GitHub for legitimate reasons — for instance, in academic research, training data, journalism, or counter-terrorism efforts.

A blow opens a wound where it lands and deepens it with each hit. Limbs and heads come off. Blood leaves the body as a
liquid measured in litres, and runs, pools and soaks in. Animals scream, panic and die each in their own way. It is
built from the game's own pieces: vanilla sounds and particles, blood drawn in the pixels of the block it lies on, and
wounds, bones and organs at the size of the model's own pixels.

<p align="center"><img src="docs/images/sheep-pieces.png" alt="The pieces of a sheep after a blast: muscle, fat and bone on blood-soaked sand"></p>
<p align="center">
<img src="docs/images/sheep-bodies.png" width="49%" alt="Two dead sheep on sand, their wool bloodied, with spatter drawn on the sand's own pixels">
<img src="docs/images/sheep-crater.png" width="49%" alt="A blast crater full of the pieces of a sheep">
</p>

## Features

Each line below is in the game today. The long version is [docs/FEATURES.md](docs/FEATURES.md).

**Wounds**
- A blow is traced against the model, not the hitbox, and lands where you aimed.
- Blows to one spot deepen the wound: bruise, gash, open meat, bone. Wounds move with the model, alive or dead.
- Every weapon cuts its own way: fists and clubs bruise and break bones, flint scrapes, swords cut along the swing,
  axes chop, pickaxes dig, arrows and spears punch holes, animals bite.
- On a sheep a wound shows what lies under it at that depth: fat, the named muscle, a rib, a lung, the rumen. A cut
  rumen spills cud and a pierced lung froths the blood. Other animals show stock fat, meat and bone.
- A blade through a wound at full depth takes off the limb or the head. Blunt blows break skulls, ribs and limbs.
- Skin goes pale as blood is lost. Zombies are rotting meat, skeletons crack and shatter, endermen bleed violet.

**Blood**
- One body of liquid, in litres. It runs downhill, goes round walls, pours off ledges and fills pits. What lies on the
  floor and what has soaked in add up to what left the animal.
- Each floor takes it differently: it runs thin on glass and ice, stands on stone, soaks into turf, sand, wool and snow.
- Drawn at 16x on the block's own grid by default; 32x, 64x or Smooth if you prefer.
- Spatter, runs down walls, drag trails, and footprints of whatever walked through it.
- It darkens, sets and dries to a cracked stain. Rain washes it away; in water it clouds and sinks.
- It gets on coats and wool, and water rinses it off. A bucket takes it up; a sponge or brush scrubs it.

**Deaths and bodies**
- The vanilla death, made gory. With Death Throes on, an animal dies on the ground over three to five seconds, in a
  way shaped by what killed it.
- Bodies are thrown along the killing blow, slide down stairs and can be struck where they lie.
- With the mod on the server, bodies stay until they are butchered, cleaned up or cleared.
- At Extreme, bodies rot day by day: bloat, split, bones. Deserts mummify them and snow stops them.
- Ragdoll Physics: experimental, off by default.

**Animals**
- Every animal has its own voice and nerve. Its screams are built from its own vanilla sounds.
- A herd near a slaughter trembles and bellows, and survivors keep their distance. Wolves and foxes come to blood.
- Mothers and young call for each other, and a mother grieves for minutes.
- Pose, sound and particles only. AI is not changed.

**Anatomy and butchery**
- A sheep carries its whole anatomy: skeleton, organs, four stomachs, glands, hide, fat and named muscles. Pigs and
  cows have simpler anatomy.
- The sheep is measured: a 49 kg Merino ewe with 2.9 litres of blood, every part weighed with its source in
  [docs/sheets/sheep.md](docs/sheets/sheep.md).
- A sheep's or cow's liver, lungs and kidneys come out whole: carry, throw, cut or cook them. Identify Remains names
  the piece you look at.
- Pluck a chicken, take joints off with a blade, split a carcass, cut a sheep into joints and chops, split its head.

**Explosions and fire**
- A blast is graded by distance and exposure. A cow on a block of TNT comes apart into its own ribs and organs; 3 m
  away it loses the legs facing the blast; 5 m away it dies whole; 8 to 12 m away it lives, with its ears bleeding.
- Under water the charge makes a bubble, and the shock tears lungs well beyond the blast's range in air.
- Fire chars animals, and a dead body burns on its own fat down to a skeleton. Players burn skin to fat to bone.

**Players and multiplayer**
- Blood on your screen, a knocked view and a heartbeat at low health. A cut or broken leg makes you limp, and wounds
  heal as health comes back.
- Every client rolls the same dice for a hit, so players with the mod see the same wounds and deaths.
- With the mod on the server: exact hits, shared butchery, kept bodies, and the evidence stays.

## Run

| Setup | What you get |
|---|---|
| **Client only**, on any server (vanilla included) | All of the visual gore. Nobody else needs the mod. Health, damage, drops, loot, AI and game rules are untouched. |
| **On the server too** (singleplayer, a LAN world you host, e4mc, a Fabric server) | Everything above, plus kept bodies, exact hits, shared butchery and rot, bloody cleaning tools and burning bodies that spread fire. Fluid Gore registers no blocks, items or entities, so the server does not force it on players who join. |

What the server half changes in the world, and nothing else:
- A slaughtered animal's body stays as an entity until it is cleaned up, butchered apart or cleared away with
  `/fluidgore clear`. Its drops and experience still come out when it dies. A dead body cannot be milked, sheared,
  fed, leashed or ridden, and bodies do not count towards the mob cap.
- A sponge or brush used on blood gets stained, and a sponge washed clean becomes a wet sponge.
- A bucket dipped in blood holds it: named Bucket of Blood, showing its litres, unstackable until tipped out.
- An animal running on fire, or a body that died burning, can light vanilla fire. The
  `fire_spread_radius_around_player` game rule still applies (Burning Bodies Spread Fire, on by default).
- With the separate Cobble Tank mod installed, the tank does real damage (see [Cobble Tank](#cobble-tank)).

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.19.5 or newer for Minecraft 26.3, and
   [Fabric API](https://modrinth.com/mod/fabric-api).
2. Download `fluidgore-<version>.jar` from [Releases](https://github.com/pat1337/fluidgore/releases) and put it in your
   `mods` folder:
   - Windows: `%APPDATA%\.minecraft\mods`
   - Linux: `~/.minecraft/mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
3. Optional: put the same jar in a Fabric server's `mods` folder for the server half.
4. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) adds a config button to the mod list.

Settings are under **Options → Fluid Gore...** (top-left button) or in Mod Menu. Changes apply at once and are saved
to `config/fluidgore.json`. Every option has a tooltip; the full list is [docs/SETTINGS.md](docs/SETTINGS.md).

Tested alongside Sodium, Iris (with and without the Complementary Unbound and Complementary Reimagined shader packs),
Lithium, FerriteCore, Entity Culling and ImmediatelyFast.

## Demos

Every feature has a short scene that plays in front of you. They summon animals with ordinary commands, so they need
cheats (in singleplayer: Open to LAN, Allow Cheats) or operator rights.

```
/gore demo                  list the demos; click one to play it
/gore demo <name>           play one
/gore demo stop             end the demo
/gore demo clear            remove what the demos summoned
/fluidgore clear [radius]   remove the bodies and gore around you (16 blocks by default)
/fluidgore clear <x1 y1 z1 x2 y2 z2> | all
```

Good first picks: `weapons`, `hack`, `deaths`, `grief`, `butcher`, `blast`, `melt` and `kept`. Demos that dig or blow up terrain, such as `pit`, ask for a second click first. `/fluidgore clear` needs the mod on
the server and operator rights, so a command block can run it. Living animals are left alone.

## Extras

### Cobble Tank
A separate mod, `CobbleTank-<version>.jar`, with its own project: a crafted pressurised gas tank that does real damage.
It works with or without Fluid Gore. With both installed, its bursts play Fluid Gore's wounds, its settings appear under
Cobble Tank (Server), and its demos (`tank`, `roadster`, `fragments`) join `/gore demo`. It registers a block, so the
server and every player need the same version of it.

### Inventory sorting
Optional and not gore: a 1.7.10-style sort button on every chest, barrel, ender chest and shulker box, and one
next to your inventory.

## How it works

- **No server needed.** A vanilla server already sends who hit whom and every entity's health. The mod pairs the two
  to detect each hit, and records where your aim met the model when you swung.
- **Hit zones.** The ray is tested against the cubes of the entity's own model as it is posed that frame, so modded
  mobs built from model parts work too.
- **Wounds** are stored in each model part's own space and drawn inside its transforms, so they follow the animation.
- **Fluid.** Each block is cut into 8 by 8 sub-cells, each with a floor height and a depth of blood in millimetres.
  Blood passes to any lower neighbour within a fixed budget per tick, so the amount is always conserved.
- **The server half** keeps bodies, reports hits and relays what players did. Each client works out the gore. Every
  packet is checked as hostile and rate-limited per player.

Map of the code: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Building

JDK 25.

```
./gradlew build              # build/libs/fluidgore-<version>.jar
./gradlew runClient          # development client
./gradlew runClientGameTest  # automated in-game test, singleplayer and dedicated server
```

Textures are generated, not drawn by hand. Project rules, test options and generators are in
[CONTRIBUTING.md](CONTRIBUTING.md).

## Known limitations

- A server running the Cobble Tank only admits players with the same Cobble Tank version, because the tank is a
  registered block. Fluid Gore on its own registers nothing, but joining a Fluid Gore server without the mod has not
  been tested yet.
- Evidence covers only what a player with the mod did. Gore from hits nobody with the mod made (a skeleton's arrows,
  say) is seen only by those watching. Blood splats and puddles are not saved. Loose pieces live in the server's
  memory and are gone when the world closes. What was done to bodies is saved with them.
- Slimes, fish and ghasts bleed but have no parts to lose. Only sheep, pigs and cows have animal anatomy inside; goats
  are left out because their model does not fit it.
- Only a sheep's or lamb's head splits down the middle; a pig's or cow's head is several blocks and is hacked apart.
  A lamb's skull has the adult shape (a real lamb's face is shorter).
- A sheep has no neck in the vanilla model, so its neck muscles and the rest of its neck are left out of its anatomy.
  The two claws of each hoof come away together.
- A sheep's insides keep the real animal's proportions, which are taller and a little longer than the vanilla body:
  the top of its back, the floor of its belly, its brisket and its rump lie inside the wool. A shorn sheep is a thinner
  animal than its insides, so those parts are not drawn in place on it; a blast still throws them.
- A sheep is drawn larger than it weighs. Its pieces together fill 142 litres, and the ewe they are weighed from is
  49 kg: her anatomy was laid out on the frame of a ewe of about 65 kg, and nothing can be drawn thinner than half a
  pixel. The hide takes 25 litres for its 4.4 kg and the fat under it 22 litres for 6.1 kg, while the fat round the
  kidneys is a tenth of a litre for 2.8 kg. The sheep's data sheet lists every part.
- A sheep's weight and blood are a ewe's. A ram weighs the same, a lamb 15% of it, and the fleece is not weighed.
- A sheep's head is at its own scale, about half the body's centimetres to a pixel: the vanilla head is drawn big for
  the body, so the skull inside it is a real skull in a head twice as large as it should be, and the muzzle is
  squashed harder than the braincase. The eyes inside the head lie on its sides where a sheep's are, further back than
  the eyes painted on the front of the vanilla face.
- Blood pools and stains are not saved, and each player's game works out its own: two players see the same pool in
  the same place, but not to the last pixel.
- Only your own footing slips on blood. Mobs and other players are not slowed or moved by it.
- On a server without Fluid Gore a bucket's blood is kept by your own game: the item does not show it and nobody
  else sees it. A bucket holding blood is still a bucket: milk a cow with it, or fill it with lava, and the blood is
  lost.
- Blood under a low ceiling can rise through it if more is poured in than the space holds.
- A body loaded from a save, or seen by a player who arrived after it died, keeps its normal colour: pallor is
  only seen by players who watched it bleed. The same goes for blood on coats.
- Spatter on a coat is placed by which way the animal faces, not how it lies: a body on its side is spattered as if
  it stood.
- In a tightly packed herd the crosshair stops at the nearest animal's box, so the legs of the ones behind it cannot
  be picked out.
- Ragdoll Physics is experimental. A kept body's fall is played out in one player's game; another player's ragdoll
  can take a slightly different path down and is then drawn over to where the body came to rest.
- Not yet tested on a public server with anti-cheat plugins that hide health.

## License

[MIT](LICENSE)
