# csv2md-java

[![Tests](https://github.com/peaceezen0519/csv2md-java/actions/workflows/ci.yml/badge.svg)](https://github.com/peaceezen0519/csv2md-java/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/peaceezen0519/csv2md-java)](https://github.com/peaceezen0519/csv2md-java/releases/latest)
[![Licence: MIT](https://img.shields.io/badge/licence-MIT-blue)](LICENSE)

A Java port of [csv2md](https://github.com/lzakharov/csv2md) by Lev Zakharov, a
command-line tool that converts CSV files into Markdown tables.

The port is tested against the Python program: both run with the same arguments and
input, and their output, error messages and exit codes are compared. It matches
[version 1.10.0 of my copy](https://github.com/peaceezen0519/csv2md/releases/tag/v1.10.0),
which is the original 1.9.0 with a few fixes, apart from the
[differences](#differences-from-the-python-version) below.

## Download

Get [csv2md.jar](https://github.com/peaceezen0519/csv2md-java/releases/latest/download/csv2md.jar) from the latest release. It
needs Java 21 or later, and nothing else:

```
java -jar csv2md.jar cars.csv
```

## Build it yourself

Needs a JDK, version 21 or later. Maven is downloaded by the wrapper.

```
./mvnw package
```

This makes `target/csv2md.jar`, which runs on its own.

## Use

```
$ cat cars.csv
year,make,model
1997,Ford,E350
1996,Jeep,"Grand
Cherokee"

$ java -jar target/csv2md.jar cars.csv --center-aligned-columns 1
| year | make | model             |
| ---- | :--: | ----------------- |
| 1997 | Ford | E350              |
| 1996 | Jeep | Grand<br>Cherokee |
```

It reads standard input if no files are given, and puts a blank line between the tables
if there are several. Blank lines before the header are skipped, and `-c` and `-r` ignore
columns that the table does not have.

`--help` lists the options. They are the same as in the Python version, plus:

| Added option | Effect |
|---|---|
| `--auto-align` | Align columns of numbers right, unless they are centered with `-c` |
| `--max-rows N` | Convert only the first N rows of each file, not counting the header |
| `--sort-by COLUMN` | Sort the rows by a column, such as `2`, or `2:desc` for descending order |
| `-o FILE`, `--output FILE` | Write to this file, unless any input cannot be converted |

A column counts as numbers if every cell below the header is a number, such as `12`,
`-0.5`, `1,234.50` or `7%`, or blank.

`--sort-by` compares columns of numbers by value, and others as text, ignoring case. Blank
cells come last. It is done first, so this shows the newest car, without its year:

```
java -jar target/csv2md.jar cars.csv --sort-by 0:desc --max-rows 1 --columns 1-2
```

| Exit code | Meaning |
|---|---|
| 0 | Converted |
| 1 | The input could not be read or converted, or the output could not be written |
| 2 | Wrong usage |

## How the port is tested

`./mvnw verify` runs the unit tests, then `ParityIT`, which starts the Python program
and the finished jar as separate processes and compares:

- about 110 chosen cases, covering alignment, column selection, malformed CSV, line
  endings, characters outside ASCII, unreadable files and wrong arguments
- 2,000 randomly generated files, with several sets of options
- 60 random inputs on standard input

The random tests use a fixed seed, so a failure can be repeated.

## What took care to match

- **Malformed CSV.** Python reads `"c"d` as `cd`, and accepts a quote that is never
  closed. `CsvParser` follows the state machine in CPython's `csv` module, instead of
  using a CSV library with rules of its own.
- **Line endings.** Python converts `\r\n` to `\n` in files, but not on standard input.
- **Text length.** Python counts an emoji as one character, and Java's `length()`
  counts it as two, which would misalign the table.
- **Option values.** `-c -1` means the last column, although `-1` looks like an option.
  `ArgparseConsumer` gives picocli the rules of Python's `argparse`.

## Differences from the Python version

`ParityIT` checks these too, so that this list stays true.

- The Python version doesn't have the [added options](#use).
- The help text and the usage summary are laid out by picocli.
- The message is worded differently if the input is not valid UTF-8, if a path leads
  through a file as if it were a folder, or if a shortened option is ambiguous.
- File names may come both before and after an option, as in `a.csv -H b.csv`. The
  Python version rejects that.
- Options cannot be shortened, as in `--comp` for `--compact`, if another argument is
  empty.

## Develop

The parity tests need Python 3.14 and the Python version of csv2md in `.venv`:

```
python3.14 -m venv .venv
.venv/bin/pip install -r original-requirements.txt
./mvnw verify
```

## Licence

MIT, as for the original. See [LICENSE](LICENSE).
