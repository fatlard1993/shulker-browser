# Shulker Browser

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/shulker-browser"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

A shulker box opens where it sits, without placing it.

![A shulker box named Mining trip open on a chest screen, its torches, tools and ores above the player's inventory, the box itself still in the first hotbar slot](screenshots/browsing.jpg)

**Right-click a shulker box in your inventory** and its contents open on the screen a placed one has. Take things out, put things in, close it. The box never leaves your pack.

The same idea [Bundle Browser](https://github.com/fatlard1993/bundle-browser) has for bundles, for the container that actually gets carried around full.

## Right-click only

Only with nothing held on the pointer, and only the right button. Picking a box up is left to the left button, which already does it.

## Details worth knowing

- **Written back on every change**, not on close. A screen can end without closing (a disconnect, a crash, a server going down), and a shulker that quietly forgot the last thing you put in it is worse than one you could not open at all.
- **The box stays put while it is open.** It can't be moved until you close it, and if somebody else takes it out of the chest it sits in, its screen closes.
- **Any open screen's slots**, not only your own pack's: a box sitting in an open chest opens the same way, and stays in the chest.
- **No box inside a box.** Vanilla's rule, kept: the contents of an inner box stop being visible to anything looking at the outer one.
- **Not while what you carry is lent.** Where [Pandorical](https://github.com/fatlard1993/pandorical) knows your pack is on loan, a [PvP Dimensions](https://github.com/fatlard1993/pvp-dimensions) arena's loadout or a lesson's props, the click is refused and says why.
- **With [Chest Utils](https://github.com/fatlard1993/chest-utils) installed**, boxes open on its screen instead, and pick up the sort and tidy buttons, which a container full of somebody's overflow wants more than most do.

## For server owners

### Installing

Server-side only, with [Fabric API](https://modrinth.com/mod/fabric-api), and Pandorical is not needed: it works for any client, including an unmodified one. Singleplayer works too.

### Mods that do the same job

Easy Shulker Boxes opens a shulker box from the inventory too. Each is listed as a conflict in this mod's manifest, so the loader says so at startup.

### Development

Installing and the map of the source are in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
