![Ultima Ratio](docs/logo_title.png)

# [SBW] Ultima Ratio

[Superb Warfare](https://modrinth.com/mod/superb-warfare) addon of modern French and allied equipment: CAESAR howitzer, SAMP/T air-defence battery, HADES, Leclerc XLR, Griffon, Serval, VAB, Rafale, Tigre, A400M Atlas, VSR700 and MQ-9 Reaper drones, radars and more.

## Branches

Each branch targets one Minecraft + Superb Warfare version:

| Branch | Minecraft | Loader | Superb Warfare |
|---|---|---|---|
| `1.20.1-sbw-0.8.9.2` (default) | 1.20.1 | Forge 47 | 0.8.9.x |
| `1.21.1-sbw-0.8.9.2` | 1.21.1 | NeoForge 21.1 | 0.8.9.2 (port in progress) |
| `1.20.1-sbw-0.8.10` | 1.20.1 | Forge 47 | 0.8.10 (test build) |

Base your work and pull requests on the branch of the version you target.

## Requirements (1.20.1)

- Minecraft 1.20.1, Forge 47.x
- Superb Warfare 0.8.9 or newer
- Kotlin for Forge 4.11+
- GeckoLib 4.4.6+
- Simple Bedrock Model 2.5.1+

## Building

Needs JDK 17.

```
./gradlew build      # jar in build/libs/
./gradlew runClient  # dev client with the dependencies loaded
```

All dependencies are downloaded by Gradle, except `libs/simplebedrockmodel-2.5.1.jar` and `libs/mae-1.1.4.jar`, which are in the repository.

`tools/` holds the Python scripts used to import Blockbench models (they rewrite the normals of `poly_mesh` bones) and to work on textures. See `docs/GUIDE-TEXTURES.md` for the texture palettes.

## License

GPL-3.0, see [LICENSE](LICENSE).
