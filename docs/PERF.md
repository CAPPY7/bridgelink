# Mac performance

Instruments was not run. This machine cannot profile a Release build on a MacBook Air M5. Every number below is **not measured**.

| Check | Before | After |
|---|---|---|
| Click to visible response | not measured | not measured |
| Page switch | not measured | not measured |
| 500-row scroll | not measured | not measured |
| Main-thread hang over 250 ms | not measured | not measured |
| Cold launch | not measured | not measured |
| 5,000 message publishes | not measured on a Mac | CI checks at most 10 publishes a second of simulated time |

Signposts use subsystem `app.bridgelink` and category `perf` around page switches. List updates are coalesced in `InboxPace`. Photos tiles use a grid, not a full-size decode on the main thread for the sample path. File sends already run off the main queue.

Suspected lag, not measured: one large `LinkModel` republishes every page; message handling and screenshot capture were on the main actor; long `ForEach` lists were not lazy before the Photos grid.
