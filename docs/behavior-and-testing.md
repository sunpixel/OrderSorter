# Behavior, UI, and test contract

Status: implemented contract for the local console application, reviewed 2026-12-16.
This is a single-user/local-files application, not an authenticated network service.

## 1. Exact interaction flow

```text
Source: file / database / random generation / manual form / exit
  -> number of orders
  -> source-specific fields
       file: path to UTF-8 TXT, CSV, or JSON
       database: no extra fields
       random: inclusive minimum and maximum amounts in rubles
       manual: number, status, amount in rubles for each order
  -> sorting algorithm
  -> parity mode
  -> sorting field
  -> ascending / descending
  -> optional value filter, field, and inclusive value/bounds
  -> parameter summary
  -> for file/random/manual: confirm saving the WHOLE new batch
  -> execute, display results, return to source selection
```

No orders, import batches, or automatic numbers are saved/allocated during setup.
Database initialization may create an empty database and schema at application startup.
Database reads do not create new orders or import batches and need no save confirmation.
File data is validated and captured during setup; execution saves that captured snapshot.

### Commands at every prompt

| Input | Expected behavior |
|---|---|
| `/back` | Reopen the previous accepted answer. Keep earlier answers; ask subsequent answers again. At the first prompt, remain at source selection. |
| `/menu` | Discard the unfinished operation and return to source selection. No new orders or batches are saved. |
| `/exit` | Discard the unfinished operation and terminate normally. |
| EOF | Same data-safety behavior as `/exit`; no infinite retry. |
| Invalid value | Explain the constraint and repeat the same prompt; it must not become another back-navigation step. |
| Overlong line | Consume and discard the complete line, report the 4,096 UTF-16-character limit, repeat the same prompt. |
| `0` | Exit at source selection; decline at save confirmation. Elsewhere obey the displayed numeric range: `0` is not a universal navigation command. |

Commands are exact, case-sensitive whole lines. Surrounding whitespace is not silently
removed. They are reserved console input, not order-number validation rules for files.
A literal file with a command-like name can be addressed with an explicit directory prefix.
Back navigation may repeat section headings, but must not repeat persistence or generation.

Save confirmation: `1` saves and executes; `0` cancels and returns to the menu.
The confirmation states that **all** new orders are saved, even if the display filter later
matches none. Sorting and filtering do not update or delete stored orders.
After confirmation, persistence is a committed operation: `/back` is NOT database undo.
Navigation commands are read at prompts, not asynchronously during computation.

### Errors and recovery

- Invalid scalar input, status, or range: retry that prompt.
- Invalid/missing file, wrong file length, or failed database operation: explain the error
  and return to source selection; never leave a partial new batch.
- Empty database: explain how to add orders, return to the menu without asking for a count.
- No matching results: say so and return to the menu, without pretending a result was sorted.
- SQLite errors: display an error code and safe guidance, not raw SQL/data.
- Broken console reader: terminate through the existing I/O-failure path; do not retry forever.

## 2. Data and result invariants

- Count: 1–10,000. Database count cannot exceed currently available rows.
- Order number: 1–64 Unicode code points; no whitespace, ISO controls, or Unicode format
  characters. User-provided numbers cannot start with `AUTO-`. Ordinary duplicate numbers
  are permitted. Imports are not idempotent: a confirmed reimport creates another batch.
- Status: exactly `NEW`, `PAID`, `SHIPPED`, `DONE`, or `CANCELLED`.
- Console amounts: nonnegative rubles with at most two decimal digits; comma or dot accepted.
  Convert exactly to integral kopecks. No floating-point rounding.
- Files/API: integral kopecks from 0 through `Long.MAX_VALUE`. Files are UTF-8, at most 8 MiB,
  with exact fields/header and 1–10,000 orders. Reject malformed types, duplicates of JSON
  field names, extra fields/trailing JSON, malformed encoding, and malformed CSV.
- Generation bounds are inclusive. A fixed equal minimum/maximum produces that exact amount.
- Reading existing orders returns the first N by ID and does not resave them.
- All new batch rows and metadata commit together or roll back together.
- Full sorting: preserve every selected record and produce monotonic comparator values.
- Number comparison: Java string lexicographic, case-sensitive, NOT numeric/natural order.
- Status comparison: the exact status order listed above.
- Amount comparison: integral kopecks, including 0 and `Long.MAX_VALUE`, without subtraction overflow.
- Equal-key ordering is not guaranteed across algorithms; stability is not part of the contract.
- Parity is checked on kopecks, after value filtering:
  - mode 1: sort all remaining orders;
  - mode 2: sort the even-amount subsequence by the chosen comparator; odd records stay at
    their exact positions in the value-filtered list; the whole list may be unsorted;
  - mode 3: remove odd amounts from the displayed list, then sort the remainder.
- Value filters are independent of sort field/direction; range endpoints are inclusive.
- Existing database numbers/error text are escaped before console output if they contain
  control/format characters, even if they predate input validation.

## 3. Findings and dispositions

| Priority | Reproduced baseline weakness | Disposition |
|---|---|---|
| High (output integrity) | JSON order numbers containing ESC were accepted, saved, and printed as active terminal control sequences. This can alter terminal display; it is not a demonstrated code-execution exploit. | Reject control/format characters in application validation; escape legacy DB values and error text at output; test all three import formats. |
| High (data safety) | EOF immediately after the final manual field left an order saved, before sort/filter choices finished. | Defer persistence until setup finishes and the user explicitly confirms. Test cancellation/exit/EOF at every prompt. |
| Medium (usability/data safety) | No back/cancel command; a valid but mistaken earlier answer required restarting or completing the operation. | Implement `/back`, `/menu`, `/exit`, preserving earlier answers without replaying writes. |
| Medium (resource handling) | Console `readLine()` had no length cap before validation. | Bounded line reader consumes oversized input without building an unbounded string. |
| Test reliability | Windows intermittently failed to delete JUnit temporary directories after assertions, in different database tests. | Report separately from assertion failures. A rerun passed; root cause is not established. Do not disable cleanup or hide the error. |

Checks that already existed and were exercised: prepared SQL parameters, per-connection
foreign keys, transactional import rollback, 8 MiB import limit, 10,000-order limit,
strict JSON/CSV parsing, exact money conversion, and bounded SQLite lock waiting.
No SQL-injection defect was identified in the reviewed parameterized CRUD/import paths.
This is not a claim that the entire application or its dependencies are vulnerability-free.

## 4. Remaining weak spots / explicit non-goals

1. **Local filesystem trust.** Paths are selected by the local operator; no application-level
   sandbox, database encryption, authentication, or per-user authorization exists. Protect
   DB/import/report files using OS permissions. Do not expose this CLI as a network service.
2. **Performance and cancellation.** Educational sorts are O(n²) and may block the UI for
   large batches. Output is unpaginated. Navigation is not available while an algorithm is
   executing. Follow-up: benchmark the 10,000-order boundary, add progress/cancellation and
   pagination without silently replacing the selected educational algorithm.
3. **Navigation replay cost.** `/back` reconstructs the draft from previous accepted answers;
   this can reread a file or rebuild a large manual draft. Only preparation/read operations
   may run inside `ConsoleInput.wizard`; all writes must stay outside it.
4. **No undo after commit.** A confirmed batch remains saved even if later output fails or the
   filter matches zero orders. A future undo feature needs an explicit batch-level contract.
5. **Reports/counters are library utilities.** `OccurrenceCounter` and `ResultFileWriter` are
   tested but not exposed as console actions. Reports are not round-trip import files.
   Concurrent writes to the same report are not serialized; generic formatters are trusted
   application code and may partially write before throwing. Counter thread counts are not
   a user-facing option and are not resource-capped beyond input size.
6. **Database bypass.** Java validation does not migrate old schema checks; direct SQL can
   still insert some characters rejected by the app. Console rendering therefore also escapes
   controls. External SQL clients are outside the app's input-validation trust boundary.
7. **Dependency audit not performed.** Tests and source review do not establish whether
   dependency versions have published advisories. No online vulnerability database was queried.

## 5. Reproducible verification

Run with JDK 21 and Maven (or IntelliJ's bundled Maven):

```bash
mvn clean verify
```

Coverage includes:

- Existing money, builder, sources, validators, comparator, database and console tests.
- `NavigationSafetyTest`: cancellation/exit/EOF at every prompt of a two-order manual
  workflow; back across fields/stages; source changes; declined/accepted confirmation;
  read-without-resave; oversized input; file/random cancellation; terminal output safety.
- `SortContractTest`: 72 algorithm/field/direction/parity combinations, each with 10
  deterministic datasets including duplicate keys and `Long.MAX_VALUE`; compare key order
  with JDK sorting and independently verify no records are lost and odd positions are preserved.
- `ImportSafetyTest`: oversized files, excessive row count, control/format characters.
- Real `Main` process runs with scripted stdin and isolated temporary databases:
  normal manual/file/random/database flows, invalid input, navigation, EOF, and malicious imports.

Example manual interaction (one input per line):

```text
4         # manual source
1         # one order
ORDER-1
PAID
12,34
2         # insertion sort
1         # all orders
3         # amount
1         # ascending
1         # no value filter
1         # confirm save and execute
0         # exit at source menu
```

Comments above are explanatory: do not paste them as part of the input lines.
For navigation testing, replace any answer before confirmation with `/menu`, `/exit`,
or EOF and verify **both** `orders` and `import_batch` remain unchanged. Use `/back` to
edit earlier fields and verify that only the final confirmed data is saved once.
