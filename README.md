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
