# Migrating from the `Aql*` names to the `Cql*` names

This release finishes the rename that #176 started. Everything that still said
`Aql` now says `Cql`, including the public Java types, the test classes, the
`exec_js` environment variable and the documentation-generation entry points.
The change is mechanical — no behaviour, no CQL syntax and no option string
changed — but **it is a breaking change** for Java code and `exec_js` scripts
that refer to the old names *by name*.

## 1. Java types

| before | after |
|---|---|
| `catdata.cql.AqlOptions` | `catdata.cql.CqlOptions` |
| `catdata.cql.AqlOptions.AqlOption` | `catdata.cql.CqlOptions.CqlOption` |
| `catdata.cql.AqlProver` | `catdata.cql.CqlProver` |
| `catdata.cql.AqlJs` | `catdata.cql.CqlJs` |
| `catdata.cql.AqlSyntax` | `catdata.cql.CqlSyntax` |
| `catdata.cql.AqlTester` | `catdata.cql.CqlTester` |
| `catdata.cql.AqlCmdLine` | `catdata.cql.CqlCmdLine` |
| `catdata.cql.AqlCmdLineDarpa` | `catdata.cql.CqlCmdLineDarpa` |
| `catdata.cql.exp.AqlTyping` | `catdata.cql.exp.CqlTyping` |
| `catdata.cql.exp.AqlEnv` | `catdata.cql.exp.CqlEnv` |
| `catdata.cql.exp.AqlMultiDriver` | `catdata.cql.exp.CqlMultiDriver` |
| `catdata.cql.exp.AqlParserFactory` | `catdata.cql.exp.CqlParserFactory` |
| `catdata.cql.exp.IAqlParser` | `catdata.cql.exp.ICqlParser` |
| `catdata.cql.exp.AqlStatic` | `catdata.cql.exp.CqlStatic` |
| `catdata.cql.exp.AqlHelp` | `catdata.cql.exp.CqlHelp` |
| `catdata.cql.exp.AqlExamples` | `catdata.cql.exp.CqlExamples` |
| `catdata.cql.exp.AqlInACan` | `catdata.cql.exp.CqlInACan` |
| `catdata.cql.exp.AqlDoc` | `catdata.cql.exp.CqlDoc` |
| `catdata.cql.exp.EasikAql` | `catdata.cql.exp.EasikCql` |

Because these types appear in signatures, the following change too:

- `AqlEnv.typing` / `AqlEnv.defaults` — now `CqlEnv.typing` / `CqlEnv.defaults`,
  typed with `CqlTyping` / `CqlOptions`;
- every `Exp.type(...)` / `Exp.eq(...)`-style override that takes the typing
  context now takes `catdata.cql.exp.CqlTyping`;
- `AqlOptions.initialOptions` is now `CqlOptions.initialOptions`;
- `AqlProver.ProverName` is now `CqlProver.ProverName` (its constants are
  unchanged: `auto`, `free`, `easy`, ...);
- `AqlParserFactory.getParser()` now returns `ICqlParser`;
- on the Easik side: `EasikAql` → `EasikCql`, `easikToAql` → `easikToCql`,
  `aqlToEasik` → `cqlToEasik`.

The test classes were renamed as well (`AqlOptionsTest` → `CqlOptionsTest`,
`AqlTyping`-related tests, `EasikAqlTest` → `EasikCqlTest`, ...). This only
matters if you select tests by name.

## 2. The `exec_js` environment variable: `aql_env` → `cql_env`

`js_env_name` (the option that names the variable bound to the CQL environment
in `exec_js`) now defaults to `cql_env` instead of `aql_env`:

```cql
command c = exec_js {
  "..."
}
```

Scripts written before the rename usually need no change *unless* they read the
environment. A script that says `aql_env` has two options:

1. rename the reference to `cql_env`; or
2. keep the old name by setting the option explicitly — **no code change**:

```cql
command c = exec_js {
  "... use aql_env as before ..."
} options js_env_name = "aql_env"
```

`js_env_name` itself is unchanged: option names are user-visible strings and
were deliberately not renamed. See `resources/open/docs/PragmaExpJs.md`.

## 3. Reflection, `Java.type` and `java_types`

Class names are part of the reflection surface. Anything that loads one of the
renamed classes by string must use the new name:

```java
Class.forName("catdata.cql.CqlOptions");   // was catdata.cql.AqlOptions
```

```cql
typeside T = literal {
  java_types { Opt = catdata.cql.CqlOptions }   // was ...AqlOptions
  ...
}
```

The same applies to `Java.type('...')` calls inside `exec_js` and inside a
typeside's javascript `java_fns`. There is no serialized form of these classes:
`.cql` files, options and data formats store only strings (see below), so no
stored data needs migrating.

## 4. Build and CI entry points

`catdata.cql.exp.AqlHelp` and `catdata.cql.exp.AqlExamples` are the main
classes of the `generateHelp` and `generateExamples` Gradle tasks and are
started by the CI scripts. They are now `catdata.cql.exp.CqlHelp` and
`catdata.cql.exp.CqlExamples`. The Gradle task names themselves are unchanged.

## What did **not** change

- CQL syntax, keywords and `.cql` files;
- every option name (`js_env_name`, `timeout`, `num_threads`, ...): the
  `CqlOption` enum constants are identical to the old `AqlOption` ones;
- `CqlSyntax` enum constants (they name `Exp` forms, not AQL);
- `ProverName` constants and prover selection strings;
- CSV/JSON/XML/JDBC data and import behaviour;
- the layout of the generated `help/` and `examples/` sites.

## How to upgrade

1. `grep -rn 'Aql' <your sources>` and apply the table above; the replacement
   `Aql` → `Cql` is correct for every Java identifier in this project, plus
   `aql_env` → `cql_env`.
2. Recompile Java against the new `cql.jar`. `Aql*` classes are **not** kept as
   deprecated aliases (see below), so old imports will fail loudly.
3. `exec_js`: rename `aql_env` to `cql_env`, or add
   `options js_env_name = "aql_env"` to keep the old name.
4. Typesides that use `java_types` / `java_fns` with a renamed class: update
   the fully-qualified name.
5. Build scripts that launch `catdata.cql.exp.AqlHelp` / `AqlExamples`: point
   them at `CqlHelp` / `CqlExamples`.

## Why there are no `Aql*` aliases

The old types are `final` classes (`CqlOptions`, `CqlEnv`, `CqlMultiDriver`,
`CqlDoc`, `CqlExamples`), enums (`CqlSyntax`, `CqlOption`), and they hold
mutable global state (`CqlOptions.initialOptions`, the parser mode behind
`CqlParserFactory.getParser`). An alias would have to be a second class with
its own copy of that state, and enum constants cannot be aliased at all, so
old and new code would silently disagree. issue #148 asks for *every* reference
to be gone; one clean break plus this note is the smaller, safer change.

## Checking

- `git grep -n -P '\bAql' -- src` is empty on this tree.
- `CqlOptionsTest#givesTheDocumentedDefaults` asserts the `js_env_name` default
  is `cql_env`.
- `JsPragmaTest` covers both the new default and the
  `options js_env_name = "aql_env"` escape hatch.
