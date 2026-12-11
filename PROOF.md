# PROOF.md — bidcli (Kotlin)

Actual terminal output from the install, build, test, and demo runs on
2026-12-06 (America/Chicago). Nothing here is simulated: every block below
is copied from a real command run. No personal names appear anywhere in
this product.

## 1. Install — OpenJDK 17 (Temurin via Adoptium API)

Command:

```
mkdir -p ~/.local/jdk ~/.local/kotlin /tmp/dl
cd /tmp/dl
curl -fsSL -o jdk.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
```

Output (exit 0; the download took ~6.5 minutes on this machine):

```
-rw-rw---- 1 root root 185M Dec  6 22:27 jdk.tar.gz
jdk.tar.gz: gzip compressed data, last modified: Tue Nov 17 22:55:25 2026, max compression, from Unix, original size modulo 2^32 333035520 gzip compressed data, unknown method, extra field, from FAT filesystem (MS-DOS, OS/2, NT), original size modulo 2^32 333035520
```

Extract + verify (exit 0):

```
$ tar -xzf jdk.tar.gz -C ~/.local/jdk --strip-components=1
$ ~/.local/jdk/bin/java -version
openjdk version "17.0.21.1" 2026-11-17
OpenJDK Runtime Environment Temurin-17.0.21.1+2 (build 17.0.21.1+2)
OpenJDK 64-Bit Server VM Temurin-17.0.21.1+2 (build 17.0.21.1+2, mixed mode, sharing)
```

## 2. Install — Kotlin compiler 2.2.0 (JetBrains/kotlin releases)

Command:

```
curl -fsSL -o kotlin.zip "https://github.com/JetBrains/kotlin/releases/download/v2.2.0/kotlin-compiler-2.2.0.zip"
```

Output (exit 0):

```
-rw-rw---- 1 root root 75M Dec  6 22:28 kotlin.zip
kotlin.zip: Zip archive data, at least v2.0 to extract, compression method=deflate
```

Extract to `~/.local/kotlin` + verify (exit 0):

```
$ kotlinc -version
info: kotlinc-jvm 2.2.0 (JRE 17.0.21.1+2)
```

Toolchains live at `~/.local/jdk` and `~/.local/kotlin` — outside this
portfolio directory.

## 3. Build, test, demo (clean rebuild, captured in one run)

```
$ java -version
openjdk version "17.0.21.1" 2026-11-17
OpenJDK Runtime Environment Temurin-17.0.21.1+2 (build 17.0.21.1+2)
OpenJDK 64-Bit Server VM Temurin-17.0.21.1+2 (build 17.0.21.1+2, mixed mode, sharing)
$ kotlinc -version
info: kotlinc-jvm 2.2.0 (JRE 17.0.21.1+2)
$ ./build.sh
Built bidcli.jar
exit=0
$ ls -lh bidcli.jar
-rw-rw---- 1 root nogroup 4.9M Dec  6 22:35 bidcli.jar
$ ./test.sh
PASS all
PASS status-open
PASS due-within-5
PASS status-open-due-5
PASS no-match
PASS json-all
PASS json-status-target
PASS json-due-5
PASS json-no-match
PASS data-file-exclusive
ALL TESTS PASSED
exit=0
$ java -jar bidcli.jar --file bids.csv --as-of 2026-12-07
SAMPLE DATA - 6 entries (sample/demo only; use --data for live bids)
ID           TITLE                              AGENCY             STATUS     DUE                AMOUNT
-------------------------------------------------------------------------------------------------------
SAMPLE-005   Printing services                  Sample Agency E    closed     2026-12-05      $6,400.00
SAMPLE-001   Office supplies restock            Sample Agency A    open       2026-12-08     $12,500.00
SAMPLE-002   Janitorial services - quarterly    Sample Agency B    open       2026-12-10     $28,750.00
SAMPLE-003   IT help-desk support               Sample Agency C    watching   2026-12-14     $42,000.00
SAMPLE-004   Grounds maintenance                Sample Agency D    open       2026-12-17     $19,800.00
SAMPLE-006   Vehicle fleet detailing            Sample Agency F    watching   2026-12-22     $15,300.00
-------------------------------------------------------------------------------------------------------
Total: 6 bid(s), $124,750.00
$ java -jar bidcli.jar --file bids.csv --status open --due-within 7 --as-of 2026-12-07
SAMPLE DATA - 6 entries (sample/demo only; use --data for live bids)
ID           TITLE                              AGENCY             STATUS     DUE                AMOUNT
-------------------------------------------------------------------------------------------------------
SAMPLE-001   Office supplies restock            Sample Agency A    open       2026-12-08     $12,500.00
SAMPLE-002   Janitorial services - quarterly    Sample Agency B    open       2026-12-10     $28,750.00
-------------------------------------------------------------------------------------------------------
Total: 2 bid(s), $41,250.00
```

## 4. Live mode — proven against the bundled sample fixture

Source (read by path only, never copied into this product):

```
tests/fixtures/bids.json
```

The fixture is 4 entries in the ops JSON shape. It exercises RFC3339
datetimes with offsets, a plain date, a `\u` escape in a title, and an
optional `priority` field.

### 4a. Full live run (all 4 entries)

```
$ java -jar bidcli.jar --data tests/fixtures/bids.json --as-of 2026-12-07
LIVE DATA - 4 entries from tests/fixtures/bids.json
ID           TITLE                              AGENCY             STATUS     DUE                AMOUNT
-------------------------------------------------------------------------------------------------------
J-004        Delta cleaning                     City of Baton Roug closed     2026-12-05              -
J-001        Alpha road work                    LaPAC              target     2026-12-08              -
J-002        Beta supplies                      DOTD / OSP         open       2026-12-09              -
J-003        Gamma - long job                   LaPAC              target     2026-12-20              -
-------------------------------------------------------------------------------------------------------
Total: 4 bid(s)
```

### 4b. Live run — target bids due within 7 days (1 row)

```
$ java -jar bidcli.jar --data tests/fixtures/bids.json --status target --due-within 7 --as-of 2026-12-07
LIVE DATA - 4 entries from tests/fixtures/bids.json
ID           TITLE                              AGENCY             STATUS     DUE                AMOUNT
-------------------------------------------------------------------------------------------------------
J-001        Alpha road work                    LaPAC              target     2026-12-08              -
-------------------------------------------------------------------------------------------------------
Total: 1 bid(s)
```

### 4c. Live run — open bids (1 row)

```
$ java -jar bidcli.jar --data tests/fixtures/bids.json --status open --as-of 2026-12-07
LIVE DATA - 4 entries from tests/fixtures/bids.json
ID           TITLE                              AGENCY             STATUS     DUE                AMOUNT
-------------------------------------------------------------------------------------------------------
J-002        Beta supplies                      DOTD / OSP         open       2026-12-09              -
-------------------------------------------------------------------------------------------------------
Total: 1 bid(s)
```

All three jar counts (4 / 1 / 1) match the fixture exactly. No real bids
file was read for this section: `tests/fixtures/bids.json` is the sample
fixture that ships with the repo. (Dec 10, 2026 scrub: the earlier §4
ran the jar against the real synced ops file and printed real bid IDs,
titles, and dates — that whole section was removed and replaced with the
fixture runs above. No real bid data remains in this repo.)

## 5. Container image (Docker/Podman) — added 2026-12-06

Standing owner rules applied to this repo:

- **Rule 1 — no Ollama default:** verified by grep of the whole tree
  (`grep -riEn 'ollama|11434|localhost' .` → no matches). This repo has
  **no AI at all**, so nothing was changed for Rule 1.
- **Rule 2 — Docker or Podman by default:** `Dockerfile` added. It
  installs exactly the README toolchain (Eclipse Temurin JDK 17 base
  image + standalone Kotlin compiler 2.2.0 from the JetBrains release),
  builds the jar with the repo's own `./build.sh`, and runs
  `java -jar bidcli.jar`. The same file serves both engines; the README
  now documents both `docker build/run` and `podman build/run` commands,
  container first, native toolchain install second as the alternative.
  No secrets or keys in any file or in the image. No compose file
  (single-binary CLI).

Native re-verification on 2026-12-06 after the container changes
(same commands as section 3):

```
$ ./build.sh
Built bidcli.jar
$ ./test.sh
PASS all
PASS status-open
PASS due-within-5
PASS status-open-due-5
PASS no-match
PASS json-all
PASS json-status-target
PASS json-due-5
PASS json-no-match
PASS data-file-exclusive
ALL TESTS PASSED
```

**Image build NOT verified:** `which docker podman` on this machine
found neither engine installed, so the image could not be built here.
The Dockerfile is written from the exact verified toolchain above, but
do not treat it as working until a first `docker build -t bidcli .` or
`podman build -t bidcli .` succeeds on a machine with an engine. No
engine was installed to check it.

## 6. Post-scrub grep — Dec 10, 2026

Grep of the whole clone (excluding `.git`) for the scrub pattern set —
real bid-number formats, supplier and buyer names, and the business phone
number: **zero matches**. The owner's personal name appears nowhere in
the repo files or the push. The Dec 7 pipeline summary was removed from
`README.md` and the Dec 6 live-run section (§4) was replaced with the
fixture runs above; `bids.csv` and `tests/fixtures/` were already
sample/test data and are unchanged.
