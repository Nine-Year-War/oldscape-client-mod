# RuneScape #317 Client

Based on [Moparisthebest's release](https://www.moparisthebest.com/downloads/rs317.rar).

## Requirements

- JDK 25 or newer (the build enforces this).
- No Maven install needed: use the bundled wrapper, `./mvnw` (or `mvnw.cmd` on Windows).

## Build and test

```sh
./mvnw package
```

This compiles with all lint warnings on, runs the unit tests, and writes `target/317-1.0-SNAPSHOT.jar`
with its runtime libraries in `target/lib/`.

## Run

```sh
java -jar target/317-1.0-SNAPSHOT.jar <node-id> <port-offset> <lowmem|highmem> <free|members> <storeid>
```

For example: `java -jar target/317-1.0-SNAPSHOT.jar 10 0 highmem members 32`.

The client connects to `localhost` by default and keeps its cache in `~/.file_store_<storeid>/`.

### Sound

Sound effects and music play through Java Sound, with no extra setup. The first song can take a
couple of seconds to start while the JDK's synthesizer loads its instruments. On a machine without
an audio device the client logs one warning and runs silently.

### Window size

The game always renders at 765×503. The window can be resized (or made fullscreen) and the image
scales to fit, keeping its shape, with black bars filling any leftover space. Whole-number zooms
(2×, 3×, ...) stay pixel-sharp; other sizes are smoothed.

To open the window zoomed in, add `-Dclient.scale=<n>` before `-jar`:

```sh
java -Dclient.scale=2 -jar target/317-1.0-SNAPSHOT.jar 10 0 highmem members 32
```

If that is bigger than the screen, the window opens as large as fits.
