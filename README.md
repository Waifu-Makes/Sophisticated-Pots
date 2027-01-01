# Sophisticated Pots

Forge 1.18.2 bridge between Botany Pots (and Botany Pots Tiers) and Sophisticated Storage upgrades.

Requires Botany Pots. The pot features need Sophisticated Core and Sophisticated Storage; without
them pots behave as normal.

## Use
- Right-click a pot with an upgrade, or shift-click the upgrade while the pot is open.
- An upgraded pot keeps the botany pot window: seed, soil and twelve output slots, with the upgrade
  column on the left edge and one settings tab per upgrade on the right. JEI's item list hides while
  a tab is open.
- Upgrade slots: basic and hopper 1, Elite 3, Ultra 4, Creative 5.
- The pot harvests into its slots by itself. Hopper pots push into the block below.
- Sneak + empty hand takes out stored items first, then upgrades. Breaking the pot drops everything.

## Upgrades
Stack, filter, void, compacting, smelting, smoking and blasting (basic, advanced and automatic
versions), from Sophisticated Storage only. They work as they do in a barrel. Cooking upgrades take
their fuel in their own tab.

The gear tab opens the same settings page as a barrel. A hopper pot keeps Memory slots, unless a filter upgrade
set to output says what may leave; No Sort only affects sorting. Pushing pauses while the page is open. The page has storage settings, no-sort slots, slot memory
and item display (a pot shows no item on top, so that last one has no visible effect).

## Help in game
- While you hold a wrench, upgraded hopper pots show their side colours: a square on each wall, the
  rim corners for the top and a line along the foot for the bottom.
- With JEI, looking up a tier upgrade, furnace upgrade, wrench or hopper pot gives an information page.
- With Jade, looking at a pot shows its tier and the mode of the side you look at.

## Multi-lane furnace upgrades

Elite (2 lanes), Ultra (3) and Creative (5) versions of Sophisticated Storage's auto-smelting,
auto-smoking and auto-blasting upgrades. They fit any botany pot, but not barrels or chests.
An empty input filter smelts everything; listing items limits the lanes to those.
All lanes share one fuel slot. A vanilla hopper pointing into the pot (side or top) fills it.

Recipe: the tier below in the middle (Elite starts from Storage's auto upgrade), a furnace,
smoker or blast furnace left and right, and above and below: gold ingots (Elite), diamonds
(Ultra) or netherite scrap (Creative).

## Pot tiers

Right-click any botany pot (normal or Tiers) with each upgrade in turn. Only hopper pots push items
out. An upgraded pot shows its tier colour on the rim and bottom corners. Craft one with a hopper in the
middle and four of the metal around it (netherite: two netherite ingots and two diamonds).

| Tier | Storage | Upgrade slots | Extra soil and seed pairs |
|---|---|---|---|
| Copper | 5 x 4 = 20 | 1 | 0 |
| Iron | 6 x 5 = 30 | 2 | 1 |
| Gold | 7 x 6 = 42 | 3 | 2 |
| Diamond | 9 x 6 = 54 | 4 | 3 |
| Netherite | 12 x 6 = 72 | 5 | 3 |

A pot that already has more upgrade slots (Tiers) keeps them.
Each pair grows by itself. In the world a pot with extra plants shows them all the same size, two by two. The pot window shows how far each pair has grown. The window scrolls when
it is too tall for the GUI scale. Breaking the pot drops the tier upgrades and everything in it.

## Sides, wrench and pipes

Upgraded hopper pots have a setting for each side. Change it on the side tab of the gear page, or
right-click that side with a wrench (sneak to go back): the Pot Wrench, Pipez, Mekanism, Create and
other tagged wrenches all work (item tag `sophisticatedpots:wrenches`). Craft the Pot Wrench with a
flower pot in the middle, two iron ingots in the top corners and one below.

| Side | What it does |
|---|---|
| Passive | The pot does nothing by itself; pipes and hoppers can put in soil, seeds, fuel and things to cook. |
| Input | Takes soil and seeds into empty plant slots, and items a furnace upgrade will cook (at most one stack of each). |
| Fuel | Takes fuel for the furnace upgrades. |
| Output | Gives out the stored items. |

The pot pulls from and pushes into neighbouring inventories on these sides, and pipes and hoppers
follow the same rules. A new pot has Output on the bottom. Normal pots never push or pull.

## Config

`serverconfig/sophisticatedpots-server.toml` in the world folder (or `defaultconfigs/` for new worlds)
sets each tier's columns, rows, upgrade slots and extra plants, the lanes of the furnace upgrades, and
how often and how much hopper pots transfer. Restart the world after changing it. Items that no longer fit after lowering a value are moved
to free slots or dropped at the pot.

## License

GPL-3.0-only, see [LICENSE](LICENSE).
