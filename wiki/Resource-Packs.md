# Resource Packs (Serving & Caching)

This page is for **server admins** and **pack makers**. It explains how YUP builds its custom resource pack from your sub-packs, how that pack is served to players (either self-hosted by the mod or from your own URL), and how content hashing keeps client downloads cached and stable across restarts.

If you want the broader config reference, see [Configuration](Configuration). For how to author the sub-packs that get merged into the served pack, see [Custom Content & Admin Override Packs](Custom-Content-Packs). For the full command list, see [Commands](Commands).

---

## Overview: how the pack reaches players

1. **Build on start**: when the server is about to start, YUP scans every sub-pack under `config/yup/resourcepack/`, merges them into a single zip, and caches it as `yup_custom_pack.zip` in the server directory.
2. **Serve**: depending on the `distribution` mode, the pack is either served by a small built-in HTTP server (default) or advertised from a remote URL you control.
3. **Push on join**: every player is sent the pack when they join. Admins can rebuild and re-push at runtime with a command.

The built pack always advertises a **content-derived UUID** so the vanilla client reuses its cached download whenever the pack content hasn't changed.

---

## Building the pack

On `onServerAboutToStart`, YUP builds and caches the merged pack:

- When `include_builtin_assets` is on (the default), the mod's own bundled plush/decoration assets (`assets/yup/{geo,textures,animations}/block/`) are loaded **first**, at the lowest priority. See [Plush-only mod updates](#plush-only-mod-updates-outdated-clients-still-see-new-plushes) below for why.
- Every sub-pack under `config/yup/resourcepack/` is scanned and merged into `<serverDir>/yup_custom_pack.zip`. Sub-packs always override the built-in assets, so admin retextures of built-in plushes keep working.
- Older plush file names in sub-packs are upgraded to the current `plush_<id>__<flags>` names while the pack is built. This covers the `pokedoll_`, `yupplush_` and `yup_` prefixes (renamed to `plush_`) and the old single-underscore flag form in any order (e.g. `pokedoll_x_shiny_texture.png` becomes `plush_x__shiny_texture.png`). See [Custom Content & Admin Override Packs](Custom-Content-Packs#plush-file-names) for the naming rules.
- The merged `pack.mcmeta` is written with **`pack_format` 34** and description **`YUP Custom Plushes`**.
- Sub-packs are loaded in **alphabetical order** for a deterministic, stable hash. The `custom/` folder is loaded **last**, so it overrides all other sub-packs.
- Cross-pack file conflicts are logged during the build (overriding a built-in asset is intentional and not logged as a conflict).
- All zip entries are written with a fixed timestamp (`setTime(0L)`) so the same inputs always produce the same hash.

### Rebuild-skip (stable hash across restarts)

Before rebuilding, YUP computes an **input fingerprint**: a SHA-1 over the sorted `relative-path|size|mtime` of every file under `config/yup/resourcepack/`, plus the `include_builtin_assets` setting and the server-overrides document (see below). If the cached zip still exists and the fingerprint matches the previously cached one, **the build is skipped** and the existing cached pack and SHA are reused. This keeps the served pack's SHA (and therefore its UUID and ETag) stable across restarts when nothing has changed.

---

## Plush-only mod updates (outdated clients still see new plushes)

Plushes and generic decorations are **data-driven**: they are not individual blocks or items, so a mod update that only adds new plushes adds **no new registry entries and no new network payloads**. That means a client running an **older YUP version can still join** a server running a newer one and, thanks to `include_builtin_assets`, still **see** the new plushes:

```toml
[resourcepack]
include_builtin_assets = true   # default
```

**How it works:**

1. The server bundles its own built-in plush assets (models, textures, animations) into the served pack, alongside any admin custom assets.
2. On join, every client receives the pack through the vanilla server-resource-pack mechanism.
3. When the pack applies, the client re-scans its resources (the same reload path used for admin custom packs) and registers any plushes it didn't know about. New plushes render in-world and in item form, and get correct geo-derived hitboxes, without a client update.

**The workflow for a plush-only release:** update the mod on the server, restart it, done. Players on the previous version join as usual; the (re)built pack carries the new plushes to them. Players who update their client get identical behavior, because the served assets match what their jar already has.

**Limits (when clients still must update):**

- Updates that add new **blocks, items, entities, sounds or other registry entries** (e.g. new *decorative* furniture blocks, which are individually registered) still require the matching client version. The loaders' registry sync refuses older clients.
- Clients older than the version that introduced this feature don't have the resource re-scan wiring and can't benefit retroactively.
- Cosmetic metadata that lives in server config (rarity overrides, plush display names) is applied server-side. An outdated client derives display names from the plush id and computes rarity from flags, which can differ slightly from the server's overrides in tooltips.

Turning `include_builtin_assets` **off** restores the old behavior: only admin custom assets are served (the pack is skipped entirely when there are none), and players need the server's mod version to see newly added plushes. Note that with it **on**, a server with no custom assets still serves a pack, so players see the vanilla resource-pack prompt (and are kicked on decline only if `kick_on_decline = true`).

---

## Delta serving (players download only what they're missing)

```toml
[resourcepack]
delta_serving = true   # default; only applies when distribution = self_host
```

With built-in assets bundled, the full pack is mostly files an up-to-date player already has. Delta serving fixes that with a small handshake on join:

1. The server sends delta-capable clients a **pack manifest** (every served zip entry with its SHA-1) over an **optional** custom payload channel (`yup:pack_manifest` / `yup:pack_request`).
2. The client hashes the plush assets its own mod jar can already resolve, diffs, and answers with a **bitset** ("I need entries 3, 17, …"). The answer is a few bytes regardless of how many assets the mod has.
3. The server builds a **subset zip** with exactly those entries (LRU-cached, so identical installs share one delta), serves it from the same built-in HTTP server under `/yup_delta/<sha>.zip`, and pushes that per-player URL through the ordinary vanilla pack packet.

In practice, an up-to-date player downloads only the admin custom assets and the server-overrides document (typically a few KiB). An outdated player also gets the plushes their version is missing.

**Fallbacks:** the full pack is always a correct superset, so anything unusual falls back to it. That covers clients whose YUP predates the handshake (the channel is optional, so they still join fine), `distribution = remote_url` (a static remote zip can't be tailored), a manifest/request race with a concurrent `/yup resourcepack rebuild`, a client that never answers (10 s timeout), and any error while building or serving a delta.

---

## Server-authoritative display values (`server_overrides.json`)

Every built pack also carries `assets/yup/server_overrides.json`, a snapshot of the server's **effective** display configuration. Its sections are `plush_rarity`, `rarity_weights`, `rarity_acquisition_divisors`, `ignored_rarity_flags`, `plush_names` and `plush_descriptions`. The sections use the same line formats as the config files they mirror, so you can read a served pack's values directly.

When the pack applies on a client, the mod parses this file and answers **all** rarity/name lookups from it. Tooltips, drop-chance percentages, plush names and descriptions show the *server's* configuration, not whatever the player's local files say. This includes *absence*: an override the server doesn't have resolves as absent on the client, even if a local file defines one. When the pack is removed on disconnect, the resource reload drops the snapshot and local values take over again.

Because the pack's input fingerprint hashes this document, editing `plush_rarity.json` (or any of the mirrored files) and running `/yup resourcepack rebuild` re-hashes the pack and re-syncs every online player.

### Sub-pack layout

```
config/yup/resourcepack/
  <anypack>/            # a folder OR a .zip; loaded in alphabetical order
    assets/
      plushes/    {models,textures,animations}/<id>[__<flags>][_<marker>].<ext>   # typed layout (preferred)
      decorations/{models,textures,animations}/<bare-id>.<ext>
      # old dolls/ and figurines/ folders are read as plushes/
  custom/               # loaded LAST -> overrides all other sub-packs; may contain pack.png (pack icon)
    assets/{models,textures,animations}/<full_name>
```

See [Custom Content & Admin Override Packs](Custom-Content-Packs) for the full authoring guide.

---

## Distribution modes

The serving behavior is controlled in the `[resourcepack]` section of `config/yup/config.toml`:

```toml
[resourcepack]
distribution = self_host   # self_host (default) | remote_url
```

The default is **`self_host`**. Parsing tolerates aliases:

- `remote`, `url`, `remoteurl` → `remote_url`
- `self`, `host`, `selfhost`, `self-host` → `self_host`
- Any unknown value falls back to `self_host`.

### Mode 1: `self_host` (default)

YUP starts a built-in `HttpServer` with a bounded pool of 4 worker threads, serving the cached zip at the context path `/yup_custom_pack.zip`. Starting it is idempotent: if it's already up with the same file and settings, the existing URL is reused. It stops when the Minecraft server stops (including leaving a singleplayer world).

**Where it listens:**

- On a **dedicated server**, or a singleplayer world **opened to LAN**, it binds to `0.0.0.0` (all interfaces) so other machines can reach it.
- In plain **singleplayer** it binds to loopback (`127.0.0.1`) only. Opening the world to LAN later restarts it on all interfaces the next time a player joins.
- The port is `self_host_port` (default `0` = any free port, picked at every start). A public server needs a fixed port that is forwarded on the router and allowed through the firewall (TCP).

The advertised URL takes the form:

```
http://<host>:<port>/yup_custom_pack.zip
```

**How `<host>` is resolved:**

1. If `self_host_address` is set (non-blank), that host/IP is advertised.
2. Otherwise, on a **dedicated server**, the mod uses `server-ip` from `server.properties`; if that's unset, it auto-detects the first non-loopback, up, IPv4 site-local address (e.g. `192.168.x.x` / `10.x.x.x`).
3. Otherwise, a singleplayer world **opened to LAN** advertises that auto-detected LAN address.
4. Otherwise (plain singleplayer), it advertises `127.0.0.1`.

`self_host_address` defaults to an empty string (`""` = auto-detect), `self_host_port` to `0`.

> [!NOTE]
> The auto-detected address is usually **LAN-only**. For a public server, set `self_host_address` to a publicly reachable host or domain and `self_host_port` to a fixed, forwarded port, or your players won't be able to download the pack. These settings are only used when `distribution = self_host`.

**Example: self-host on a public server:**

```toml
# config/yup/config.toml (self-host on a PUBLIC server)
[resourcepack]
distribution = self_host
self_host_address = "play.example.com"   # reachable public host/IP; blank = auto-detect (LAN-only)
self_host_port = 25580                   # forward this TCP port; 0 = any free port (LAN/singleplayer only)
remote_url = ""
remote_sha1 = ""
```

If the port is already in use, the pack server doesn't start and the log says so; players then get no pack.

### Mode 2: `remote_url`

In `remote_url` mode, YUP advertises your `remote_url` directly and **tears down the built-in HTTP server**.

- The SHA-1 sent to clients comes from `remote_sha1` if set.
- If `remote_sha1` is blank, it falls back to the locally-built pack's SHA, so you **must upload that exact built zip** to `remote_url`, or clients will reject the download.
- If `remote_url` is blank, nothing is sent (a warning is logged).
- If `remote_sha1` is blank **and** no pack was built locally, nothing is sent.

`remote_url` and `remote_sha1` both default to an empty string (`""`).

> [!NOTE]
> `remote_sha1` is strongly recommended. If you leave it blank, clients are told the hash of the locally-built zip, so the file you host at `remote_url` must be byte-for-byte that exact built zip. Otherwise the hash check fails and clients reject it.

**Example: serve from your own CDN:**

```toml
# config/yup/config.toml (serve the pack from your own CDN instead)
[resourcepack]
distribution = remote_url
remote_url = "https://cdn.example.com/yup_pack.zip"
remote_sha1 = "<sha1-of-that-exact-zip>"   # if blank, the locally-built pack's sha1 is advertised and you MUST upload that exact zip
```

---

## Requiring the pack

```toml
[resourcepack]
kick_on_decline = false   # default
```

By default the pack is **optional**: a player who declines it, or whose download fails, still plays, but custom plushes show as the placeholder plush for them. When `kick_on_decline` is `true`, the pushed pack is marked **required**, players see the prompt below, and declining or a failed download disconnects them:

> This server requires the YUP resource pack to play.

---

## Caching: stable UUID and HTTP revalidation

YUP is built so the vanilla client reuses its cached download whenever the pack content is unchanged.

### Content-derived pack UUID

The pack UUID is derived from the pack's SHA-1:

```
packUuid(sha) = UUID.nameUUIDFromBytes("yup-pack:" + sha)
```

Because the UUID is a function of the content hash, the client reuses its cached download across restarts and reconnects as long as the content is unchanged. The push packet sent to clients is:

```
ClientboundResourcePackPushPacket(packUuid(sha), url, sha, required, prompt)
```

### HTTP ETag / 304 (self-host only)

When self-hosting, the built-in HTTP handler supports conditional requests:

- The **ETag** is the quoted cached SHA-1 (`"<sha>"`).
- If the client's `If-None-Match` header matches, the server replies **`304 Not Modified`** with no body.
- Otherwise it replies **`200`** with `Content-Type: application/zip`, the `ETag` header, `Cache-Control: max-age=0, must-revalidate`, and a `Last-Modified` header from the file's mtime, then streams the zip.

---

## Runtime commands

Both subcommands require **permission level 2** (op). These are the only two `resourcepack` subcommands.

### Rebuild and re-push

```
# Rebuild the served pack from config/yup/resourcepack/ and re-push to everyone online (op / perm level 2)
/yup resourcepack rebuild
```

This rebuilds and re-caches the pack, re-resolves distribution (self-host vs remote, starting the built-in server if self-hosting), then re-sends the pack to **all connected players** (delta-capable clients get a fresh delta). If there's nothing to distribute, it fails with a message. The pack stays rebuildable and re-servable while the server runs.

### Save a worked example

```
# Drop a fully-worked example sub-pack into config/yup/resourcepack/example/
/yup resourcepack saveexample
```

This writes a fully-worked example sub-pack (every pack feature plus a `README.txt`) into `config/yup/resourcepack/example/`.

See [Commands](Commands) for the complete command reference.

---

## Where to look in code

- `common/src/main/java/net/yurgsy/yup/resourcepack/ResourcePackServer.java`: content-derived `packUuid`, HTTP handler ETag/304, delta serving, advertised-host resolution, `prepare`/distribution switch, push packet, `pushTo`/`pushToAll`.
- `common/src/main/java/net/yurgsy/yup/resourcepack/CustomPackManager.java`: `buildAndCache` + input-fingerprint rebuild-skip, cached SHA accessors, delta cache.
- `common/src/main/java/net/yurgsy/yup/resourcepack/CustomPackBuilder.java`: `PACK_NAME`, `buildResourcePack`, `pack.mcmeta` (`pack_format` 34), old-name upgrade, `computeSHA1`, `computeInputFingerprint`.
- `common/src/main/java/net/yurgsy/yup/plush/PlushNames.java`: the plush file-name scheme and the old-name upgrade.
- `common/src/main/java/net/yurgsy/yup/item/ServerOverrides.java`: the `server_overrides.json` export and client-side snapshot.
- `common/src/main/java/net/yurgsy/yup/config/YupConfig.java`: defaults, `[resourcepack]` parsing, key comments.
- `common/src/main/java/net/yurgsy/yup/config/PackDistribution.java`: `SELF_HOST`/`REMOTE_URL` enum + alias parsing.
- `common/src/main/java/net/yurgsy/yup/command/ResourcePackCMD.java`: command registration, `rebuild`, `saveexample`, permission level 2.
- `common/src/main/java/net/yurgsy/yup/YupServerLifecycle.java`: `buildAndCache` on server about-to-start.
- `common/src/main/java/net/yurgsy/yup/mixin/PlayerJoinMixin.java` → `resourcepack/sync/ServerPackSync.onPlayerJoin`: delta negotiation or full-pack `pushTo` on player join.
- `common/src/main/java/net/yurgsy/yup/resourcepack/PackBuildResult.java`: build-result record.
