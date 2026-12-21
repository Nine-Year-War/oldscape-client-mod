# oldscape client mod

This is an old-school RuneScape revision 317 client, based on
[Moparisthebest's release](https://www.moparisthebest.com/downloads/rs317.rar), and given a fresh
coat of paint. The goal is to keep it feeling like the client you remember while fixing the bits
that never worked properly, and bringing the code up to date so it runs nicely on modern Java.

It speaks the 317 protocol and runs on either a 317 or a 377 cache.

## What's different

- **Modern Java:** builds and runs on Java 25, with a Maven wrapper so you don't need Maven installed.
- **Resizable window:** drag it to any size or go fullscreen. The game scales to fit and stays sharp at 2×, 3× and so on.
- **Sound actually works:** sound effects and music now play (before, they were only ever saved to disk).
- **Readable overheads:** chat no longer gets drawn on top of health bars or head icons in combat, and stacked head icons no longer overlap the health bar.
- **377 cache head icons:** skulls, prayers, hint arrows and the multi-combat icon all show up (and no longer crash the client).
- **All six overhead prayers:** Retribution, Smite and Redemption show above players too.
- **Press Enter to Chat:** keys don't go into the chatbox until you press Enter.
- **Tab hotkeys:** 1 combat, 2 inventory, 3 prayer, 4 spellbook, 5 equipment, 6 options, 7 player controls, Esc for the logout tab.
- **Lots of fixes under the hood:** fewer crashes and hangs, a working reconnect, smoother rendering, and a window that doesn't freeze when you close it.

See [CHANGELOG.md](CHANGELOG.md) for the full details.

## Building

You need JDK 25 or newer.

```sh
./mvnw package
```

That builds `target/317-1.0-SNAPSHOT.jar` (with its libraries in `target/lib/`) and runs the tests.

## Running

```sh
java -jar target/317-1.0-SNAPSHOT.jar
```

With no arguments it uses the defaults (node 0, port offset 0, high memory, members, store 32). You
can also spell them out:

```sh
java -jar target/317-1.0-SNAPSHOT.jar <node-id> <port-offset> <lowmem|highmem> <free|members> <storeid>
```

The client connects to `localhost` and keeps its cache in `~/.file_store_<storeid>/`.

To open the window zoomed in, add `-Dclient.scale=2` (or 3, and so on) before `-jar`. If that's
bigger than your screen, it opens as big as fits.

## Tests

`./mvnw package` runs the unit tests. A second set of tests checks the client against real cache
data: point `-Drs317.cacheDir` at a folder containing `317/` and/or `377/` cache folders. By default
it looks in `../apollo/data/fs`, and those tests are skipped if there's no cache there.
