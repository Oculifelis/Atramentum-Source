# Atramentum

Atramentum is a NeoForge 26.1.2 mod about the memory of places. Battles, storms, fires, harvests and nights of sleep
leave faint traces in the blocks where they happened. Traces fade over time unless the same thing keeps happening there.

**Data driven.** Trace kinds, the events that write them, how fast each kind fades, words and their parts of speech,
and every sentence the Codex can speak are datapack JSON. Packs can add new kinds of memory, new words and new
sentences without code.

## How it works

- **Reading Glass.** Worn in a Curios slot, it shows traces as ink glyphs in the world. Jade names the trace under the crosshair.
- **Stylus and Blank Vellum.** Scrape a trace onto vellum. The page keeps the trace's strongest kind and its depth
  (four depths, from Faint to the strongest), and the trace is gone from that spot.
- **Codex.** Bind a Verb page and a Noun page into the Codex, worn in its own slot. A valid sentence acts. An invalid
  one does nothing, and the tooltip says why.
- **JEI** lists which events write which memories and every sentence the grammar knows.

## More tools
- **Ink Well, Nib and Salt-Cured Vellum.** Clear and stronger pages written with the Quill draw ink from an Ink Well within 4 blocks. A Nib halves the cost. Water fades written places four times faster unless the page was lifted onto Salt-Cured Vellum.
- Blotting Sand dries a page held in the other hand. Swapping a dried page halves the Ink Fatigue.
- Ash Ink lasts longer near a campfire or lit furnace and writes the day on each page. The Warm word keeps the holder from freezing in powder snow and gives Regeneration on stepping out. With a noun, Warm sets those creatures alight in cold biomes.
- Rubbing Wax lifts a Faint page from stone bricks, bookshelves, bells, anvils and mossy cobblestone onto Blank Vellum.
- Salt Mordant makes a page keep its tier when it fades.
- Stitched Folio holds one noun page, then stitches a second into a single waterproof page that names both creature types, at the lower tier.
- Etching Acid etches a page onto stone or glass permanently, at half the reach.
- Shadow Ink writes only at night and lasts twice as long.
- The Marginalia Lens reads the sentence of a held page.
- Lantern Paper writes a place on a lamp or lantern that reaches half again as far.
- The Doorstep Seal writes a small place on a door that lasts twice as long and turns back creatures of its noun.
- The Star Ledger reads the moon forecast, and the Waning word gives Night Vision.
- The Catalog Stamp marks a page with the day.
- Plaster Fresco writes a place on plaster or terracotta that lasts four times as long.
- The Menu Card writes a place on a smoker, campfire, barrel or cake. The Sate word adds Saturation to every meal, and with a noun it heals on kills of that creature type.
- The Lens Wipe clears the wear from a page.
- The Field Map names the strongest trace where the holder stands.
- The Foundry Stamp embosses a page onto metal. The Toll word slows hostiles in reach and slows what the holder hits.
- Carbon Paper makes a worn copy of a held page.
- Squid Sepia is a waterproof ink for wells and the only ink that writes under water.
- The Whisper Tube writes places that reach twice as far and last half as long.
- The Vellum Glider Patch repairs a quarter of an Elytra's durability.
- A Quill on the ground that lightning strikes turns into a reusable Lightning-Struck Quill.
- The Shipping Tag marks a page with the day and its name.
- The Guestbook lists the guests recorded nearby.
- The Codex of Concord lists the vows sworn by the holder.
- New Moon Ink lasts three times as long. Walking through a door with a Doorstep Seal leaves a Threshold trace.
- Waning Blotting Sand dries a page fully. The page binds worn and starts no Ink Fatigue.

## Requires

NeoForge 26.1.2, Fundamentum, Curios, JEI and Jade.

## Licence

LGPL-3.0-or-later. See `LICENSE` and `COPYING`.
