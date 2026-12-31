# Building Cinematic Weapon Wheel

The shared Java and shader sources live in `src/main`; Stonecutter 0.10.1 selects version-specific sources and resources for each project described by [versions/](versions/). `legacy-neoforge-runner` is a compiler adapter only. It consumes the shared source projection, not a second maintained mod. Use JDK 17 for Minecraft 1.20.1–1.20.4, JDK 21 for 1.20.6–1.21.11, and JDK 25 for 26.x. Use the included Gradle 9.9.4 wrapper for the main build. The legacy NeoForge 1.20.2 adapter invokes Gradle 8.10.2 with NeoGradle 7.0.116 under a separate Java 17 installation.

## Public dependency sources

- [Minecraft official launcher](https://www.minecraft.net/en-us/download) and [official version manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json)
- [Minecraft libraries](https://libraries.minecraft.net/)
- [Fabric Loader & API official Maven](https://maven.fabricmc.net/) / [Fabric](https://fabricmc.net/)
- [NeoForge releases](https://maven.neoforged.net/releases/) / [NeoForge](https://neoforged.net/)
- [Forge Maven](https://maven.minecraftforge.net/) / [Forge](https://files.minecraftforge.net/)
- [Iris official releases](https://github.com/IrisShaders/Iris/releases) / [Iris project](https://irisshaders.dev/)
- [Gradle](https://gradle.org/) and [Stonecutter](https://stonecutter.kikugie.dev/)

Do not redistribute the game or dependency jars. Install or obtain them from official sources on your own machine in accordance with their licenses.

## 1. Compile-only Iris

The maintained optional Iris integration imports Iris API and implementation types. Do not remove those mixins to make compilation pass. The verified production builds used the following compile-only files, grouped by the Minecraft Java era. They are not part of the mod distribution, and are not required to run the wheel without Iris. These are compile inputs rather than a claim that these particular Iris builds are runtime-compatible with all targets.

| Target Java | Exact input | SHA-256 |
|---|---|---|
| 17 | `iris-1.7.2+mc1.20.4.jar` | `5b12311dabb23392153e1c0871b694db40d0cae0be2fd20af21fbca90eb9408c` |
| 21 | `iris-fabric-1.9.7+mc1.21.10.jar` | `2b207f51cd91f2b4928597e80f90346dec4821772d8df008d0a6b42971add7ea` |
| 25 | `iris-fabric-1.12.4-mc26.4.jar` | `e9110a5cff5a9529d022bf94e36a9fdcb531fea31d7c647147a480ed40eebc45` |

Place them in the ignored `.local-deps/iris/` directory, or supply a local path via `-PcwIrisJar17=/path/to/file.jar`, `-PcwIrisJar21=...` or `-PcwIrisJar25=...`. Gradle validates size where pinned and cryptographic hashes before using them. Do not add a proxy or credential to the tracked `gradle.properties`; configure any network proxy in your own Gradle user-home properties or environment.

## 2. Normal Stonecutter targets

Use one target at a time on a memory-limited host, with Gradle configuration-on-demand. For example:

```sh
./gradlew --configure-on-demand --no-parallel --max-workers=1 -I gradle/production-dependency-pins.gradle :1.21.1-fabric:build
./gradlew --configure-on-demand --no-parallel --max-workers=1 -I gradle/production-dependency-pins.gradle :1.21.10-neoforge:build
./gradlew --configure-on-demand --no-parallel --max-workers=1 -I gradle/production-dependency-pins.gradle :1.20.1-forge:build
```

Windows: use `gradlew.bat` with the same arguments. The init script contains only the eight tested target-scoped resolutions for dynamic Log4j requests in NeoForm's build graph. It does not bundle Log4j or change the actual mod classes. The checked task `verifyReleaseArtifact` tests Java class versions, dependency metadata, actual mixin annotations and compatibility target manifest. Artifact staging goes into `build/release/`. For a single isolated target, `:target:stageProductionCandidate` runs that target's actual compilation/package/artifact verification without selecting unrelated targets through the ordered `build` graph.

Stonecutter logical targets `26.1-fabric`/`26.1-neoforge` actually produce Minecraft 26.1.2; logical `26.4-*` actually produces 26.4.1. Do not relabel their artifacts as 26.1 or 26.4.

## 3. Six additional exact patch targets (26.1, 26.1.1, 26.4)

These are deliberately separate exact Java compile adapters for pre-existing un-obfuscated patch interfaces. The [compile-locks/](compile-locks/) manifests contain the exact names, sizes and SHA-256 hashes of the originally verified inputs, plus dependency source descriptions and available Maven coordinates. They contain no private drive paths or game binaries. Local inputs must be placed into `.local-deps/exact/<node>/` under their lock names. Alternatively set `-PcwExactInputsRoot=/local/compile/inputs` with that same per-node layout.

Obtain the exact official Minecraft client, named runtime libraries and loader/API from the sources above. Fabric inputs include nested Fabric API modules; NeoForge inputs include the exact official client-patched result and libraries **produced by the NeoForge installer**, not a substitute vanilla jar. Some original locks include Windows native library JARs even though this Java-only task does not start the game; their names/hashes are retained so the exact input contract is not weakened. No Minecraft sound asset downloads are part of these compile locks.

The optional Python 3 helper validates developer-provided directories, the exact Fabric API nested JARs and named input hashes, then copies only matching input files into the ignored local folder. It does not download or distribute them, alter the original installation, or substitute another patch. Start without `--apply` for a dry run.

```sh
python tools/prepare_exact_inputs.py 26.1-exact-fabric --search /local/official-game --search /local/official-libraries --search /local/iris --fabric-api /local/fabric-api-0.145.1+26.1.jar
python tools/prepare_exact_inputs.py 26.1-exact-fabric --search /local/official-game --search /local/official-libraries --search /local/iris --fabric-api /local/fabric-api-0.145.1+26.1.jar --apply
./gradlew --configure-on-demand --no-parallel --max-workers=1 :26.1-exact-fabric:build
```

A missing/mismatched input fails closed. The 1.0.1 [official NeoForge regeneration receipt](docs/exact-neoforge-regeneration-1.0.1.md) records three additional, specifically verified raw SHA-256 values for the same official patched-client payloads. The original raw SHA-256 values remain pinned. For those three additional bytes only, both their exact raw SHA-256 and the canonical digest of every uncompressed ZIP entry must match; all other locks remain byte-for-byte pinned. Any other generated output still fails until independently verified and explicitly added. Do not bypass validation.

## 4. NeoForge 1.20.2 legacy compiler

This target uses the exact old NeoForge 20.2.93 API. Prepare an isolated Gradle home rather than reusing the normal Gradle installation. The old compiler's proven warm dependency cache is not bundled or needed for other targets. To prepare a new isolated environment, the original adapter retains the ordinary official NeoGradle userdev dependency path; the staging copy adds an explicit option for online first-time dependency generation. That cold setup is not yet tested and may be slow/memory-intensive. Do not attempt it while another high-memory application is running.

```sh
export CW_QA_LEGACY_BUILD_ALLOWED=1
export CW_QA_LEGACY_JAVA17_HOME=/path/to/jdk17
export CW_QA_LEGACY_GRADLE_HOME=/path/to/isolated-legacy-gradle-home
export CW_QA_IRIS_JAR=/path/to/iris-1.7.2+mc1.20.4.jar
export CW_LEGACY_ALLOW_ONLINE=1  # explicit cold setup; omit for cache-only/offline
./gradlew --configure-on-demand --no-parallel --max-workers=1 :1.20.2-neoforge:build
```

PowerShell equivalent: set each environment variable through `$env:NAME='value'` and run `gradlew.bat`. The optional verification receipt `CW_QA_LEGACY_CACHE_MANIFEST` can point to an existing exact-provenance cache within that isolated directory; it is not a public dependency. The private receipt format retains older checks as an optional original cache path. A new developer does not need private logs or the retired stand-alone 1.20.2 source tree. The tested original 1.20.2 production build used a pre-verified warm cache; the new cold setup path must be verified before claiming reproducible build support.

## Reproducibility status

The production predecessor completed 36 fresh artifact builds in a known, verified environment. The current shared-source candidate retains its Java, shaders and normal resources, and takes no upstream dependencies from private disks. It parameterizes external file inputs and retains exact SHA checks. Shared resources include the original project's MIT notice and the retained upstream template CC0 legal code for future package builds. No new full compiler run or GUI test has been performed for these public-source portability edits. Dependencies acquired through private original build/cache helpers may still require the documented official setup on a clean host. This is not yet a claim that a brand-new clone can complete all 36 builds unattended or offline.
