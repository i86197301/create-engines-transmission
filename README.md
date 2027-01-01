# Create: Engines & Transmission

An addon for Create and **Create: Electro Energetics**: diesel engines with real electric starters, and trolleybuses that run from an overhead line. Minecraft 1.21.1, NeoForge.

## Download

<!-- A new version: copy the first <td>…</td>, put it in front and change the version everywhere in it. The links work once a release with that tag and that jar is published. -->
<table>
  <tr>
    <td align="center" width="300">
      <img src="src/main/resources/create_engines_transmission_icon.png" width="96" alt=""><br>
      <b>0.4.1-beta</b><br>
      Minecraft 1.21.1 · NeoForge<br><br>
      <a href="../../releases/download/v0.4.1-beta/create_engines_transmission-0.4.1-beta.jar"><img src="docs/download.svg" alt="Download 0.4.1-beta"></a><br>
      <a href="../../releases/tag/v0.4.1-beta">What is new</a>
    </td>
    <td align="center" width="300">
      <img src="src/main/resources/create_engines_transmission_icon.png" width="96" alt=""><br>
      <b>0.4.0-beta</b><br>
      Minecraft 1.21.1 · NeoForge<br><br>
      <a href="../../releases/download/v0.4.0-beta/create_engines_transmission-0.4.0-beta.jar"><img src="docs/download.svg" alt="Download 0.4.0-beta"></a><br>
      <a href="../../releases/tag/v0.4.0-beta">What is new</a>
    </td>
    <td align="center" width="200">
      <b>All versions</b><br><br>
      <a href="../../releases">Open the list</a>
    </td>
  </tr>
</table>

Put the file into your `mods` folder, on both the client and the server. You do not have to build anything yourself. **This is a beta version: keep a copy of your world.**

> [!WARNING]
> Make a backup of your world before you update.
> - **From 0.4.0 to 0.4.1:** big engines and generators get weaker, see [what is new](../../releases/tag/v0.4.1-beta).
> - **From 0.3.1:** the update can break what you have already built. Read [what was new in 0.4.0](../../releases/tag/v0.4.0-beta) first. Do not open a world saved with 0.4.0 or newer in 0.3.1 again.

You also need:

| Mod | Version |
|---|---|
| [Create](https://www.curseforge.com/minecraft/mc-mods/create) | 6.0.7 or newer (tested with 6.0.10) |
| [Create: Electro Energetics](https://www.curseforge.com/minecraft/mc-mods/create-electro-energetics) | 1.1.4 or newer |
| **A mod that makes fuel**, one of these or both: | |
| [Create: Diesel Generators](https://www.curseforge.com/minecraft/mc-mods/create-diesel-generators) | 1.3.16 or newer |
| [Create: Petrochem](https://www.curseforge.com/minecraft/mc-mods/create-petrochem) | any for 1.21.1 |
| [Create Aeronautics](https://www.curseforge.com/minecraft/mc-mods/create-aeronautics) | optional, 1.3.3 or newer |

![A trolleybus under the overhead line](docs/trolleybus.png)

## What it adds

- **63 diesel engines**: inline (I), V, W and boxer (B), from 2 to 24 cylinders, in a small, a locomotive and an industrial size, started for real with a key and an electric starter.
- **Turbines** Mk. I to III for every engine, up to +50% power.
- **A rotation of its own**: a reducer turns 1 turn of Create into 60 turns of the mod, up to 15,360 RPM.
- **Generators**: a compact block, and one that you build from shafts, magnets and coils, up to 61,440 V.
- An impulse magnetizer that charges alloys for the better magnets with the energy of high voltage capacitors.
- **A control desk** where you put every instrument where you want it: levers, pedals, a steering wheel, a reverser, a parking brake and working gauges.
- **Trolley poles and an overhead line** with curves, crossings and switches.
- Accumulators from 48 to 1536 V, energy meters and folding doors.
- With Create Aeronautics: wheel mounts that steer and wheel mounts with electric motors, so **the trolleybus really drives**.
- A guide book with 18 chapters, and an advancement tab that leads you from the first engine to a trolleybus.

![The driver's cab](docs/cab.png)

## License

LGPL-3.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE). You may use and change this code, but a changed version that you give to others must stay open under the same license.

## How to build it yourself

Only for those who want to change the code.

1. Install Java 21 (JDK).
2. Make a folder `libs` next to this file and put these jars into it. They are only needed to compile and do not get into the mod:
   - `create-1.21.1-6.0.10.jar`
   - `createdieselgenerators-1.21.1-1.3.16.jar`
   - `electroenergetics-1.21.1-1.1.4.jar`
   - `sable-neoforge-1.21.1-2.0.7.jar`
   - from `META-INF/jarjar` inside the Create jar: `flywheel-neoforge-1.21.1-1.0.6.jar`, `ponder-neoforge-1.0.82+mc1.21.1.jar`, `Registrate-MC1.21-1.3.0+67.jar`
   - from `META-INF/jarjar` inside the Create Aeronautics jar (1.3.3): `dev.ryanhcode.offroad.offroad-neoforge-1.21.1-1.3.3.jar`, `dev.simulated_team.simulated.simulated-neoforge-1.21.1-1.3.3.jar`
   - from `META-INF/jarjar` inside the Sable jar: `sable-companion-common-1.21.1-1.6.0.jar`, `veil-neoforge-1.21.1-4.6.0.jar`
3. Run `gradlew build`. The finished mod appears in `build/libs`.
