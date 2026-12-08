# Fluid Gore

**Silver-age Minecraft as a butcher's yard.** Fluid Gore is a Fabric mod for Minecraft Java **26.3**. It gives every
blow weight and every animal a death of its own. Wounds open where you strike and deepen with each blow, limbs and
heads come off, and blood sprays, pools and runs downhill. Animals scream, panic, grieve and remember.

It is built from the game's own pieces: vanilla sounds and particles, blood drawn in the same pixels as the blocks it
lies on, and wounds, bones and organs drawn at the size of the model's own pixels. It should feel like part of the
game, not a horror pack on top of it.

> **Content note:** This is to ensure to stay within all guidelines, this mod shows graphic violence against animals,
> on purpose. At Gore Level Full it shows plainly what a kill costs the animal. The Gore Level and Suffering sliders
> scale it down to something mild, or switch it off.
>
> GitHub recognizes there may be exceptional cases where content related to terrorism or extremism appears on GitHub for legitimate reasons — for instance, in academic research, training data, journalism, or counter-terrorism efforts.

![A cow's leg hacked open to the bone](docs/images/wounded-leg.png)

## Run

| Setup | What you get |
|---|---|
| **Client only**, on any server (vanilla included) | All of the visual gore. Nobody else needs the mod. Players who have it see the same wounds, severed parts and deaths (see [Multiplayer](#multiplayer)). Nothing in the world changes: health, damage, drops, loot, AI and game rules are untouched. |
| **On the server too** (singleplayer, a LAN world you host, e4mc, a Fabric server) | Everything above, plus bodies that stay where they fell, exact server-reported hits, shared butchery and rot, bloody cleaning tools, burning bodies that spread fire. Fluid Gore registers no blocks, items or entities, so the server does not force it on players who join. |

What the server half changes in the world, and nothing else:
- A slaughtered animal's body stays as an entity until it is cleaned up, butchered apart or cleared away with
  `/fluidgore clear` (operators only, see [Demos](#demos)). Its drops and experience still come out when it dies, as
  in vanilla. A dead body cannot be milked, sheared, fed, leashed or ridden, and bodies do not count towards the mob
  cap. Where it ends up after a fall comes from the nearest player's game when that player has Ragdoll Physics on
  (see [Multiplayer](#multiplayer)).
- A sponge or brush used on blood gets stained (a model tint on that item), and a sponge washed clean becomes a wet
  sponge.
- A bucket dipped in blood holds it. It is still the game's own bucket, but it is named Bucket of Blood, shows how
  many litres it holds and does not stack until it is tipped out, when it is a plain bucket again.
- An animal running on fire, or a dead body alight (in a fire, or burning on its own fat for hours once its hide has
  split), can light vanilla fire. The
  `fire_spread_radius_around_player` game rule still applies (Burning Bodies Spread Fire, on by default).
- With the separate Cobble Tank mod installed, the tank does real damage (see [Cobble Tank](#cobble-tank-separate-mod)).

## Features

### Wounds where you strike
Each blow is tested against the animal's actual model, not its hitbox, and lands where you aimed: a leg, the neck, the
head, the flank. Blows to the same spot deepen the wound through four layers: **bruise, gash, open meat, bone**.
Wounds are drawn on the model, so they move with every step, on living animals mid-fight and on bodies after death.
Open wounds drip, so a wounded animal leaves a trail. A wound is as deep as the blows made it; the Gore Level decides
how far into it your screen draws.

![Wound layers on a leg: bruise, open meat, bone](docs/images/wound-layers.png)

- **Weapons cut differently.**
  - Fists and clubs bruise and crush but barely break the skin, so a beating bleeds little on the outside. After
    enough of it the animal bleeds from the mouth and nose instead.
  - Flint scrapes ragged, shallow cuts. Swords cut, and axes chop deep and wide.
  - A pickaxe digs in and knocks out bits of fat, meat and bone.
  - Arrows and spears punch small, deep holes, and animals bite.
  - Each weapon has its own sound.
- **Slashes follow the swing.** Swords, axes and flint leave long, narrow cuts laid along the swing, gaping in the
  middle and tapering at the ends. As they deepen they show the bruised edges, the yellow fat under the skin, the
  muscle, and a line of bone. Fists, clubs, points and teeth leave round, ragged wounds.
- **Wounds open into the body.** On a sheep, what shows in a wound is what lies under it: each cut or blow is a window
  onto the animal's own anatomy at the depth it has reached, half-pixel by half-pixel. A cut in the flank shows the
  belly wall's layers, then the wall of the rumen behind them, and cud comes out; a cut over the ribs behind the
  shoulder shows muscle, then rib, then lung, and the blood at the wound froths with air. A sheep with a lung wound dies
  coughing blood from the mouth and nose. Pigs, cows and other animals keep the
  stock picture of fat, meat and bone until they have anatomy of their own.
- **Sticking.** A sword or a flint to the head of a pig, cow, sheep or other four-legged animal goes into its throat:
  a short cut along the underside of the neck, just ahead of the breastbone. The animal bleeds out through it.
- **Blood runs.** Blood from an open wound runs down the skin below it and dries where it ran. A stuck pig pours down
  its chest and the fronts of both forelegs. Once a body lies down, what still bleeds runs across the side it lies on.
- **Pallor.** Skin goes pale as a body loses blood. A bled-out pig lies a washed-out, pale pink beside one that never bled.
  It shows most on pigs and shorn sheep; a cow's or horse's coat hides most of it, and wool keeps its colour. The colour
  comes back as an animal heals. The **Pallor** setting (on by default) turns it off.
- **Bruises.** A blow that does not break the skin leaves a soft red flush, which darkens as the blood in it goes stale.
- **Hack it off.** A blade through a wound that cannot get any deeper takes off that limb or the head. The body keeps
  a raw stump, and the piece keeps its gashes and shows meat around bone where it was cut.
- **Broken bones.** Blunt blows break skulls, ribs and limbs, with visible fractures and bone shards. Repeated blows
  smash a head in or tear a limb off.
- **Flesh by species.**
  - Ordinary animals bleed red.
  - Zombies, drowned, zombified piglins, zoglins and zombie horses are rotting meat: marbled skin, grey waxy fat,
    black-brown ooze, pus and maggots, and dark, slow blood with no pulse behind it.
  - Husks are dried leather that splits onto a sickly ooze.
  - Skeletons never bleed: they crack, chip into shards and shatter.
  - Endermen bleed glowing violet, and their severed limbs teleport about for a while.
  - Pork, beef, mutton and chicken each have their own cut faces.

![Severed pieces with raw cut ends](docs/images/severed.png)

### Deaths
- **The vanilla death, made gory (default).** An animal goes red and keels over onto its side in a second, its heart
  pumping blood out as it lies still. It falls away from the blow. A sword turns it with the swing and throws blood
  off the slash, and an axe buckles its legs for a moment before it goes over.
- **Death Throes (optional).** Every animal drops the moment it is killed and dies on the ground over three to five
  seconds. First comes a rigid phase, then paddling that fades, a few gasps further and further apart, and stillness.
  The heart pumps blood from the worst wound in beats that weaken until it stops. The cause shapes the death:
  - a head blow is silent and the legs paddle hard;
  - a broken back leaves the hind end dead;
  - a beheaded body kicks hardest and never breathes;
  - a burnt body draws its limbs in.

  No two deaths play out the same way.
- **Chickens die like chickens.** They flap themselves across the ground, shedding bloody feathers. A wrung neck
  flops, and a headless bird flaps longest.
- **Bodies stay and settle.** A body is moved along the killing blow by the blow's momentum over its weight: a sheep
  or a cow drops about where it stood, a chicken is knocked away, and a blast throws any of them. It slides down
  stairs and off ledges, and it can still be struck, shoved and cut where it lies. Bodies that fall together come to rest side by side, against each
  other rather than through each other. Walking through a pile of bodies slows you down. One death in
  twenty ends with the body bursting apart (Death Pop).
- **Ragdoll Physics (experimental, off by default).** Dead bodies go limp, with the head, trunk and legs jointed
  within natural limits. They fold and drape over steps and edges, tumble down stairs, and stay on their side of a
  fence. A four-legged animal that dies on its side sets with its legs locked straight out from the trunk, as a
  carcass lies on a killing floor. A body carries its weight as the animal does, not as its blocks are sized: most of
  it is in the trunk, and the head and legs are light. A body that goes over an edge falls trunk first with its legs
  swinging loose, keeps its momentum and tumbles on down a slope or a flight of steps until it lies flat.
  `/gore demo tumble` shows it.

### Animals that react
No messages and no lectures. The world responds instead.
- **Every animal is an individual.** Its species and identity fix its voice pitch, how loud and long it screams, how
  quickly it panics, and whether it is stoic or frantic. Screams are built from each animal's own vanilla sounds,
  pitch-bent and layered into cries, whimpers, gurgles and bellows.
- **The herd notices.** Animals near a slaughter tremble, look around wildly and bellow, and it gets worse with every
  kill. For the rest of the session survivors cower, keep their distance and stand over the bodies. Wolves and foxes
  take an interest in fresh blood, and bodies draw flies.
- **Mothers and their young.** Hurt a calf and it cries for its mother. She answers: her head comes up and turns to
  the cries. A dying calf keeps calling, weaker each time, until it stops. After a moment of silence the mother starts
  to call. She grieves for minutes, head hung and turned to where it happened, calling less often as time passes.
  Kill a mother and her calf is left calling for her. Killing the young weighs on the herd longer than killing an
  adult.

All of this is pose, sound and particles. The animals' actual AI and behaviour are not changed.

![The aftermath](docs/images/aftermath.png)

### Blood
- **It is a liquid, measured in litres.** Blood on the ground is one body of fluid, not a mark on each block. It runs
  to lower ground, spreads on the flat until the film is too thin to move, goes round walls, runs down steps and pours
  off ledges. In a pit it stands as deep as there is blood, and it runs over the rim when the pit is full. None is
  made or lost on the way: what lies on the floor and what has soaked into it add up to what came out of the animal.
  A cow's 22 litres cover a few square metres of stone. A pit one block square takes 1,000.
- **Every floor takes it differently.** On glass, ice, polished stone and metal it runs widest and thinnest and stays
  wet longest. On plain stone and planks it stands a little deeper and stops sooner. Turf holds a deep film among the
  grass and drinks it slowly. Sand and gravel drink it within seconds and keep a dark clump where it fell. Wool, hay
  and snow soak it up.
- **Wet blood on a smooth floor is slippery.** A fresh film on glass, ice, polished stone or metal is as slippery as
  ice, and plain stone and planks are a little slippery. Turf and sand are not, and blood that has set is tacky, not
  slick. Only your own footing changes (Slippery Blood, on by default).
- **Buckets.** Use an empty bucket on standing blood and it takes up what lies within reach of its rim, by the litre.
  Use a bucket that holds blood anywhere else and it is tipped out there, to run where blood runs; into water, it
  clouds. A bucket takes what the game's buckets take, a whole block of liquid, which is 1,000 litres (264 gallons),
  so one is filled from a pit or a cauldron, not from a film on a floor. Sneak to use the bucket as usual.
- **You choose how finely it is drawn.** At 16x (the default) blood has 16 pixels to a block, on the same grid as the
  block textures, so it looks like part of the block it lies on. 32x and 64x draw the same blood in smaller pixels,
  and Smooth draws it with clean edges, soft shading and the sun's glint on it.
- **It shows what happened.** Spatter is cut into the block's own pixels, so a fine drop is a pixel or two and a pool
  and the spatter round it are one picture. Blood that lands at a slant is drawn out the way it flew. A drop that hits
  a wall hard leaves a run that creeps down it and stops in a bead or pools at the foot. Whatever walks through blood
  leaves the prints of its own feet: shoes, cloven hooves, a horse's hooves, paws or a bird's toes. A bleeding body
  that is dragged or shoved smears a trail.
- **It lies where it can.** Blood on a fence rail, a wall top or a pane leaves a thin line along it, and the rest runs
  off and drips to the ground below.
- **It ages and washes away.** A thin film is scarlet, and a pool darkens to crimson the deeper it stands. Wet blood
  catches the light and takes a sheen of the sky when you look across it. It thickens and sets, stops running, loses its shine
  and dries to a brown-black stain that cracks. A film dries in minutes; a pool that stands deep stays wet many
  times longer. Rain washes it away, and anything walking through it leaves footprints.
- **It gets on the animals.** Every animal that bleeds carries blood on its coat, part by part. Its own wounds stain
  it, a blow spatters the animals standing near on the side that faced it (low on their legs, high on their heads),
  and a body blown apart spatters everything round it. Standing in a pool reddens the feet, walking through it
  splashes up the legs, and lying in it soaks the whole body. Bodies lying against each other smear each other:
  the blood on one comes off on the flank of the next. Blood on a coat dries darker, and water rinses it off. A
  leg or head cut off keeps the blood that was on it.
- **Wool and feathers drink it.** A fleece takes far more than hide: the pool under a sheep shrinks as it soaks in,
  and the red climbs the wool of its legs above where it touched. Blood on the body reddens the whole fleece. Chicken
  feathers redden around wounds. Rain and water wash wool and feathers out slowly.
- **It clouds in water.** Blood that reaches water billows out into a dark red cloud that sinks slowly, drifts with
  the current and thins away, longer the more blood went in. A body bleeding in water feeds one growing cloud.
  Pieces in water sink or float by what they are made of: lungs, full of air, and fat float; bone goes to the
  bottom, and meat and organs sink after it more slowly. The current carries them.
- **Cleaning up.** Hold use with a sponge or brush to scrub blood away. The tool soaks up what it takes and goes red
  in three stages. The bloodier it is, the less it lifts and the more it smears, and guts on the floor get squashed
  into dark streaks. Use it on water, a water cauldron, or while standing in water to rinse it. Sneak to use the item
  normally.

### Explosions
A blast is graded by how close each body was and how much of the blast it was exposed to. Each explosion is matched
to a charge size that reproduces vanilla's own lethal range. Each body, and each bone and organ inside it, is graded
by the blast pressure where it is. The side facing the charge comes apart first, and the body shields what is behind
it. A cow and a block of TNT:
- **On top of it:** the cow is blown apart into its own ribs, femurs, lungs, heart, liver and stomach. Every piece is
  thrown and tumbles as it flies, and the side that took the fireball is seared.
- **About 3 m away:** the legs facing the blast are torn off and the belly bursts.
- **About 5 m away:** it dies whole.
- **8 to 12 m away:** it lives, with its ears bleeding.

Each part of a body goes by what that part took: the near side takes many times what the far side does. If even the
far side of the trunk took enough, the body is gone; if it held, the body is torn open and thrown, each limb torn off
whole, or blown into its bones and organs if even its far side took enough. What is thrown goes at the speed the
blast's push gives its weight, a haunch a few metres a second and a hoof many times that, and the air slows each piece
by its size and weight: a scrap within metres, a limb hardly. The body wall comes apart in pieces as big as the speed
of the tear lets them be, by how tough skin, fat and muscle are: slabs of hide, fat and muscle together on the far
side, smaller pieces near the charge. A piece that comes to rest tips over onto a broad side.

A body already lying dead takes the same wave. Close to the charge it is shredded or torn open, a little further off
it is thrown limp, and a pressure vessel's fragments go into it where they strike.

**Under water** a charge plays out differently. There is no flame and no scorch, and nothing is seared. Its gas swells
into a bubble that the water crushes back down; it rebounds and rises, and a bubble that reaches the surface bursts out
in white spray. The water rushes out and back with the bubble, and pieces, bodies and blood clouds are carried with it.
A body inside the bubble is torn apart, and its blood clouds out in the water. Further off, the shock carries through
the water much further than through air, but it passes through solid flesh and tears only what holds air: a body
well beyond vanilla's blast range bleeds from the mouth from torn lungs. Shallow water weakens the shock more than deep
water.

Blood standing in the way of a blast is thrown by it. Close to the charge it goes up as a red mist; further out it
is thrown as drops that land in streaks pointing back at the charge, and what the fireball reaches is seared onto the
floor. A charge that goes off in the air over water tears a crown of spray off the surface. If it is close enough, a
column of water goes up from under it a moment later, and the spray rains back down.

Wet pieces smear the walls they hit, and some stick there before they peel off and drop. Players caught close enough
are left deaf for a while, with ringing ears. Blast gore covers players too when the blast kills them.

### Fire
- **Burnt Bodies.** Animals on fire char from seared to roasted to black and stay that way, alive or dead. Fire sears
  wounds shut.
- **Burning Bodies.** A dead body burns as a carcass does, in real time. A flint and steel or a fire charge only
  sears it: its hide has to char through in a fire before it splits, about a minute and a half for a shorn sheep in
  the flames of a fire block or a campfire. A fleece keeps the fire off the hide while it burns away, under two
  minutes in those flames, so a sheep in full wool splits after about three. In lava, at 1,120 °C, a shorn hide is
  black within half a minute and splits in about one; a fleece is charred black within ten seconds and gone in under two
  minutes. While the hide boils dry it steams and hisses. When it splits, the fat flares and
  runs out into the fire and the body burns on its own for hours under thick black smoke, until about half of it is
  gone: some seven hours for a sheep. A fire that goes on under it (a campfire, a fire on netherrack, lava) burns it
  on to the bone, a sheep in about four hours on a campfire. Burning Speed runs it faster. A heavier body burns
  longer and smokier. Water puts it out, and blows knock off the char and break the bones. The bones take the colours sheep bone takes when heated: under the burning
  flesh they go black and dark grey, mottled; a fire that goes on under the bare bones turns them grey and then white,
  and a loose bone in a fire goes brown, black, grey and white as it heats.
- **Lava.** Lava is twice as dense as flesh and very thick. A body or a piece that falls in floats about half under:
  it stops within a few centimetres, settles to that depth slowly, and stays there, going only where the lava flows,
  burning. A ragdoll lies limp and level in it, each part lifted as far as it lies under; where the lava is shallower
  than that, it lies on the bottom. The steam off its hide comes up along the line where the lava meets it.
  Demo: `lava`.
- **Burning People.** Players have an inside, built at the skin's own pixel size: a layer of fat, the muscles, a
  full skeleton and the organs where they lie. Catch fire and it burns down through them pixel by pixel. Clothes and
  hair go first, then the skin blisters, chars and splits onto fat, muscle and bone. How deep it goes depends on how
  close the fire has brought you to death, and burns heal as health comes back. A lower Gore Level draws a burn on
  the living less deep than it is. Die on fire and
  the body stays and burns on, even after you respawn. Zombies and other humanoid mobs can burn the same
  way (Burning Mobs Too, off by default, because zombies burn every dawn).
- **Burning Animals.** Sheep, pigs and cows burn through their own anatomy: a sheep's hard white suet over dark
  mutton, a pig's soft lard over pale pork, a cow's yellow fat over red beef. A fleece hardly flames: it smoulders,
  chars and falls away in patches, sparing the skin under it for a while. Hooves and horns char but stay.

### Anatomy, remains and butchery
- **A whole animal inside.** A sheep carries its full anatomy: skeleton and spinal cord, heart and great vessels,
  lungs and windpipe, the four stomachs, liver, kidneys, spleen, intestines, the glands (thyroid, thymus, adrenals,
  pancreas, salivary glands) and the caul fat. About half of all sheep are rams and half ewes, each with its own
  reproductive organs (a ewe's udder and uterus, a ram's testes), and every player sees the same animal. A lamb has
  milk teeth, a big thymus and the stomachs of a suckling lamb. Under its skin it has its own body wall: the hide, the white fat under it and
  its named muscles (the eye of the loin, the fillet, the chump, the shoulder, the leg and the cheek, the flank in
  its layers), and its legs carry their own bones, tendons, muscles and hooves. Pigs and cows have their own, simpler
  anatomy.
- **A measured sheep.** A sheep weighs what a mature Merino ewe weighs, 49 kg, and holds her 2.9 litres of blood.
  Both numbers, and the weight of each of her parts, are in the sheep's data sheet with the reference each was read
  from: [docs/sheets/sheep.md](docs/sheets/sheep.md).
- **Cut faces.** A blade through an organ shows its inside: a liver's parenchyma, a lung's sponge, a heart's
  chambers, a kidney's cortex and medulla.
- **Organs are objects.** A sheep's or cow's liver, lungs and kidneys come out whole. You can carry, throw, punch,
  stamp on, cut and cook them like any severed limb. Smaller scraps are bones, gut and flesh.
- **Identify Remains.** Look at a piece and its name shows over the hotbar ("Cow · right lung", "Sheep · left femur,
  charred"), so the aftermath of a scene can be read.
- **Pieces touch.** Loose pieces push each other apart by their weight instead of passing through each other: an
  organ thrown onto another stops on it or slides off, and the pieces of a body blown apart come down into a heap and
  lie on it. Wet tissue slides on wet tissue almost freely; dried pieces grip. A scrap of soft tissue sags as it lies,
  lower and wider under its own weight and what lies on it, as far as its tissue gives: a scrap of fat or muscle
  flattens, hide and bone do not. A whole organ sags the same way: a sheep's liver by about a hundredth of its height
  lying alone, by about a sixth under five kilograms. Limbs keep their shape. A sheep's pieces weigh what its data sheet says:
  its liver 0.495 kg, a hind leg from the stifle down 0.5 kg. In water and lava pieces touch too: those that float
  part and lie side by side on the surface, what sinks goes down past them, and on the bottom they heap as on land.
- **Pieces react to where they lie.** Heat goes into a loose piece in real time at the default Burning Speed, through
  what its tissue is made of (from the sheep's data sheet). A fire block is a fire of about 390 kW and a campfire about
  250 kW (Heskestad's flame height from their flames' height over a bed a metre square); in their flames, at 900 °C, a
  piece takes heat by radiation and convection by the Eurocode's rule for things engulfed in fire, and beside a fire the
  flames' radiant heat. Its surface dries and chars while the inside still holds its water at 100 °C: a piece of liver a
  hand thick is still more than half water after half an hour in the flames, and dry through in a few hours. Meat sets
  from 48 °C and goes as far as lamb cooked to that temperature, tissue chars from 237 °C, fat runs from 41 °C (a
  Merino's) and a flame lights it at 360 °C, and lava is 1,120 °C. A burning piece goes out once it is taken out of the
  fire: bare fat keeps no flame of its own without a wick of char, as pork fat in the laboratory did not. Water cools
  it, puts it out and rinses the blood off. A charred piece crumbles when it falls.
- **Butchery.**
  - Right-click a dead chicken with an empty hand to pluck it, a handful at a time.
  - Take off the head, wings and legs at the joints with a blade. On a downed body, an axe that reaches the bone of a
    leg or the neck goes through it in that chop.
  - Cut through the carcass and it splits, and a blade on a loose piece cuts it again until it is diced.
  - A sheep comes apart into a butcher's joints (neck, shoulder, rack, loin, leg, breast and flank), then down to
    chops.
  - A blade splits a sheep's severed head down the middle, showing the skin and cheek over the bone, the skull, brain
    and tongue on the cut faces.

### Rot (drawn on Full only)
A body left lying rots, and each Minecraft day counts as one day of decay. The rot is counted at every Gore Level, so
a body is as far gone on every screen, and drawn on Full:
1. Within hours it is pale and stiff, and the first flies find it.
2. It bloats green and tight, its legs pushed out stiff, until it splits open: maggots, a dark pool spreading under
   it, and the flies at their worst.
3. It sinks into itself until only bones and dried hide are left.

The timing follows published carcass-decay studies. In the plains a chicken is bones in about ten days, a pig in four
weeks, and a cow or horse in five to eight. Heat speeds it up, water halves it and snow stops it. In deserts and the
Nether a body dries into a leathery mummy instead. Rot only ever adds up: a body carried from the heat into the snow
stops where it got to and never goes back to fresh. Severed pieces rot too. A body that dies in water sinks slowly
to the bottom; once the bloat fills it with gas it comes up and floats low in the water, and it goes down again when
it splits. With the mod on the server, kept bodies
go on rotting while nobody is near, and everyone sees the same stage. Rot Speed turns it up if you would rather not
wait.

### Your own injuries
- **Hits you feel.** Pixel blood is thrown across your screen from the side you were hit and runs down it. A hard blow
  knocks your view aside. Below a third of your health the screen edge goes red and your heart pounds.
- **Wounds on players.** Players get the same wounds as everything else, and those wounds heal as health comes back.
  A cut or broken leg makes you limp, a hurt arm hangs, and blood soaks into your clothes and smears your armour.
  Severed heads and limbs keep the armour they wore.

### Multiplayer
- **Shared dice.** Every random choice a hit makes (how deep a wound goes, whether a part comes off, how a body dies)
  is seeded from facts every client receives the same way: the victim, the attacker, and the victim's exact health
  after the blow. Every player with the mod rolls the same numbers. Bodies and loose pieces still run their physics on
  each client, so they can come to rest a little apart.
- **With the mod on the server:**
  - The server reports each hit exactly: the damage, the weapon and the path the blow took. Wounds land where blows
    landed, a shield block draws no blood, and an arrow from a dispenser wounds where it strikes.
  - Chops, cuts, plucks and clean-ups on a kept body are shared as they happen. Loose pieces move the same for
    everyone when someone kicks, carries or throws them.
  - With Ragdoll Physics on, the nearest player with the mod leads each kept body's fall: their game's ragdoll
    tumbles it down the slope or the steps, and the server moves the body to where it came to rest, so everyone finds
    it there. Other players' ragdolls fall on their own and are drawn to that spot.
  - What was done stays as evidence. Someone who walks in later finds the zombie missing its arm, and the arm lying
    where it fell.

## Extras
These are not gore, and both are optional.

### Inventory sorting
Inventory sorting works the way it did in 1.7.10. A small sort button sits on every chest, barrel, ender chest and
shulker box, and one next to your inventory. You can also middle-click over either part. Stacks are merged and ordered
by item id, and the hotbar is left alone. It uses ordinary inventory clicks, so it works on any server.

### Cobble Tank (separate mod)
The Cobble Tank is a mod of its own, `CobbleTank-<version>.jar`, with its own project and documentation. It is a
crafted pressurised gas tank that does real damage, and it works with or without Fluid Gore. With both installed, its
jets lift loose organs, its bursts and fragments play Fluid Gore's wounds and gore, its settings appear under Cobble
Tank (Server), and its demos join `/gore demo`: `tank`, `roadster` and `fragments`. Because it registers a block, the
server and every player who joins need the same version of it. Without it, Fluid Gore adds nothing to the game's
registries. How Fluid Gore draws fragment wounds: [fragment contacts](docs/FRAGMENT_CONTACTS.md).

## Demos
Every feature has a short scene you can play in game, set up in front of you. Type `/gore demo` for the list and
click one to play it, or type `/gore demo <name>`. Good first picks are `weapons`, `hack`, `deaths`, `grief`,
`butcher`, `blast`, `melt` and `kept`. `/gore demo stop` ends a demo, and `/gore demo clear` removes what demos
summoned.

Demos summon animals with ordinary commands, so they need cheats (in singleplayer: Open to LAN, Allow Cheats) or
operator rights on a server. Demos that dig or blow up terrain, such as `pit`, ask you to click once more first.

To play a scene again, `/fluidgore clear` takes away the bodies and gore around you: the bodies the server keeps, and
the blood, loose pieces and bodies every player with the mod sees there. Living animals stay. Give it a radius
(`/fluidgore clear 30`), two corners as `/fill` takes them (`/fluidgore clear 0 -64 0 20 -40 20`), or `all`. It needs
the mod on the server and operator rights, so a command block can run it.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) **0.19.5+** for Minecraft **26.3** and
   [Fabric API](https://modrinth.com/mod/fabric-api) (tested with 0.162.0+26.3).
2. Put `fluidgore-<version>.jar` in your `mods` folder (`%APPDATA%\.minecraft\mods` on Windows). For the Cobble
   Tank, add `CobbleTank-<version>.jar` too, on the server and on every client.
3. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) adds a config button in the mod list.

Open the settings from **Options → Fluid Gore...** (top-left button) or from Mod Menu. Changes apply immediately and
are saved to `config/fluidgore.json`.

Tested alongside Sodium, Iris (with and without the Complementary Unbound and Complementary Reimagined shader
packs), Lithium, FerriteCore, Entity Culling and ImmediatelyFast.

![Settings](docs/images/settings.png)

## Settings
Listed in the order of the settings screen. Hover over any option in game for a longer description. Times marked
"at Medium" are scaled by the Gore Level.

**Gore Level** (default Full): Off / Low / Medium / High / Full. It sets how much of the gore your screen draws, and
never what happens to a body: a blow goes as deep, the same parts come off, the same blood is lost and the animal dies
the same way at every level, so players on different levels see the same body. Full draws everything. Lower levels
draw fewer drops and scraps, keep blood, pieces and bodies for less time, and draw a wound less deep than it is: Low
as a gash, Medium as open meat, High to the bone and the organs. A burn on the living is drawn the same way: Low as
reddened, blistered skin, Medium charred, High burnt through to the fat. A body that burnt alive burns on after death
from where it was drawn. Rot is drawn on Full only. Off disables everything and clears existing blood
and parts. Demo: `levels`.

**Who Bleeds**

| Setting | Default | What it does |
|---|---|---|
| Affect Players / Mobs / Animals | On | Who bleeds. Mobs are hostile mobs; Animals is everything else that isn't a player. |
| Blood Color / Mob Blood | Red | Blood of players and passive creatures / of hostile mobs. |

**Blood**

| Setting | Default | What it does |
|---|---|---|
| Resolution | 16x | How finely blood is drawn: **16x** like the game's own textures, **32x**, **64x**, or **Smooth**. |
| Gore Chunks | On | Heavy hits and kills throw crumbs and bits of meat. |
| Arterial Spurts | On | Bad wounds and stumps pump blood in pulsing jets. |
| Gore Sounds | On | Wet crunches and weapon-specific impact sounds. |
| Persistence | 180 s | How long a film of blood stays at Medium before fading. Deep pools last up to 21 times as long. |
| Max Blood Decals | 1500 | Cap on splats and blocks of pooled blood; the oldest go first. |
| Wall Splatter | On | Blood sticks to walls and runs down ledges. |
| Directional Spatter | On | Blood landing at a slant stretches into a teardrop pointing the way it flew. |
| Drag Trails | On | A bleeding body that slides or is shoved smears a trail. |
| Bloody Footprints | On | Anything walking through a puddle leaves footprints. |
| Rain Washes Blood | On | Rain fades blood much faster. |
| Scrub Blood | On | Hold use with a sponge, wet sponge or brush to wipe blood away (see Cleaning up). |
| Slippery Blood | 100% | How slippery wet blood makes a smooth floor for you. 0 turns it off. |
| Buckets of Blood | On | An empty bucket takes up standing blood; a bucket holding blood can be tipped out. |
| Bucket Holds | 1000 L | How much blood a bucket takes. On a server, the server's setting counts. |
| Bloody Wool | On | Sheep wool soaks up blood from wounds, spatter and pools, and it climbs the wool. |
| Bloody Coats | On | Blood gets on every animal that bleeds: spatter from blows and blasts, and up the legs from pools. |
| Blood in Water | On | Blood that reaches water clouds out, sinks and thins away instead of vanishing. |
| Feathers / Bloody Feathers | On | Blows knock out feathers; a chicken's feathers redden around wounds. |
| Glowing Ender Blood | On | Enderman blood glows violet in the dark (shader packs bloom it). |

**Wounds and Dismemberment**

| Setting | Default | What it does |
|---|---|---|
| Wounds / Wounds on Monsters / Wounds on Players | On | The wound system, and whether hostile mobs and other players get it too. |
| Broken Bones | On | Fractures and bone shards from blunt blows. |
| Rotten Undead | On | Zombies and their kin are rotting meat with dark, thick blood. |
| Wounds Heal | On | Wounds close as health comes back and broken bones knit. |
| Wounds Clot After | 30 s | How long a living body keeps dripping after the last blow. |
| Brutal PvP | On | Players' blades cut other players deeper; a kill takes more than one limb. |
| Part Lifetime | 600 s | How long severed limbs and pieces stay at Medium (up to an hour). |
| Max Severed Parts | 160 | Cap on severed parts; the oldest go first. |
| Play With Parts | On | Punch severed parts, pick them up and throw them, kick them, stomp them flat. |
| Armor on Severed Parts | On | Severed heads and limbs keep the armour they wore. |
| Blast Gore | On | Explosions shred, tear open and throw bodies (see Explosions). |
| Butchery | On | Plucking, jointing, splitting and dicing. |

**Player Injuries**

| Setting | Default | What it does |
|---|---|---|
| Blood on Screen | On | Pixel blood thrown across your screen from the side you were hit. |
| Low Health Heartbeat | On | Below a third of your health the screen edge goes red and your heart pounds. |
| Stagger | 100% | How hard a blow knocks your view aside; near death the view also sways. 0 turns both off. |
| Limping | On | A cut or broken leg makes players and humanoid mobs limp. A hurt arm hangs and a belly wound is held. |
| Bloody Clothes | On | Blood from open wounds soaks a player's clothes and smears their armour. |
| Blast Deafness | On | A loud enough blast muffles every other sound for a while, with ringing ears. |

**Animal Suffering**

| Setting | Default | What it does |
|---|---|---|
| Suffering | Medium | Screams, trembling, death throes and herd panic, separate from Gore Level. Off disables it. |
| Scream Volume | 100% | Also follows the Friendly Creatures volume. |
| Max Screams | 8 | Sounds playing at once; background whimpers are dropped first. |
| Herd Panic | On | Animals near a slaughter tremble and bellow. |
| Personalities | On | Every animal has its own voice, nerve and way of dying. |
| Ecology | On | Animals remember killing for the session and react by role: prey, herds, mothers, predators, flies. |
| Grief | 600 s | How long a mother grieves for her young (and a young animal for its mother), at Medium suffering. 0 turns it off. |
| Death Throes | Off | Off: the vanilla death, made gory. On: the death throes described above. |
| Chicken Deaths | On | Chickens flap themselves to death on the ground. |
| Death Launch | 100% | How far the killing blow moves a body: at 100% by the blow's momentum over the body's weight. 0 turns it off. |
| Red Death | On | Dying bodies stay red until they are gone, like the vanilla death. |
| Death Pop / Death Pop Chance | On / 5% | Some bodies burst into head, limbs and scraps when they finally go. |

**Bodies**

| Setting | Default | What it does |
|---|---|---|
| Keep Bodies | On | Needs the mod on the server: bodies stay until cleaned up or butchered apart. |
| Most Kept Bodies | 64 | Kept bodies per dimension; when another falls, the oldest goes up in smoke. |
| Body Lingers | 10 s | How long a body stays after death when the server does not keep bodies. |
| Bodies Slide Down | On | A body on stairs, a ledge or a slope slides and tumbles down until it lies flat. |
| Wading Through Bodies | 35% | How much each body you walk through slows you. 0 turns it off. |
| Identify Remains | On | Look at a piece of a body and its name shows over the hotbar. |
| Pieces React to Heat | On | Organs, scraps and limbs cook, char, crumble and rinse depending on where they lie. |
| Bodies Rot | On | Bodies and severed pieces rot by the day. Drawn on Gore Level Full only. |
| Rot Speed | 1x | 1x counts one day of decay per Minecraft day; up to 100x. |

**Fire**

| Setting | Default | What it does |
|---|---|---|
| Burnt Bodies | On | Animals on fire char and stay charred, alive or dead. |
| Burning Bodies | On | Dead bodies burn where they lie, on their own fat for hours, and to the bone while a fire goes on under them. |
| Burning Speed | 1x | How fast fire and heat work, times real time (up to 1,000x). At 1x a loose piece heats and a body burns in real time: a sheep on a campfire takes about four hours to burn to the bone. |
| Burning People | On | Players on fire burn down layer by layer, skin to fat to muscle to bone. |
| Burning Mobs Too | Off | Zombies, piglins and other humanoid mobs burn the same way. |
| Burning Animals | On | Sheep, pigs and cows burn through their own anatomy. |
| Burning Bodies Spread Fire | On | Needs the mod on the server: burning animals and bodies light vanilla fire. |

**Cobble Tank (Server)**: shown only with the Cobble Tank installed, read from the server's `config/cobbletank.json`.
The Cobble Tank's own settings screen in Mod Menu shows the same options.

| Setting | Default | What it does |
|---|---|---|
| Cobble Tank Breaks Glass | On | A bursting tank breaks glass and blows wooden doors, trapdoors and gates open. |
| Cobble Tank Volume / Pressure | 600 L / 10,000 psi | Size and pressure of a newly placed tank (a game preset). Placed tanks keep theirs. |
| Tank Heat-Up Time | 12 s | How fast fire heats and weakens a tank's shell. |
| Tank Blast Wave Coupling | 35% | Share of the stored energy that goes into the blast wave (a gameplay choice). |
| Tank Fragment Paths / Tank Fragment Range | 192 / 48 blocks | How many casing fragments a burst traces, and how far they fly. More can hit more targets. |

**Performance**

| Setting | Default | What it does |
|---|---|---|
| Fluid Cells/Tick | 64 | Fluid simulation budget per tick. Lower it on a weak CPU. |
| Max Droplets | 600 | Cap on flying droplets. |
| Max Flesh Pieces | 3000 | Cap on small pieces of flesh and bone. The oldest go first. |
| Max Feathers | 1500 | Cap on loose feathers. |

**Experimental**

| Setting | Default | What it does |
|---|---|---|
| Ragdoll Physics | Off | Jointed ragdolls for dead bodies. |
| Ragdolls Bend at the Knee | Off | Ragdolls also bend at knees, hocks and elbows. |
| Show Ragdoll Segments | Off | Debug view of ragdoll boxes and joints. |
| 2x2 TNT Vessel / Vessel Volume / Vessel Pressure | Off / 200 L / 10,000 psi | An older client-side effect: a lit 2x2 square of TNT bursts like a pressure vessel. |

**Extras**

| Setting | Default | What it does |
|---|---|---|
| Inventory Sorting | On | Sort buttons on chests and your inventory (see Extras). |

**Only in `config/fluidgore.json`:**
- `sufferingAnimals`: which animals scream and get death throes (farm animals, horses, llamas, camels, rabbits, wolves,
  foxes, cats). Delete the entry to restore the defaults.
- `boneEntities`: bony mobs that crack instead of bleeding (skeletons, strays, wither skeletons, bogged, parched,
  skeleton horses).
- `bloodlessEntities`: entities that never bleed (golems, armor stands, blazes, ...).
- `bladedItems`: what counts as a blade, as item ids (`minecraft:iron_sword`) or tags (`#minecraft:swords`). Default:
  all swords and axes.
- `cleaningItems`: what scrubs blood (sponge, wet sponge, brush).
- `heavyHitDamage` (6.0): a non-lethal hit this strong can cut a part off a mob, which then keeps walking without it.

## How it works
- **No server needed.** A vanilla server already sends a damage event (who hit whom) and every entity's health. The
  mod pairs the two to detect each hit. When you swing, it records where your aim met the model at that moment, since
  the damage packet arrives a tick later, after knockback has moved the legs. Another player's swing is traced along
  where the server says they are looking.
- **Hit zones.** The ray is tested against the cubes of the entity's own model, posed as it is drawn that frame. That
  works for any mob built from model parts, modded ones included.
- **Wounds** are stored in each model part's own space and drawn right after the model, inside the same part
  transforms, so they follow the animation for free.
- **Fluid.** Each block of space is cut into 8 by 8 sub-cells, each with its own floor height and its own depth of
  blood in millimetres. A sub-cell passes blood to any neighbour whose surface is lower, within a fixed per-tick
  budget, so the amount is always conserved. The outline is drawn between wet and dry sub-cells, in pixels on the
  block-texture grid or as a clean line. Splats are cut into pieces that sit on the real surface heights of stairs
  and slabs.
- **Bodies** are small physics systems with gravity, block collision, toppling, springy joints and weight from body
  size. They keep going after the server has removed the entity.
- **The server half** is kept small. The server keeps bodies, reports hits and relays what players did ("this player
  stood here, looked there and cut with this item"). Each client works out the gore from that. Every packet is checked
  as if it were hostile, and actions are rate-limited per player. Manual cleaning needs a cleaning tool at ordinary
  reach.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for a map of the code.

## Building from source
You need **JDK 25**.

```
./gradlew build              # build/libs/fluidgore-<version>.jar
./gradlew runClient          # development client
./gradlew runClientGameTest  # automated in-game test, singleplayer and dedicated server
```

The game test plays through the mod and saves screenshots to `build/run/clientGameTest/screenshots`. Textures are
generated, not drawn by hand. See [CONTRIBUTING.md](CONTRIBUTING.md) for the project rules, the test options and the
generators.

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
- Heat goes through a loose piece as through a slab of its tissue, heated alike on both faces, six layers deep. Its
  density, specific heat and conductivity come from what it is made of (models fitted from -40 to 150 °C, kept at their
  150 °C values above that); its conductivity comes out 7-32% above what was measured in lamb and in beef fat, and a
  dried layer conducts as the solid tissue left, with no pores where its water was. A lung and a tuft of wool conduct as
  if they had no air in them. A piece is as thick as it is drawn, but for hide, which for every animal is a Romney ewe's
  mid-back skin, 2.9 mm. How much of the flames' heat a surface takes is its long-wave infrared emissivity, though a
  fire's heat lies at shorter waves: human skin's 0.972 for every raw tissue, char's 0.85, and mammal fur's 0.86 for
  wool, hoof and horn. Still air is taken at one temperature, and water at 12 °C, set by hand. The fires beside a piece
  are counted within two blocks across and one up or down, each as a point never nearer than half a metre, and lava
  beside a piece as a fire block. Cooking and char follow the surface's temperature at once, without time at it, and
  char goes straight from 237 °C to 318 °C, the source's peaks of mass lost, not of colour. Burning fat goes at the rate
  a pool of lard burns down (4 mm a minute), whatever share of the piece is fat. How fast molten fat runs out, water
  soaks back in and loose blood sets, how dry a surface must be to catch, and what gut, cud, horn, wool and an
  unanalysed organ are made of are set by hand.
- A body's own fire burns at the rate measured on a 95 kg pig carcass (1.5 g a second) and goes out with half of the
  body left, as one pig burnt out on its own did (DeHaan and others). How the rate goes with size was not measured: it
  is taken to go with the body's surface, its weight to the two thirds. A fire under a body burns it away at the heat
  an open wood fire spends on a kilogram of carcass (five times its weight in dry wood, Yerman and others). Lava, in
  which no carcass has been burnt, does it as a fire block's flames do.
- Every body's hide is a sheep's, 2.9 mm thick, over the subcutaneous fat of the sheet spread over its skin. It splits
  when it has charred through to its back: in a fire's 900 °C flames that takes a minute and a half, sooner than the
  several minutes to a quarter of an hour bodies took in the fires that were watched, which did not engulf them as a
  fire block's flames do. A body burnt to the bone is drawn as a skeleton; a real one keeps some charred flesh.
- A fleece is 8.3 cm deep, the game's fleece at the ewe's scale, as dense as a Merino's mid-side fleece, and insulates
  at 1.5 clo a centimetre, as fleece was measured in still air on a model sheep; on live sheep it was measured at as
  little as 0.6. In flames it burns away from the outside at the heat loose wool gave in a cone calorimeter at the heat
  reaching it: the peak of the burn, so it goes faster than it would. In flames it takes the rate measured at 75
  kW/m2, the most tested, and it does not burn at all under the 25 kW/m2 tested least, so beside a fire it only
  insulates. The fat under a hide is the sheet's subcutaneous fat spread evenly over a sheep's skin area for its
  weight, about 6 mm; its inner face takes no heat. Every animal has
  the sheep's share of bone and a sheep's skin area for its weight. A body takes the heat of still air as a sphere of
  its weight in water would. The whole of a fire's heat counts against a body on it, and Yerman's "at least five
  times" is taken as five. Bare bones in a fire take its colour over the two and a half hours sheep bone was held at
  each heat for the colours, set by hand: the source gives no rate.
- Pieces touch as the boxes they are drawn in, turned to the world's axes, so a long piece lying across another stands
  a little off it. How far they bounce off each other is set by hand: no one has measured a loose piece of tissue
  bounce, nor below what speed they stop bouncing. Their sliding is pleura on pleura (rabbit), wet and blotted dry,
  for every tissue, and how wet a piece is is its water all through, not its surface's. How soft a tissue is was
  measured within hours or days of slaughter, nearly all pig, by compression (liver, kidney, muscle, fat),
  elastography (heart) and indentation (lung, skin): liver, kidney, heart, muscle, fat, deflated lung and skin; the
  spleen is taken as the liver, and the tissues no one has measured, with bone, horn and wool, do not sag. How fast a
  piece sags to its load, and that it is squeezed to no less than 40% of its height, are set by hand. A sheep's organ,
  bone or limb weighs its share of the part of the data sheet it belongs to, by the room it is drawn with among that
  part's pieces; the pieces of a whole ewe come to 36.1 kg of her 49.0, because the fat between the muscles, what is
  in the gut, the blood let at slaughter and the muscles the anatomy does not name are in no piece. A piece is drawn
  bigger than it weighs (a liver of 0.495 kg takes the room of 0.94 L), so it sags less than one its true size would.
  A ram's and a lamb's pieces are weighed as the ewe's (the lamb's at 15%), and what only they have, wool, a scrap of
  plain tissue and every other animal's piece weigh what their drawn box would full of their tissue: a scrap about
  what it is drawn as, a whole organ or a limb many times too much. In a heap of more than 24 pieces to a half-block,
  the pieces past the 24th are not checked against the others and can lie inside them. In water and lava nothing
  rides on a piece that is afloat or sinking: the two part sideways, at up to a metre a second in lava as in water,
  set by hand, and a piece that sinks can pass through one that floats on its way down.
- Lava is a pahoehoe flow's bulk, 2000 kg/m3 with its bubbles, and as thick as smooth pahoehoe, the middle of 600 to
  1,500 Pa s; it has no crust and flows at the game's own speed for lava in the Overworld, the Nether's too. A body
  floats in it as it would unburnt, however much of it has burnt away. Its heat reaches a body as a fire's flames do,
  over the whole of it: the melt touching the part under is not counted apart. The rind of chilled lava that forms
  where it touches something cold (no more than 5 mm on a tree, Biren and others) is under a tenth of a pixel and not
  drawn.
- A body's fleece and hide burn as one layer over the whole body, so a fleeced sheep's face and legs, which have no
  fleece, char as late as the hide under its fleece. The outside of a fleece is drawn charred black once a tenth of it
  has burnt, set by hand.
- A blast sizes the pieces of a body wall by the energy balance of a liquid torn apart (Kipp, Grady and Swegle), with
  the toughness of pig skin, fat and muscle torn slowly (at up to 10 mm a second): no sheep figure was found, and none
  at a blast's speed. A piece of the wall is sized by the tissue of the patch in it that took the most, not by all the
  layers it holds. How fast the wall is pulled apart comes from the speeds the blast throws its patches at, so a sheep
  on a block of TNT still loses the far side of its trunk in slabs up to about a metre across, where a pig on a charge
  was left with nothing bigger than its head (Carmona). Air slows a piece as a tumbling steel
  fragment's drag (0.82, McCleskey) on the room its weight takes.
- Burnt bone takes the colour sheep bone had after two and a half hours at the hottest temperature it has reached, in
  the air or buried in sand; how long it was held there does not count. The bones under a body burning on its own fat
  reach 500 °C, from one burning carcass (a dog's, on a wood fire) reported second-hand, and the most sheltered lag
  100 °C behind; a skeleton's bare bones in a fire are heated towards 800 °C, the middle of what glowing embers reach,
  and a loose bone towards the flames' 900 °C. Every animal's bone is coloured as a sheep's.
- Every animal's pieces are made of the sheep's tissues, and those were analysed in lamb (the lean, the fat and the
  organs), in Romney ewes (the skin) and in slaughtered sheep of no stated breed (the bone), not in the sheet's Merino
  ewe. Bone and lungs take only their water and fat from it: how heavy a bone is for its size, and how light a lung,
  are set by hand. The fat round the kidneys is taken as the fat cut off a carcase (from under the skin and between
  the muscles), as no analysis of it was found. How heavy a tissue is and how fast heat gets in are worked out at room
  temperature (20 °C) and kept at every temperature. Every tissue cooks as lamb muscle does (by how much of its
  myoglobin is denatured), from the temperature at which beef's muscle proteins begin to set. Fat catches at the fire
  point of tallow and the autoignition point of lard, as no figure for mutton fat was found; wool catches at 570 °C
  whether a flame is put to it or not, as its source does not say which. How the other tissues catch fire, their
  colour cooked, how pieces bounce, a magma block's heat, glands, eyes and the gut are set by hand.
- A sheep's head is at its own scale, about half the body's centimetres to a pixel: the vanilla head is drawn big for
  the body, so the skull inside it is a real skull in a head twice as large as it should be, and the muzzle is
  squashed harder than the braincase. The eyes inside the head lie on its sides where a sheep's are, further back than
  the eyes painted on the front of the vanilla face.
- How fast blows deepen a wound, how long a wound runs, that a blade which kills or lands heavily takes off the part it
  struck, and how many parts a killing blade takes when the spot is not known (up to five) are tuned numbers, not
  measured ones. They are the same at every Gore Level.
- On a Gore Level below Full a wound is drawn as a shallower wound of the stock kind (a gash, or open meat), which
  can cover more skin than the cut it stands for. What the wound reached still answers: a rumen cut on Low spills its
  cud from what is drawn as a gash. A body bloated with rot floats on every level, and is drawn fresh below Full.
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
- The vanilla model's blocks can push into one another as a body moves: a stuck animal's head arched back sinks into
  its chest. A cut that ends up inside another block bleeds from the nearest clear skin on its own side, up to 4
  pixels from the cut.
- In a tightly packed herd the crosshair stops at the nearest animal's box, so the legs of the ones behind it cannot
  be picked out.
- Ragdoll Physics is experimental. A kept body's fall is played out in one player's game; another player's ragdoll
  can take a slightly different path down and is then drawn over to where the body came to rest.
- Not yet tested on a public server with anti-cheat plugins that hide health.

## License

[MIT](LICENSE)
