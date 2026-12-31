# Official NeoForge patched-client regeneration receipt (1.0.1)

The original production compile-lock files were checked on the original Windows build: the three raw SHA-256 values exactly matched the published-source compile locks. On a clean Linux build computer the exact official NeoForge installer for each version was checked against its official Maven SHA-1 and independently hashed with SHA-256. Each official vanilla client was checked against Mojang's version manifest SHA-1/size and independently SHA-256 hashed. The original installer dependencies were staged from official sources; the official headless installer was invoked as `java -jar <exact installer> --offline --installClient <isolated directory>`. All three client-patch installations exited 0. No Minecraft audio assets or private game jars were transferred.

The regenerated ZIP raw SHA-256 values differ from the original Windows raw SHA-256 values, but the raw file sizes match. The original Windows archive inventory was independently compared with every entry from the regenerated official files: original order, names, uncompressed byte counts and SHA-256 of uncompressed data. 96,338/96,338 entries matched, zero missing/extra/content/order mismatches and zero duplicate entry names; all three regenerated ZIP CRC checks passed. The other 310/313 NeoForge exact compile input hashes matched the original locks without changes.

Only the three exact new raw SHA-256 values below are added to the allowlist; the original raw hashes remain valid and unchanged. The additional exact raw variant is also checked using the canonical content SHA-256 over entries sorted by name: UTF-8 name, NUL, ASCII uncompressed byte count, NUL, ASCII lower-case SHA-256 of uncompressed entry data, LF. The entry count and uniqueness are checked. Unknown raw hashes fail even if the file size matches. No patch tool, loader, game class or compiler bytecode has been modified.

| Minecraft | NeoForge | Raw bytes | Original raw SHA-256 | Verified regeneration raw SHA-256 | ZIP entries | Canonical entry content SHA-256 |
|---|---|---:|---|---|---:|---|
| 26.1 | 26.1.0.19-beta | 36396701 | `80bd52e46b239d1c124d7500a57af8b95d4f482e712a8e539d00f3876c20259b` | `ad5014e0bae321a1a77994559165d6042ecd7b6ba2ee2607aa298578834de317` | 30608 | `6d39815ad886a55dc8f3b39c8bbf9f6bc91e523a9ca3dc87a3c17f4a38165f79` |
| 26.1.1 | 26.1.1.15-beta | 36399854 | `e8d824c060c6b1791006a365e6f9674eca1ca88c848fc7414a06e52c212034fd` | `e92fa2569082081012a0cd2348c6b5d3a4ada6bdb555a76fb0b61057da1e55f7` | 30608 | `9ad61a8e9e39399701044577fd2beb7118f2b2f306e78a95a64924cf3307ed56` |
| 26.4 | 26.4.0.34-beta | 40473858 | `7531051b75b4519ab123aa65496b965ac70cedfa568e213c88f5bba993c8115f` | `38f3dd8d24cd9f6143ef4cf02f5ed47f3cc2eaf92e8638a04e732ccdaeea5892` | 35122 | `71601871cf09ff05476f7bffce9d440be8644698a2eeb8117d35c2321232a79c` |

## Official installer and vanilla-client provenance

| Minecraft | Installer SHA-1 | Installer SHA-256 | Vanilla client SHA-1 | Vanilla client SHA-256 |
|---|---|---|---|---|
| 26.1 | `7d9f928b8d34fcbb1ea7bad30f6c4849bab4aef7` | `8fba9309b78ffb14a3791ed64a42b28a4bc924bb38942046949d8b0c7ebd6cc0` | `191771837687b766537a8c4607cb6fad79c533a1` | `bc6194c61566b587f196090d730698f2191170f7580adb143e4ff839939d3840` |
| 26.1.1 | `2c1372a6ec59f93937796ac54ac97000d91e272c` | `210855229fb30c2378e3734902c1d07ff62ed97ff55baac21e57f42594b7c063` | `377031a9e733ba8ab4d355959a8f6fb8eb707556` | `8c109be6177f40d10d0afd820b06542f9609597874242b96e16c5b0dc9e1fef3` |
| 26.4 | `b429e2d7a4790ecb6cf586f3a1dd31cd11f8bcb6` | `a58bccb39196b36da5faa61a60c4c4a2e5ade52474f902ad0d6559bbf9d30a10` | `4c2bf9e253762186ec9d85a4583ace96caa2a82e` | `14299f656b8cd21c26192296a43617c345479f7223e7e58b5383c90e3c459bb3` |
