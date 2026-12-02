# Astra Dock

Automation addon for Ad Astra on NeoForge 1.21.1. Create is not a dependency. Funnels, fluid pipes, and redstone use the normal block capabilities and neighbor signals.

## Phase 5

Name the pads, then give a rocket a schedule. A redstone launch reads the next stop and, before the rocket reaches the top of the atmosphere, places that same rocket on the destination pad. Cargo stays in it. The fuel Ad Astra spends on the launch stays spent. It does not become a lander, and it does not play the landing animation.

- Empty hand, right-click a pad: name it. Names are unique, even across planets.
- Sneak, empty hand, right-click a pad: schedule. Add names in order, such as `Moon 2` then `Earth 1`.
- Empty hand, right-click the dock: flight log for that pad. An unnamed pad shows the recent lines from every pad.
- The list is saved on that pad and copied onto the parked rocket. The rocket keeps the list, so the next dock launch continues it.
- Chat is quiet. A short line appears above the hotbar for players standing near the dock or the destination pad. Height lines are not sent.
- A full default tank is one launch. The rocket should arrive with its cargo and an empty tank. The next dock pulse says there is not enough fuel until more is piped in. Extra fuel past one launch is kept.
- The rocket is moved when it is still about 40 blocks short of the atmosphere. Ad Astra deletes an empty rocket in the same tick it crosses that line, so waiting until the line is too late.
- The rocket's chunk, and the destination chunk, are kept ticking for the trip. The route is stored in the save, so leaving the area does not cancel it.
- No schedule still explodes at atmosphere height. That is unchanged.
- If a player is riding, Ad Astra's planet screen is used instead.
- A tier 1 rocket can reach the Moon. Mars needs tier 2, Venus and Mercury need tier 3, Glacio needs tier 4. The launch is refused before fuel is spent.
- The destination pad has to be empty. If a rocket is sitting there when this one arrives, the incoming one waits below the atmosphere instead of exploding.

Phase 4 names are [v0.4.0](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.4.0). Phase 3 redstone launch is [v0.3.1](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.3.1). Phase 2 is [v0.2.1](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.2.1). Phase 1 is [v0.1.0](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.1.0).

## Place it

Put the dock within two blocks of a launch pad, beside it. Set a rocket on the center and leave it there. Once the rocket has actually launched, the dock lets go of its cargo and fuel. The countdown can still be running.

Two docks on the same pad share that rocket. Either one can start the countdown.

## Test

Pack: NeoForge 1.21.1, Ad Astra 1.16.26, Create 6.0.10, plus the dependencies those two already need.

1. Craft a Rocket Dock from six steel plates and a hopper, or take one from the Astra Dock tab.
2. Place it next to an unpowered launch pad and set a rocket on the center.
3. Point a funnel at the dock. Cargo goes into the rocket's item grid.
4. Pump Ad Astra fuel into the dock. The rocket's fuel bar fills. No buckets are used.
5. Put a lever on the dock, or run redstone dust into the dock. A lever on another block in the platform does not count, even diagonally.
6. Empty your hand and right-click the pad. Name it `Earth 1`. Name a second pad `Moon 2`. The same name is refused.
7. Sneak and right-click `Earth 1` with an empty hand. Add `Moon 2`, then `Earth 1`, and save.
8. Pulse the lever. Near the dock, the hotbar line should say `Earth 1 is heading to Moon 2`. Let it lift off. Short of the atmosphere it should appear on `Moon 2` with the cargo still inside, and the tank down by one launch. Right-click that pad's dock with an empty hand to read the log. Pipe more fuel before the return launch.

Break the dock with a pickaxe. It drops itself.

## Not in this build

- No lander, and no slow descent. The rocket is moved onto the pad.

## Build

Java 21.

```
./gradlew build
```

The mod jar is `build/libs/astra_dock-0.5.3.jar`.

A push to `main` builds the jar in GitHub Actions.
