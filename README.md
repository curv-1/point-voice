# Point Voice

Voice chat over the normal Minecraft connection (no UDP port, so it also works behind a
TCP-only proxy). The server side is part of the Point plugin; without it these mods stay quiet.

| Folder | Minecraft | Build |
|---|---|---|
| `forge-1.7.10` | Forge 1.7.10 | RetroFuturaGradle, Gradle 9.9, `gradle build` on JDK 25 |
| `forge-1.8.9` | Forge 1.8.9 | Essential Loom, Gradle 7.4.2, `gradle build` on JDK 17 |
| `ornithe-1.8.9` | Ornithe 1.8.9 | Ploceus, Gradle 9.7.1, `gradle build` on JDK 25 |

Jars appear in each folder's `build/libs` (use the one without `-dev`).
`core` is the code all three share; `PROTOCOL.md` describes what goes over the wire.

Default keys: `V` talk, `B` voice menu, `M` mute. Whisper and "voice off" are unbound.

Features: device choice, volumes per player, push to talk or voice detection, a simple noise
filter, microphone test, proximity voice, groups with passwords, whisper, speaker indicators.

`libs/concentus-1.0.2.jar` is [Concentus](https://github.com/lostromb/concentus), a Java
implementation of Opus, under its own BSD-style license.
