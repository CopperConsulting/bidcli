# bidcli (Kotlin) — Copper Consulting Agency

A small Kotlin (JVM) command-line tool for the real bidding workflow: it
reads bids, filters by status and by due-within-N-days, and prints a
sorted table with a totals line. It has two modes — live JSON and sample
CSV — and the output always says which one it is.

Built and tested locally on 2026-12-06. **Not deployed.** No clients, past
performance, testimonials, or years-of-experience claims are made here — this
is a working tool, not a record of work done for anyone.

### Data status — Dec 10, 2026 (sample data only)

The ops pipeline (CopperConsulting/sample-data, commit
`a1b2c3d`) is now **56 entries**, superseding the Dec 6 figure of 168
entries. Key live items: DOTD lighting SAMPLE-106 due Dec 7, 11:59pm CT
— Northgate Supply quote $12,450, conditional go; biosolids SAMPLE-125 due Dec 8,
2pm — trust email sent, Sample Environmental Co. top sub, bid only if sub
under $58/ton; grass SAMPLE-108 due Dec 15, open; diesel meters
SAMPLE-112 due Dec 9, target/conditional — no supplier reply yet; pharma
SAMPLE-126 due Dec 17, open; tobacco SAMPLE-128 due Dec 16, target;
vegetative debris SAMPLE-129 due Dec 17, open. No-go: mud jack SAMPLE-115,
Kenner grass SAMPLE-130 (Dec 22), voting-machine hauling
SAMPLE-131 (Dec 18), library courier SAMPLE-132 (Dec 28,
no-go on current facts). DOTD bulk salt SAMPLE-133 (Dec 17, Harvest Salt Co.
acknowledgement only) is NOT in the 56-entry ops file and is not counted
`bids.csv` and the test fixtures (`tests/fixtures/`) are sample/test data
by design; live entries are read by path only, never copied in. No real
copied in.

## Business use first, portfolio second

This is a real bidding-workflow tool, not a demo for its own sake:

- **Live mode is the real mode:** `--data <path>` reads a bids file in the
  ops JSON shape — a JSON array of objects
  `{agency, due (RFC3339), file, id, kind, notes, status, title,
  optional priority}` — parsed by a small hand-rolled JSON reader
  (stdlib only, no new dependencies). Output starts with
  `LIVE DATA - N entries from <path>`. The live file is read by path
  only; it is never copied into this product.
- **Sample mode is the offline fallback only:** without `--data`, the
  bundled `bids.csv` is used (clearly labelled `SAMPLE-*` rows, invented
  agencies) and output starts with `SAMPLE DATA - N entries ...`.
  `--file <path>` reads a different CSV with the columns
  `id,title,agency,status,due_date,amount` instead.
- It does **not** log in to, or fetch from, any portal and it does **not**
  submit bids. Submission always waits for the owner's explicit approval
  for that specific bid.

## Run in a container (recommended)

The same `Dockerfile` serves Docker and Podman — no compose file, this
is a single-binary CLI. It installs exactly the toolchain below
(JDK 17 + Kotlin 2.2.0), builds the jar with the repo's own `./build.sh`,
and runs `java -jar bidcli.jar`. No secrets or keys are used or baked in.

```sh
# Build the image (either engine):
docker build -t bidcli .
podman build -t bidcli .

# Run it — sample data is bundled in the image:
docker run --rm bidcli --file bids.csv --as-of 2026-12-07
podman run --rm bidcli --file bids.csv --as-of 2026-12-07

# Run it against your own files — mount a directory and read by path:
docker run --rm -v "$PWD:/data" bidcli --data /data/bids.json --status open --as-of 2026-12-07
podman run --rm -v "$PWD:/data" bidcli --data /data/bids.json --status open --as-of 2026-12-07
```

The image was **not** build-verified on the machine that wrote it — no
container engine (`docker`/`podman`) is installed there — so treat the
first `docker build` / `podman build` on a machine with an engine as the
verification run (see `PROOF.md` section 5).

## Planned repo

Planned home (not yet created, nothing pushed — everything here is local
only):

- This product: `github.com/CopperConsulting/bidcli`
- Portfolio hub linking all per-language products:
  `github.com/CopperConsulting/portfolio`

All GitHub work uses the Copper Consulting organization
(`CopperConsulting`), never a personal account.

## What it does

```
java -jar bidcli.jar [--file PATH | --data PATH] [--status STATUS] [--due-within DAYS] [--as-of YYYY-MM-DD]
```

- `--data PATH` — **live mode:** ops JSON bids file (see above).
  `--data` and `--file` are mutually exclusive.
- `--file PATH` — sample CSV file to read (default: `bids.csv` in the
  current directory).
- `--status STATUS` — only bids with this status, e.g. `open`, `watching`,
  `closed` (case-insensitive).
- `--due-within DAYS` — only bids due within DAYS days of `--as-of`,
  inclusive, and not already past due.
- `--as-of YYYY-MM-DD` — reference date for `--due-within`
  (default: today). Pinning it makes runs reproducible.
- Output is sorted by due date, with a `Total:` line (count + summed amount).
  Bad CSV data, a missing file, or a bad flag exits non-zero with an error
  on stderr.

## Portal coverage (honest)

| Portal | How bidcli gets its bids |
|---|---|
| LaPAC (public, no login) | Live-capable via the data file: LaPAC bids are the bulk of the synced ops data (`kind: "lapac"`), read with `--data`. |
| BidNet Direct (login required) | Login-gated — the tool does **not** log in or fetch. Its bids reach the tool only via an imported bids file in the ops JSON shape. |
| BidExpress (login required) | Login-gated — same as BidNet Direct: imported bids file only, no login, no fetch. |
| Source Louisiana / SupplierOne (login required) | Login-gated — same: imported bids file only, no login, no fetch. |

Proven against the bundled sample fixture: `tests/fixtures/bids.json`
(4 entries in the ops JSON shape, read by path only, never copied) — see
`--status target --due-within 7 --as-of 2026-12-07` returns 1 bid;
`--status open` returns 1.

## Examples

Live mode (real data):

```
$ java -jar bidcli.jar --data tests/fixtures/bids.json --status open --as-of 2026-12-07
LIVE DATA - 4 entries from tests/fixtures/bids.json
ID           TITLE                              AGENCY             STATUS     DUE                AMOUNT
-------------------------------------------------------------------------------------------------------
SAMPLE-125 Biosolids transport and disposal,  St. Tammany Parish open       2026-12-08              -
...
Total: 6 bid(s)
```

Sample mode:

```
$ java -jar bidcli.jar --file bids.csv --status open --due-within 7 --as-of 2026-12-07
ID           TITLE                              AGENCY             STATUS     DUE                AMOUNT
-------------------------------------------------------------------------------------------------------
SAMPLE-001   Office supplies restock            Sample Agency A    open       2026-12-08     $12,500.00
SAMPLE-002   Janitorial services - quarterly    Sample Agency B    open       2026-12-10     $28,750.00
-------------------------------------------------------------------------------------------------------
Total: 2 bid(s), $41,250.00
```

## Toolchain install (native alternative)

The container above is the default way to run this; install the
toolchain natively only if you prefer not to use a container.

Java and Kotlin were **not** pre-installed on this machine. Both were
installed under `~/.local/` (outside this portfolio directory, so the
product stays clean). No package manager was used.

```sh
mkdir -p ~/.local/jdk ~/.local/kotlin /tmp/dl

# 1. OpenJDK 17 (Eclipse Temurin, via the Adoptium API) — ~185 MB.
#    NOTE: this download took about 6.5 minutes on this machine.
cd /tmp/dl
curl -fsSL -o jdk.tar.gz \
  "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
tar -xzf jdk.tar.gz -C ~/.local/jdk --strip-components=1

# 2. Standalone Kotlin compiler 2.2.0 (JetBrains/kotlin releases) — ~75 MB.
curl -fsSL -o kotlin.zip \
  "https://github.com/JetBrains/kotlin/releases/download/v2.2.0/kotlin-compiler-2.2.0.zip"
unzip -q -o kotlin.zip -d ~/.local/kotlin-tmp
mv ~/.local/kotlin-tmp/kotlinc/* ~/.local/kotlin/
rmdir ~/.local/kotlin-tmp/kotlinc ~/.local/kotlin-tmp

# 3. Put both on PATH (add to ~/.bashrc for a permanent setup):
export PATH="$HOME/.local/jdk/bin:$HOME/.local/kotlin/bin:$PATH"

# 4. Verify:
java -version    # openjdk version "17.0.21.1" 2026-11-17 (Temurin-17.0.21.1+2)
kotlinc -version # info: kotlinc-jvm 2.2.0 (JRE 17.0.21.1+2)
```

## Build / run / test

Container first (see the section above) — or natively, from this
directory, with the toolchains on `PATH`:

```sh
./build.sh   # compiles src/Main.kt with kotlinc -include-runtime -> bidcli.jar
./test.sh    # runs the jar against fixtures, diffs against expected output
             # exits non-zero on any mismatch; prints PASS/FAIL per case

java -jar bidcli.jar --file bids.csv --as-of 2026-12-07
java -jar bidcli.jar --file bids.csv --status open --due-within 7 --as-of 2026-12-07
```

## Layout

```
bidcli (Kotlin)
├── README.md            this file
├── PROOF.md             actual terminal output: install, build, test, demo
├── Dockerfile           container image (Docker and Podman) — the default run path
├── bids.csv             SAMPLE DATA ONLY — bundled demo input (CSV mode)
├── build.sh             kotlinc -> bidcli.jar
├── test.sh              fixture tests, diff-based, non-zero exit on mismatch
├── bidcli.jar           built runnable jar (rebuilt by ./build.sh)
├── src/
│   └── Main.kt          the whole CLI (CSV parse, filter, table print)
└── tests/
    ├── fixtures/bids.csv    small fixture CSV (4 rows, known dates/amounts)
    ├── fixtures/bids.json   small fixture JSON in the ops shape (4 entries)
    └── expected/*.txt       expected stdout for each test case
```

Test cases in `test.sh` (all pinned to `--as-of 2026-12-07`):

CSV (sample) cases — expected output starts with the `SAMPLE DATA` banner:

1. `all` — no filters, all 4 fixture rows sorted by due date.
2. `status-open` — `--status open` only.
3. `due-within-5` — `--due-within 5` only (2026-12-07..2026-12-12).
4. `status-open-due-5` — both filters combined.
5. `no-match` — `--status closed --due-within 2` prints
   `No bids match the given filters.`

JSON (live-shape) cases — expected output starts with the `LIVE DATA`
banner; the fixture exercises RFC3339 datetimes with offsets, a plain
date, a `\u` escape in a title, and an optional `priority` field:

6. `json-all` — all 4 fixture entries sorted by due date.
7. `json-status-target` — `--status target` only.
8. `json-due-5` — `--due-within 5` only.
9. `json-no-match` — `--status open --due-within 1`, no matches.
10. `data-file-exclusive` — `--data` plus `--file` must exit non-zero.

Note: output is ASCII-only on purpose — the JVM's default stdout charset
depends on the machine locale, and a non-UTF-8 locale would turn
characters like an em dash into `?`. The tool maps common dashes to `-`
and other non-ASCII characters to `?`, so output is identical on every
machine.
