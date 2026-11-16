# Fluid Gore: features in full

The long version of the feature list on the [front page](../README.md). Settings are in [SETTINGS.md](SETTINGS.md).

## Wounds where you strike
Each blow is tested against the animal's actual model, not its hitbox, and lands where you aimed: a leg, the neck, the
head, the flank. Blows to the same spot deepen the wound through four layers: **bruise, gash, open meat, bone**.
Wounds are drawn on the model, so they move with every step, on living animals mid-fight and on bodies after death.
Open wounds drip, so a wounded animal leaves a trail. How deep a wound can go depends on the Gore Level.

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

## Deaths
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
- **Bodies stay and settle.** A body is thrown along the killing blow. It slides down stairs and off ledges, and it
  can still be struck, shoved and cut where it lies. Bodies that fall together come to rest side by side, against each
  other rather than through each other. Walking through a pile of bodies slows you down. One death in
  twenty ends with the body bursting apart (Death Pop).
- **Ragdoll Physics (experimental, off by default).** Dead bodies go limp, with the head, trunk and legs jointed
  within natural limits. They fold and drape over steps and edges, tumble down stairs, and stay on their side of a
  fence. A four-legged animal that dies on its side sets with its legs locked straight out from the trunk, as a
  carcass lies on a killing floor. A body carries its weight as the animal does, not as its blocks are sized: most of
  it is in the trunk, and the head and legs are light. A body that goes over an edge falls trunk first with its legs
  swinging loose, keeps its momentum and tumbles on down a slope or a flight of steps until it lies flat.
  `/gore demo tumble` shows it.

## Animals that react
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

## Blood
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

## Explosions
A blast is graded by how close each body was and how much of the blast it was exposed to. Each explosion is matched
to a charge size that reproduces vanilla's own lethal range. Each body, and each bone and organ inside it, is graded
by the blast pressure where it is. The side facing the charge comes apart first, and the body shields what is behind
it. A cow and a block of TNT:
- **On top of it:** the cow is blown apart into its own ribs, femurs, lungs, heart, liver and stomach. Every piece is
  thrown and tumbles as it flies, and the side that took the fireball is seared.
- **About 3 m away:** the legs facing the blast are torn off and the belly bursts.
- **About 5 m away:** it dies whole.
- **8 to 12 m away:** it lives, with its ears bleeding.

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
are left deaf for a while, with ringing ears. Blast gore starts at the Medium gore level and covers players too when
the blast kills them.

## Fire
- **Burnt Bodies.** Animals on fire char from seared to roasted to black and stay that way, alive or dead. Fire sears
  wounds shut.
- **Burning Bodies.** Set a dead body alight (flint and steel, a fire charge, fire, a campfire or lava) and it burns
  on its own fat down to a charred skeleton. A heavier body burns longer and smokier. Water puts it out, and blows
  knock off the char and break the bones.
- **Burning People.** Players have an inside, built at the skin's own pixel size: a layer of fat, the muscles, a
  full skeleton and the organs where they lie. Catch fire and it burns down through them pixel by pixel. Clothes and
  hair go first, then the skin blisters, chars and splits onto fat, muscle and bone. How deep it goes depends on the
  gore level and how close the fire has brought you to death, and burns heal as health comes back. Die on fire and
  the body stays and burns on to a skeleton, even after you respawn. Zombies and other humanoid mobs can burn the same
  way (Burning Mobs Too, off by default, because zombies burn every dawn).
- **Burning Animals.** Sheep, pigs and cows burn through their own anatomy: a sheep's hard white suet over dark
  mutton, a pig's soft lard over pale pork, a cow's yellow fat over red beef. A fleece hardly flames: it smoulders,
  chars and falls away in patches, sparing the skin under it for a while. Hooves and horns char but stay.

## Anatomy, remains and butchery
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
  from: [sheets/sheep.md](sheets/sheep.md).
- **Cut faces.** A blade through an organ shows its inside: a liver's parenchyma, a lung's sponge, a heart's
  chambers, a kidney's cortex and medulla.
- **Organs are objects.** A sheep's or cow's liver, lungs and kidneys come out whole. You can carry, throw, punch,
  stamp on, cut and cook them like any severed limb. Smaller scraps are bones, gut and flesh.
- **Identify Remains.** Look at a piece and its name shows over the hotbar ("Cow · right lung", "Sheep · left femur,
  charred"), so the aftermath of a scene can be read.
- **Pieces react to where they lie.** In fire a piece steams while wet, then cooks and chars, and fat burns on its own
  flame. Water puts it out and rinses the blood off. A charred piece crumbles when it falls.
- **Butchery.**
  - Right-click a dead chicken with an empty hand to pluck it, a handful at a time.
  - Take off the head, wings and legs at the joints with a blade. On a downed body, an axe that reaches the bone of a
    leg or the neck goes through it in that chop (Medium and above).
  - Cut through the carcass and it splits, and a blade on a loose piece cuts it again until it is diced.
  - A sheep comes apart into a butcher's joints (neck, shoulder, rack, loin, leg, breast and flank), then down to
    chops.
  - A blade splits a sheep's severed head down the middle, showing the skin and cheek over the bone, the skull, brain
    and tongue on the cut faces.

## Rot (Extreme only)
At the Extreme gore level a body left lying rots, and each Minecraft day counts as one day of decay:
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

## Your own injuries
- **Hits you feel.** Pixel blood is thrown across your screen from the side you were hit and runs down it. A hard blow
  knocks your view aside. Below a third of your health the screen edge goes red and your heart pounds.
- **Wounds on players.** Players get the same wounds as everything else, and those wounds heal as health comes back.
  A cut or broken leg makes you limp, a hurt arm hangs, and blood soaks into your clothes and smears your armour.
  Severed heads and limbs keep the armour they wore.

## Multiplayer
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
registries. How Fluid Gore draws fragment wounds: [fragment contacts](FRAGMENT_CONTACTS.md).
