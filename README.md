# Polygonys Detect

Minecraft 1.21.11 / Fabric / Java 21 client-side mod starter.

## Automatic JAR build

This repository includes GitHub Actions. Every push starts a build.

1. Create a new empty GitHub repository.
2. Extract this ZIP on your computer.
3. Open the extracted `Polygonys-Detect` folder.
4. On GitHub, choose **Add file → Upload files**.
5. Upload the *contents* of this folder (including the hidden `.github` folder), then commit.
6. Open the repository's **Actions** tab and wait for **Build Polygonys Detect** to finish.
7. Open the successful run, scroll to **Artifacts**, and download `Polygonys-Detect`.
8. Extract the downloaded artifact ZIP. The mod JAR will be inside.

## Important

This is the initial buildable project scaffold: it registers the mod and adds a basic Mod Menu configuration screen. It does **not** yet contain working cheat detection or player name-tag indicators. Those need to be implemented and tested in later revisions. Client-side observations can only estimate suspicious behaviour from information visible to the client; they cannot prove that another player is cheating.
