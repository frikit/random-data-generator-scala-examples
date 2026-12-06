# domain-munit

The ledger of a small bank in plain Scala 3: accounts with an owner, a currency, a balance that may go down to an
overdraft limit, a status, tags and limits, and transfers between them. The domain keeps its rules in one immutable
`Ledger`; the tests generate thousands of accounts and transfers and check the rules after every step, with MUnit.

Mill 1.4.0 (`//| mill-version` in `build.mill`), Scala 3.3.9, compiled for Java 17, built with JDK 21. It builds on
its own:

```bash
../scripts/install_core.sh && ../scripts/install_scala.sh   # the pinned development builds, once
mill ledger.test
```

## The domain

| Type | What it is |
| --- | --- |
| `Account` | `iban`, a nested `Owner`, `currency`, `balance` and `overdraftLimit` (`BigDecimal`), `status` (`AccountStatus`), `tags: Set[String]`, `limits: Map[String, BigDecimal]`, `nickname: Option[String]` |
| `Owner` | `firstName`, `lastName`, `email`, `phone: Option[String]` |
| `AccountStatus` | `Open` or `Frozen`; a Scala 3 `enum` that extends `java.lang.Enum`, so the JVM sees an enum and core generates it |
| `Transfer` | `from` and `to` IBANs, an `amount`, a `reference: Option[String]` |
| `Ledger` | The accounts by IBAN; `transfer` gives the next ledger or a `Rejection`: the same account, an unknown account, a frozen account, two currencies, an amount that is not positive or has more than two decimals, or a balance that would go below the overdraft limit |

## What the tests show

| Test | Shows | API |
| --- | --- | --- |
| `AccountGenerationSuite` | What core builds for the domain unchanged: the nested case class, `Option` (always a `Some`, unless `objectOptionalEmptyProbability` is raised), `Set`, `Map` of `BigDecimal`, the JVM enum, and an email address for `email`; that its balances already keep the bank's rules but come in one currency, in the millions, and never frozen; what the fixtures' overrides change; and a ledger refusing an overdrawn account and a duplicate IBAN | MUnit `RdgSuite`, `rdg[A]`, `rdgList[A](n)`, `objectOptionalEmptyProbability` |
| `LedgerPropertiesSuite` | Four invariants, each checked after every one of 1,000 generated transfers between 40 generated accounts: every currency's total stays the same, no account goes below its overdraft limit, an accepted transfer moves exactly its amount and touches no other account, and a refused transfer is refused for a reason that holds, with the generated mix reaching every rule (the test freezes one of the 40 accounts itself, since none might be frozen otherwise); and `applyAll` agrees with the steps | `rdgList`, `GeneratorConfig` field overrides, `objectUniqueField` |
| `AcceptedTransfersSuite` | The rules written again without the ledger, and every one of 1,000 generated transfers accepted exactly when they allow it, which also catches an accepted transfer that breaks a rule; and the bounds generated data almost never reaches, written out: an amount of zero, a third decimal, a transfer down to exactly the overdraft limit and one cent past it | `rdgList`, `rdg[A]`, `copy` of generated accounts |
| `SeededLedgerSuite` | A suite pinned with `rdgSeed`; the same seed, numeric or text, gives the same final balances; another seed another ledger; `rdgGenerator[A].lazyList` generating accounts up to the first frozen one, continuing the session's stream | `rdgSeed`, `Rdg.seeded(Long)`, `Rdg.seeded(String)`, `rdgGenerator`, `lazyList` |
| `ReplaySuite` | Runs an unpinned suite whose test fails on the transfers it generated, reads the Mill command the failure printed (it names the test module, `ledger.test`), and runs the suite again with that seed as the command passes it: the replay generates the same transfers | `RdgSuite`'s failure report, `rdg.munit.seed` |

`LedgerFixtures` holds the fixtures. `accounts` and `transfers` take the test's session with `using` and return a
session of their own, built from that session's configuration with field overrides; every generator they add draws
from a named stream of that configuration (`RandomDataGenerator.streamConfig`), so the test's seed decides all of
them and a printed seed replays them:

- `accounts`: an IBAN from core's `Generators.ofIban`, unique in the session (`objectUniqueField("iban")`); a currency
  of two; a balance from 0 to 5,000.00 and an overdraft limit from 0 to 1,000, which transfers can exhaust; one
  account in ten frozen. Every other field is core's.
- `transfers`: two IBANs of the ledger, one in twenty an unknown one; an amount from -500.00 to 3,000.00, so that
  some are not positive. The other fields are core's.

## What core does not give

- **Domain sense.** Core's accounts keep the bank's rules (`balance` and `overdraftLimit` are amounts with two
  decimals), but every one has the currency of the configuration's locale (`Locale.US` unless set), and none is
  frozen: core reads a field named `status` (or `accountStatus`, `orderStatus`) by its name and keeps only the
  constants it knows as lifecycle names (`active`, `inactive`, `pending`, `suspended`, `enabled`, `disabled`, `open`,
  `closed`, `archived`, `deleted`), so `Open` is kept and `Frozen` is not, and every account is `Open`. An enum with
  none of those names, or a field under another name such as `state`, gets all its constants. The overrides give the
  tests the spread they need.
- **Banking identifiers only on request.** `Generators.ofIban` refuses to run unless the configuration allows
  realistic banking identifiers (`bankingSafetyPolicy(BankingSafetyPolicy.REALISTIC_UNCLASSIFIED)`), so that a real
  looking IBAN does not leak from a test by accident; the fixture allows it for its IBAN stream only.
- **`Option` is always a `Some` by default**, since `objectOptionalEmptyProbability` is 0; raise it for `None`s.
  Its content is random text: `phone: Option[String]` and `nickname` are random strings, without name semantics.
- **Shapes the Scala module does not generate**, which this domain avoids: `Option[Int]` and other primitive type
  arguments (use `java.lang.Integer`), generic case classes, plain Scala 3 `enum`s (hence `AccountStatus` extends
  `java.lang.Enum`), and case classes that contain themselves.
- **`Generators.ofInt(min, max)` excludes `max`**: the fixtures pass `max + 1`.

## Running one test with a seed

A failing test prints its seed with commands that replay it, such as:

```bash
mill ledger.test.testOnly 'io.github.frikit.rdg.examples.ledger.LedgerPropertiesSuite' -- "io.github.frikit.rdg.examples.ledger.LedgerPropertiesSuite.no account ever goes below its overdraft limit" -Drdg.munit.seed=<the printed seed>
```
