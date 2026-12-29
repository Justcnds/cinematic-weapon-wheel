# Third-party notices

The original Cinematic Weapon Wheel project material is licensed under MIT; see [LICENSE](LICENSE). This notice lists separate retained third-party materials and installed build inputs. The project's MIT grant does not extend to third-party works.

## Included starter template and build launcher

- [Fabric example mod](https://github.com/FabricMC/fabric-example-mod), base template originally distributed under CC0 1.0 Universal. The original root legal code is retained verbatim in [licenses/CC0-1.0-Fabric-example-template.txt](licenses/CC0-1.0-Fabric-example-template.txt). This applies to the upstream template, including its placeholder icon; the maintainer's original project code uses MIT.
- [Gradle Wrapper](https://github.com/gradle/gradle), Copyright Gradle, Inc. and contributors, Apache License 2.0. The license supplied inside the actual wrapper JAR is retained at [licenses/Gradle-wrapper-LICENSE.txt](licenses/Gradle-wrapper-LICENSE.txt). Both included Gradle wrapper executable JARs have SHA-256 `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`, the official Gradle 9.9.4 wrapper checksum (see [Gradle published checksums](https://gradle.org/release-checksums/)). They launch the respective wrapper-pinned 9.9.4 and 8.10.2 distributions.

## Dependencies (not redistributed)

Minecraft (Mojang/Microsoft), Fabric Loader and Fabric API, Minecraft Forge and NeoForge (including installer, NeoGradle and NeoForm), SpongePowered Mixin / MixinExtras, Gradle plugins and toolchain infrastructure including Stonecutter/Foojay, Iris and the game/loader dependency graph are obtained separately. Consult their official sources and associated licenses. No Minecraft binaries, original vanilla textures, audio or external-mod JARs are included in this source candidate or original verified mod JARs; the wrapper JARs are build infrastructure, not game libraries. The runtime references Minecraft's installed resources. The compatibility shim for specific NeoForge 26.4-era connection behavior is maintained as project source; no patched upstream installer or loader binaries are redistributed.

Minecraft is a trademark of Mojang Synergies AB. This project is not an official Minecraft product, and is not approved by or associated with Mojang or Microsoft. Refer to the [Minecraft EULA](https://www.minecraft.net/en-us/eula) and [Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines).
