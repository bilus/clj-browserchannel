# Changelog

## bilus/clj-browserchannel-server 0.1.3 / bilus/clj-browserchannel-jetty-adapter 0.0.7

(0.1.2 was burned on Clojars by a partial-deploy failure - the version
slot is taken; releases are immutable, so jumping to 0.1.3.)


Fixes the `OutOfMemoryError` at `flush-buffer` (browserchannel.clj:439)
that surfaced under sustained high-rate `send-string` / `send-map`
traffic to a session whose back-channel was missing or stuck (e.g. a
long-running job broadcasting progress to a browser that had gone
away).

### Server

- **Per-entry writes in `flush-buffer`** (cherry-picked from upstream
  kirasystems): replaces the single `(str "[" (str/join "," …) "]")`
  that materialised every pending message as one Java `String` with a
  `doseq` that writes each entry as its own `[[n,d]]` frame. Allocation
  per call is now `O(message size)` instead of `O(buffer size)`.
- **Message ordering preserved** (cherry-picked): companion fix that
  keeps wire order under the new write pattern.
- **`catch Throwable` in `flush-buffer`**: the previous
  `(catch Exception …)` did not catch `OutOfMemoryError` or any other
  `Error`, so a failed write or oversize materialisation left the
  agent wedged with `:back-channel` set and the next reconnect re-fired
  the same allocation. Any failure from `write` now clears the back
  channel.
- **`:max-pending-bytes` option** (new, default 1 MB): hard cap on the
  per-session pending-buffer bytes (sum of queued-but-unflushed
  payloads). When `queue-string` pushes the buffer past the cap, the
  session is closed with reason `"Buffer overflow"`; the client
  reconnects with a fresh session. Callers can override via the
  `wrap-browserchannel` options map.

### Adapter

- Bumped server dependency from `0.1.0` to `0.1.3`.

### Tests

- New `lein test` suite at `clj-browserchannel-server/test/` covering
  `ArrayBuffer` invariants, overflow-closes-session behaviour, and
  `flush-buffer` catching a synthetic `OutOfMemoryError`.
