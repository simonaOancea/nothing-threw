# nothing-threw

Nine situations in a Spring Boot application where something goes wrong and no exception reaches the caller.

Each one is a claim, not a fact. Every claim is checked by tests that run against a real PostgreSQL and read the database directly. Where a claim did not hold, the test asserts what happened instead, and the README says so.

This project does not argue that a case is a pitfall, or that it is just a setting you are meant to choose. Each section shows what happens, which test shows it, and who decided it.

## Versions

Looked up on start.spring.io and Maven Central on 19 December 2026. All are the latest GA releases on that day.

- Java 25 (the latest LTS)
- Spring Boot 4.2.1
- Spring Framework 7.1.1
- Spring Data JPA 4.2.1
- Hibernate ORM 7.4.18.Final
- Spring Modulith 2.2.0
- PostgreSQL JDBC driver 42.7.15
- PostgreSQL 17 (`postgres:17-alpine`), started by Testcontainers 2.0.5
- JUnit 6.1.3, Jackson 3.1.9
- Maven, through the wrapper

## How to run the tests

Docker has to be running. Then:

```
./mvnw test
```

That runs 86 tests in about a minute and a half. Each Spring test context gets its own PostgreSQL container on a random host port, so port 5432 on your machine stays free.

## How the code is laid out

- `src/main/java/dev/nothingthrew/domain` is the shared domain: `Customer`, `Order`, `AuditEntry`. The three entities use three different id strategies on purpose. Case 4 needs them.
- `src/main/java/dev/nothingthrew/caseN_…` holds the production code of one case. Each package can be read on its own.
- `src/test/java/dev/nothingthrew/caseN_…` holds the tests of that case.
- Tests never check a result through the same persistence context. They read the row with `JdbcTemplate`, outside any transaction.

There are two test setups:

- `@PlainSpringTest` starts the application with Spring Modulith's event publication registry switched off (`src/test/resources/plain-spring.properties`). Cases 1 to 7 use it, because they are claims about Spring Framework and Hibernate. With the registry on, Modulith tracks every `@TransactionalEventListener`, not only its own.
- `@ModulithTest` starts the application as the classpath configures it, with the registry on. Cases 8 and 9 use it, and so does one extra test in case 6.

## Summary

"Who decided" uses four answers: a setting you wrote, a setting overridden by other code, a framework default, or a consequence of your own design.

| Case | Reproduced? | The test that proves it | The change that makes it loud or fixes it | Who decided the behaviour you got |
|---|---|---|---|---|
| 1. Self-invocation skips the proxy | yes | `SelfInvocationTest.selfInvokedRequiresNewAuditRollsBackTogetherWithTheOrder` | Fix: call the method through another bean (`requiresNewAuditCalledThroughAnotherBeanSurvivesTheRollback`). No way to make the self-call loud is tested here. | A framework default (proxy mode). The setting you wrote is never read. |
| 2. The joining method's settings are ignored | yes | `JoinedSettingsTest.joiningMethodSilentlyLosesItsIsolationLevel`, `…ItsReadOnlyFlag`, `…ItsTimeout`, `readWriteMethodJoiningAReadOnlyCallerSilentlyRunsReadOnly` | Loud for two of four: `setValidateExistingTransaction(true)` rejects an isolation mismatch and a read-write method inside a read-only caller. It does not catch a read-only method inside a read-write caller, or a timeout (`JoinedSettingsWithValidationTest`). | A setting you wrote, overridden by other code (the caller's transaction). Staying silent about it is a framework default. |
| 3. A read-only caller calls a method that writes | yes | `ReadOnlyCallerTest.readOnlyCallerSilentlyDropsCalleeWrite` | Loud: `setValidateExistingTransaction(true)` (`ReadOnlyCallerWithValidationTest.validationMakesTheWritingCalleeThrowInsideAReadOnlyCaller`) | A setting overridden by other code (the caller's `readOnly = true` wins over the callee's `@Transactional`). |
| 4. `readOnly` drops the write | partly | Changed entity, silent: `ReadOnlyWriteTest.readOnlyTransactionSilentlyDropsTheChangeToAManagedEntity`. New entity with IDENTITY, not silent: `newEntityWithIdentityIdIsRejectedByPostgres`. New entity with SEQUENCE, depends: `newEntityWithPooledSequenceIdIsSilentlyDroppedWhileThePoolHasIds`. Over HTTP: `ReadOnlyWriteOverHttpTest.renameEndpointAnswers200WithTheNewNameWhileTheRowKeepsTheOldOne` | Fix: `@Transactional` on the method that writes (`readWriteTransactionOnTheMethodWritesTheChange`). Loud: for a changed entity, nothing I tried inside Spring or Hibernate. Only a test that reads the row. | A setting you wrote (`readOnly = true` on the class). Hibernate carries it out, PostgreSQL enforces it for SQL. |
| 5. A write after commit goes nowhere | yes | `AfterCommitWriteTest.saveInATransactionalServiceCalledAfterCommitNeverReachesTheDatabase` | Fix: `REQUIRES_NEW` on the service (`requiresNewOnTheServiceWritesTheAuditEntry`). Loud at startup, only when `@Transactional` sits on the listener method itself (`TransactionalListenerRefusedAtStartupTest`). | A framework default, twice: the listener's default phase (after commit) and the service's default propagation (join). |
| 6. No transaction, no listener | yes | `NoTransactionNoListenerTest.eventPublishedWithoutATransactionNeverReachesTheListener` | Runs anyway: `fallbackExecution = true`. Loud: `Propagation.MANDATORY` on the publisher, or a listener that checks for a transaction itself. In the log: one DEBUG line. | A framework default (`fallbackExecution = false`) meeting a consequence of your own design (publishing outside a transaction). |
| 7. Tests that roll back hide commit-time behaviour | partly | Green while wrong: `RollbackTestHidesTheReadOnlyBugTest.naturalRollbackTestIsGreen_theRenameLooksLikeItWorks` | For that test, an explicit flush and committing the test transaction do **not** make it fail. Only running without the test transaction does. Flush and commit do work for the constraint scenario from Spring's reference (`RollbackTestHidesTheConstraintViolationTest`). | A setting you wrote (`@Transactional` on the test). It overrides the service's setting, and it rolls back by framework default. |
| 8. Spring Modulith: a failing listener | yes | `ModulithDefaultsTest.failingListenerLeavesAFailedPublicationWhileTheCallerSeesNothing`, `nothingRetriesTheFailedPublicationByDefault` | You switch on what you need: `FailedEventPublications.resubmit(…)`, the staleness monitor, republish on restart, an abandon policy. One test class each. | A framework default. The reference documents it as a design choice. |
| 9. Renames after events are stored | yes | `RenamesAfterEventsAreStoredTest` (field, listener method, event class) | Catch it before production: `StoredEventContractTest`. Rename-proof listener id: `@ApplicationModuleListener(id = "…")`. | A consequence of your own design: stored rows hold class, method and field names. |

---

## Case 1. Self-invocation skips the proxy

**What you'd expect.** `audit()` is declared `REQUIRES_NEW`. So the audit entry should survive when the order rolls back.

**What happens.** The audit entry rolls back together with the order. The only exception is the business exception you threw yourself.

- `selfInvokedRequiresNewAuditRollsBackTogetherWithTheOrder`: the order fails, and `audit_log` has 0 rows.
- `happyPathLooksFine_orderAndAuditRowAreBothWritten`: the test a team would naturally write. On the happy path both rows are there, so it stays green.
- `requiresNewAuditCalledThroughAnotherBeanSurvivesTheRollback`: the same method on another bean. The order fails, and `audit_log` has 1 row.

**Why.** The Spring reference, [Using @Transactional](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html):

> In proxy mode (which is the default), only external method calls coming in through the proxy are intercepted. This means that self-invocation (in effect, a method within the target object calling another method of the target object) does not lead to an actual transaction at runtime even if the invoked method is marked with `@Transactional`.

**Read.** `case1_selfinvocation/SelfCallingOrderService.java`, then `DelegatingOrderService.java` and `AuditService.java`.

**The change.** Move the method to another bean. This project does not test a way to make the self-call loud. The same reference page suggests AspectJ mode, and that is not tested here either.

**Who decided.** A framework default. Proxy mode is the default, and in proxy mode the annotation on a self-called method is never read.

---

## Case 2. The joining method's settings are ignored

**What you'd expect.** A method that declares `isolation = SERIALIZABLE`, `readOnly = true` or `timeout = 1` runs with those settings.

**What happens.** It does when you call it directly. When the caller already has a transaction, the method joins it and its own settings are dropped. Nothing throws. The tests ask PostgreSQL itself which isolation level and read-only state the query runs in.

| Declared on the callee | Called directly | Joined to the caller's transaction | Joined, with `setValidateExistingTransaction(true)` |
|---|---|---|---|
| `isolation = SERIALIZABLE` | serializable | read committed, silent | throws `IllegalTransactionStateException` |
| `readOnly = true`, caller is read-write | read-only | read-write, silent | read-write, still silent |
| read-write, caller is `readOnly = true` | read-write | read-only, silent | throws `IllegalTransactionStateException` |
| `timeout = 1`, method runs 1.5 seconds | throws `TransactionTimedOutException` | no timeout, silent | no timeout, still silent |

- Column 2: `JoinedSettingsTest.calledDirectly_…` (four tests).
- Column 3: `JoinedSettingsTest.joiningMethodSilentlyLosesItsIsolationLevel`, `joiningMethodSilentlyLosesItsReadOnlyFlag`, `readWriteMethodJoiningAReadOnlyCallerSilentlyRunsReadOnly`, `joiningMethodSilentlyLosesItsTimeout`.
- Column 4: `JoinedSettingsWithValidationTest` (four tests).

**Why.** The Spring reference, [Transaction Propagation](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html#tx-propagation-required). The sentence from the brief is unchanged in the current docs:

> By default, a participating transaction joins the characteristics of the outer scope, silently ignoring the local isolation level, timeout value, or read-only flag (if any). Consider switching the `validateExistingTransaction` flag to `true` on your transaction manager if you want isolation level declarations to be rejected when participating in an existing transaction with a different isolation level. This non-lenient mode also rejects read-only mismatches (that is, an inner read-write transaction that tries to participate in a read-only outer scope).

And the javadoc of [`setValidateExistingTransaction`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/support/AbstractPlatformTransactionManager.html#setValidateExistingTransaction(boolean)):

> Default is "false", leniently ignoring inner transaction settings, simply overriding them with the outer transaction's characteristics. Switch this flag to "true" in order to enforce strict validation.

**Read.** `case2_joinedsettings/StockService.java` (the callee), `CheckoutService.java` (the caller), `ValidateExistingTransaction.java` (the switch).

**The change.** One bean: `ValidateExistingTransaction.java`. It catches two of the four mismatches. The docs name those two. They say nothing about the other two, and the tests show they stay silent.

**Who decided.** A setting you wrote, overridden by other code: the caller's transaction wins. That this happens silently is a framework default.

---

## Case 3. A read-only caller calls a method that writes

**What you'd expect.** `VisitCounter.recordVisit()` is `@Transactional` and changes a managed entity. Hibernate should write the change at commit.

**What happens.** Called from a `readOnly = true` method, the change never reaches the database. Nothing throws. The caller even gets the new value back.

- `calleeOnItsOwnWritesTheVisit`: called directly, `visits` is 1 in the database.
- `readOnlyCallerSilentlyDropsCalleeWrite`: called from the read-only method, the returned profile says 1 visit and the row says 0.
- `readOnlyCallerMakesPostgresRejectTheSameWriteSentAsSql`: the same write as an SQL `UPDATE` through `JdbcTemplate` is not silent. PostgreSQL answers "cannot execute UPDATE in a read-only transaction".
- `ReadOnlyCallerWithValidationTest.validationMakesTheWritingCalleeThrowInsideAReadOnlyCaller`: with `setValidateExistingTransaction(true)` the call throws `IllegalTransactionStateException`.

**Why.** It is case 2 again: the callee joins the caller's read-only transaction (same quote). What a read-only transaction then does with a changed entity is case 4.

**Read.** `case3_readonlycaller/CustomerProfileService.java` and `VisitCounter.java`.

**The change.** `setValidateExistingTransaction(true)` makes it loud. It names the method that wanted to write.

**Who decided.** A setting overridden by other code. The caller's `readOnly = true` wins over the callee's plain `@Transactional`.

---

## Case 4. `readOnly` drops the write

The service has `@Transactional(readOnly = true)` on the class, meant for its finders. One method that writes has no `@Transactional` of its own, so it inherits the class-level setting.

**What you'd expect.** Either the write goes through, or something complains.

**What happens with a changed managed entity.** Neither.

- `readOnlyTransactionSilentlyDropsTheChangeToAManagedEntity`: `rename()` returns a customer called "Grace". The row still says "Ada". Nothing throws.
- `callingSaveOnTheChangedEntityDoesNotHelp`: an extra `repository.save()` changes nothing.
- `ReadOnlyWriteOverHttpTest.renameEndpointAnswers200WithTheNewNameWhileTheRowKeepsTheOldOne`: over real HTTP, the endpoint answers `200` with `{"id":…,"name":"Grace"}` while the row says "Ada".

**What happens with a new entity.** It depends on how the id is generated.

| Id generation | Entity | What happens | Test |
|---|---|---|---|
| IDENTITY | `AuditEntry` | Not silent. Hibernate has to INSERT to get the id, and PostgreSQL rejects it: "cannot execute INSERT in a read-only transaction". | `newEntityWithIdentityIdIsRejectedByPostgres` |
| SEQUENCE, one database call per id (`allocationSize = 1`) | `Customer` | Not silent. PostgreSQL rejects the id fetch: "cannot execute nextval() in a read-only transaction". | `newEntityWithSequenceIdFetchedPerInsertIsRejectedByPostgres` |
| SEQUENCE, Hibernate's default pool of 50 ids | `Order` | Silent while Hibernate still has ids in memory. `save()` returns an order with an id, and no row is written. | `newEntityWithPooledSequenceIdIsSilentlyDroppedWhileThePoolHasIds` |
| the same, when the pool is used up | `Order` | Not silent. The next save has to fetch ids, and PostgreSQL rejects it. | `pooledSequenceSaveTurnsLoudOnlyWhenThePoolRunsDry` |

**Why.** Three layers each do their part.

Spring treats `readOnly` as a hint. The javadoc of [`@Transactional.readOnly`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/annotation/Transactional.html#readOnly()):

> This just serves as a hint for the actual transaction subsystem; it will not necessarily cause failure of write access attempts. A transaction manager which cannot interpret the read-only hint will not throw an exception when asked for a read-only transaction but rather silently ignore the hint.

With JPA, Spring switches Hibernate to manual flushing. `insideAReadOnlyTransactionHibernateFlushesManuallyAndStopsTrackingLoadedEntities` shows the flush mode is `MANUAL`, the loaded entity is read-only, and Hibernate's own `isDirty()` says no after the change. The code is in [`HibernateJpaDialect`](https://github.com/spring-projects/spring-framework/blob/v7.1.1/spring-orm/src/main/java/org/springframework/orm/jpa/vendor/HibernateJpaDialect.java), with the comment "We should suppress flushing for a read-only transaction."

Hibernate documents what a read-only entity is. The javadoc of [`Session.setDefaultReadOnly`](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Session.html#setDefaultReadOnly(boolean)):

> Read-only entities are not dirty-checked, and snapshots of persistent state are not maintained. Read-only entities can be modified, but a modification to a field of a read-only entity is not made persistent.

PostgreSQL enforces read-only for any SQL that does reach it. That is why IDENTITY and a sequence fetch are loud, and a change that Hibernate never sends is not.

**Open question: what makes it loud?** For a changed managed entity, nothing I tried inside Spring or Hibernate.

| Tried | Result | Test |
|---|---|---|
| Explicit flush (`saveAndFlush`), service called directly | Silent. Nothing written, nothing thrown. | `evenAnExplicitFlushWritesNothingAndThrowsNothing` |
| The same flush behind an HTTP request, `spring.jpa.open-in-view` at its default (on) | Loud. PostgreSQL rejects the UPDATE, the endpoint answers `500`. | `ReadOnlyWriteOverHttpTest.withOpenInViewAnExplicitFlushIsRejectedByPostgresAndTheEndpointAnswers500` |
| The same flush over HTTP with `spring.jpa.open-in-view=false` | Silent again, `200`. | `ReadOnlyWriteOverHttpWithoutOpenInViewTest.withoutOpenInViewTheExplicitFlushIsSilentAgainAndTheEndpointAnswers200` |
| `setValidateExistingTransaction(true)`, change left to dirty checking | Silent. No joining method is called, so nothing is validated. | `ReadOnlyWriteWithValidationTest.validationDoesNotCatchAChangeLeftToDirtyChecking` |
| `setValidateExistingTransaction(true)`, with a `repository.save()` call | Loud. Spring Data's `save()` is itself a read-write `@Transactional` method joining a read-only one. | `ReadOnlyWriteWithValidationTest.validationMakesRepositorySaveThrowInsideAReadOnlyTransaction` |
| Asking Hibernate whether anything is dirty | It says no. | `insideAReadOnlyTransactionHibernateFlushesManuallyAndStopsTrackingLoadedEntities` |
| Writing with SQL instead of JPA | Loud. PostgreSQL rejects it. | case 3, `readOnlyCallerMakesPostgresRejectTheSameWriteSentAsSql` |
| A test that reads the row outside the transaction | Catches it. | every test above |

The open-in-view rows are the odd ones. From the source: `HibernateJpaDialect` only marks entities read-only for an `EntityManager` that the transaction created itself. With open-in-view the `EntityManager` belongs to the web request.

**Read.** `case4_readonlywrite/CustomerService.java` and `CustomerController.java`.

**The change.** `@Transactional` on the method that writes: `renameInReadWriteTransaction()`, proved by `readWriteTransactionOnTheMethodWritesTheChange`.

**Who decided.** A setting you wrote: `readOnly = true` on the class. Hibernate carries it out for entities, PostgreSQL enforces it for SQL, and your id strategy decides which of the two a new entity meets.

---

## Case 5. A write after commit goes nowhere

A `@TransactionalEventListener` (default phase: after commit) calls a `@Transactional` service that saves an audit entry.

**What you'd expect.** The order is committed, then the audit entry is saved.

**What happens.** The order is there. The audit entry is not. Nothing throws.

| Variant (package under `case5_aftercommit`) | Audit row written? | What the caller sees | Test |
|---|---|---|---|
| `broken`: listener calls a `@Transactional` service that calls `save()` | no | nothing | `AfterCommitWriteTest.saveInATransactionalServiceCalledAfterCommitNeverReachesTheDatabase` |
| `flushed`: the same with `saveAndFlush()` | no | nothing. The log has an ERROR: "TransactionSynchronization.afterCompletion threw exception … No active transaction" | `explicitFlushAfterCommitFailsButTheFailureIsOnlyLogged` |
| `jdbc`: the same service writing with plain SQL | **yes** | nothing | `plainSqlWriteAfterCommitDoesReachTheDatabase` |
| `fixed`: `REQUIRES_NEW` on the service | yes | nothing | `requiresNewOnTheServiceWritesTheAuditEntry` |
| `refused`: `@Transactional` directly on the listener method | n/a | the application does not start | `TransactionalListenerRefusedAtStartupTest.applicationRefusesToStartWithATransactionalAfterCommitListener` |

`AuditOnOrderPlacedUnitTest.listenerRecordsAnAuditEntryForThePlacedOrder` is the test a team would naturally write for the listener: a mock, and a check that the service was called. It is green for the broken variant.

**Why.** The javadoc of [`TransactionSynchronization.afterCommit`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/support/TransactionSynchronization.html#afterCommit()). The text from the brief is unchanged:

> NOTE: The transaction will have been committed already, but the transactional resources might still be active and accessible. As a consequence, any data access code triggered at this point will still "participate" in the original transaction, allowing to perform some cleanup (with no commit following anymore!), unless it explicitly declares that it needs to run in a separate transaction. Hence: Use `PROPAGATION_REQUIRES_NEW` for any transactional operation that is called from here.

The javadoc of [`afterCompletion`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/support/TransactionSynchronization.html#afterCompletion(int)), which is where the logged error in the `flushed` variant comes from, says about exceptions:

> `RuntimeException` - in case of errors; will be logged but not propagated (note: do not throw TransactionException subclasses here!)

The startup refusal is this message from [`RestrictedTransactionalEventListenerFactory`](https://github.com/spring-projects/spring-framework/blob/v7.1.1/spring-tx/src/main/java/org/springframework/transaction/annotation/RestrictedTransactionalEventListenerFactory.java):

> @TransactionalEventListener method must not be annotated with @Transactional unless when declared as REQUIRES_NEW or NOT_SUPPORTED

From the source: the check looks at the listener method and its class. The `broken` variant has its `@Transactional` one call further away, on the service, and the application starts with it.

**Read.** `case5_aftercommit/broken/` (three small files). Then compare `fixed/AuditService.java`: one attribute differs.

**The change.** `@Transactional(propagation = Propagation.REQUIRES_NEW)` on the service.

**Who decided.** A framework default, twice. The listener's default phase is after commit, and the service's default propagation is to join.

---

## Case 6. No transaction, no listener

`OrderImporter.importOrder()` has no `@Transactional`. It saves an order, then publishes an event.

**What you'd expect.** The listener sends the confirmation.

**What happens.** The order is saved. The listener is never called. Nothing throws.

- `eventPublishedWithoutATransactionNeverReachesTheListener`: 1 order row, no confirmation sent.
- `sameEventPublishedInsideATransactionReachesTheListener`: the same code inside a transaction does send it.
- `fallbackExecutionRunsTheListenerWithoutATransaction`: a second listener with `fallbackExecution = true` runs without a transaction too.

**What is logged.**

- `atTheDefaultLogLevelTheDiscardLeavesNoTraceInTheLog`: at Spring Boot's default log level, nothing.
- `theDiscardIsLoggedAtDebugLevel`: with the logger `org.springframework.transaction.event.TransactionalApplicationListenerMethodAdapter` at DEBUG, one DEBUG line: "No transaction is active - skipping …".

**Why.** The javadoc of [`@TransactionalEventListener`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/event/TransactionalEventListener.html). The sentence from the brief is unchanged:

> If the event is not published within an active transaction, the event is discarded unless the `fallbackExecution()` flag is explicitly set.

The reference says the same, in [Transaction-bound Events](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html):

> If no transaction is running, the listener is not invoked at all, since we cannot honor the required semantics. You can, however, override that behavior by setting the `fallbackExecution` attribute of the annotation to `true`.

**Open question: can the discard be made loud?** Yes, in two ways I tried, and neither is a switch on the listener.

| Tried | Result | Test |
|---|---|---|
| `Propagation.MANDATORY` on the publishing method | Throws `IllegalTransactionStateException` before anything is saved. 0 order rows. | `mandatoryPropagationOnThePublisherThrowsWhenThereIsNoTransaction` |
| A listener with `fallbackExecution = true` that throws when no transaction is active (`loud/SendConfirmationEmail.java`) | The caller gets the exception. But the order was already committed: 1 order row. | `strictListenerThrowsWhenTheEventIsPublishedWithoutATransaction` |
| The same listener when there is a transaction | Still runs after commit, as before. | `strictListenerStillRunsAfterCommitWhenThereIsATransaction` |
| Spring Modulith's event publication registry switched on | Not loud, but not gone either. The listener is still not called, and a row stays behind in `event_publication` with status `PUBLISHED` and no completion date. | `DiscardedEventWithModulithRegistryTest.withTheRegistryTheDiscardedEventLeavesAPublishedRowBehind` |

**Read.** `case6_notransaction/OrderImporter.java`, `SendConfirmationEmail.java`, `NotifyWarehouse.java`, then `loud/`.

**Who decided.** A framework default (`fallbackExecution = false`) meeting a consequence of your own design (the event is published outside a transaction).

---

## Case 7. Tests that roll back hide commit-time behaviour

A `@Transactional` test runs inside a transaction that is rolled back at the end. Three experiments.

### 7a. The read-only bug from case 4

- `naturalRollbackTestIsGreen_theRenameLooksLikeItWorks`: the natural test. It calls `rename()` and reads the customer back through the repository. It is green, although case 4 shows the write is lost in production.
- `insideATestTransactionAReadOnlyServiceMethodRunsReadWrite`: why. The service joins the test's read-write transaction, so its `readOnly = true` is ignored (case 2).

Then each change to that test:

| Change to the natural test | Does it fail now? | Test |
|---|---|---|
| Add an explicit `flush()` and `clear()` | No. Still green. | `addingAnExplicitFlushKeepsItGreen` |
| Commit the test transaction with `TestTransaction` | No. Still green, and the row is really written. That never happens in production. | `committingTheTestTransactionKeepsItGreen_andReallyWritesTheRow` |
| End the test transaction with `TestTransaction` before calling the service | Yes. | `endingTheTestTransactionBeforeTheCallMakesTheNaturalAssertionFail` |
| Remove `@Transactional` from the test | Yes. | `withoutATestTransactionTheNaturalAssertionFails` |

So for this bug, flushing and committing do not help. The test transaction itself changes what the service does. Only taking it away shows the real behaviour.

"Fails" is asserted as: the natural assertion throws `AssertionError`. The suite stays green.

### 7b. The scenario from Spring's testing reference

This one is not one of the cases above. It is here because it is the scenario the reference describes, and because flush and commit do work for it. `customers.email` is unique, and `SignupService.signUp()` is called twice with the same email.

| Test setup | Result | Test |
|---|---|---|
| The natural `@Transactional` test | Green. The second INSERT is never sent. | `naturalRollbackTestIsGreen_aTakenEmailLooksAccepted` |
| Add an explicit flush | Fails: "duplicate key value violates unique constraint" | `addingAnExplicitFlushMakesItFail` |
| Commit with `TestTransaction` | Fails the same way, at commit. | `committingTheTestTransactionMakesItFail` |
| No test transaction | The second `signUp()` throws `DataIntegrityViolationException`. | `withoutATestTransactionTheSecondSignUpThrows` |

### 7c. After-commit listeners

- `inARollbackTestTheAfterCommitListenerNeverRuns`: the working listener from case 5 writes nothing inside a rollback test. Nothing commits, so it is never called.
- `afterCommittingTheTestTransactionTheListenerHasRun`: after `TestTransaction.flagForCommit()` and `end()`, the audit row is there.

**Why.** The Spring reference on false positives, in [Transaction Management](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html#testcontext-tx-false-positives) of the TestContext framework:

> When you test application code that manipulates the state of a Hibernate session or JPA persistence context, make sure to flush the underlying unit of work within test methods that run that code. Failing to flush the underlying unit of work can produce false positives: Your test passes, but the same code throws an exception in a live, production environment.

That advice covers 7b: code that throws at flush time. 7a is a different kind of false positive. Nothing throws in production either, and a flush does not expose it.

**Read.** `src/test/java/dev/nothingthrew/case7_rollbacktests/`, three test classes. The only production code is `case7_rollbacktests/SignupService.java`.

**Who decided.** A setting you wrote: `@Transactional` on the test. It overrides the service's own setting (7a), and it rolls back by framework default (7b, 7c).

---

## Case 8. Spring Modulith: what it records when a listener fails, and what you have to set up

Everything here is documented behaviour. The reference states it as a design choice, and this section presents it as one.

**What happens with every setting at its default** (`ModulithDefaultsTest`).

- `successfulListenerCompletesThePublicationAndTheRowStaysInTheTable`: status `COMPLETED`, a completion date, 1 attempt. The row stays.
- `failingListenerLeavesAFailedPublicationWhileTheCallerSeesNothing`: the caller gets no exception. The row has status `FAILED`, no completion date, 1 attempt. The log has an INFO line from Modulith ("… failed with message warehouse is down. Leaving event publication uncompleted.") and an ERROR line from Spring's async support ("Unexpected exception occurred invoking async method").
- `nothingRetriesTheFailedPublicationByDefault`: the warehouse comes back. For the three seconds the test waits, nobody calls it again and the row stays `FAILED`.
- `hangingListenerStaysInProcessingByDefault`: a listener that hangs stays `PROCESSING` for the three seconds the test waits.
- `resubmitWhileTheListenerStillFailsLeavesItFailedHoweverOftenYouTry`: with no abandon policy, four attempts leave it `FAILED` with 4 attempts.

**Why.** The Spring Modulith reference, [Working with Application Events](https://docs.spring.io/spring-modulith/reference/events.html#publication-registry). Both sentences from the brief are unchanged in the 2.2 docs:

> In case the listener fails, the log entry stays untouched so that retry mechanisms can be deployed depending on the application's needs.

> If all of published, processing, and resubmitted are zero (default), the Staleness Monitor does not register the scheduled task and no automatic marking as failed occurs.

And about completed rows, from [Event Publication Completion](https://docs.spring.io/spring-modulith/reference/events.html#publication-registry.completion):

> A consequence of this is that you'll need to put some code in place that will periodically purge old, completed EventPublications.

**What you can switch on.**

| Mechanism | How you switch it on | What the test shows | Test |
|---|---|---|---|
| Resubmit | Call `FailedEventPublications.resubmit(ResubmissionOptions.defaults())` yourself, from a scheduler or an endpoint. | The listener runs again. The row becomes `COMPLETED` with 2 attempts. | `ModulithDefaultsTest.resubmitRunsTheFailedListenerAgainAndCompletesThePublication` |
| Staleness monitor | `spring.modulith.events.staleness.processing=1s` and `…check-interval=1s` | A publication whose listener hangs is marked `FAILED` while the listener is still running. | `StalenessMonitorTest.stalenessMonitorMarksAHangingPublicationAsFailed` |
| Staleness monitor, then resubmit | as above, plus a `resubmit(…)` call | The monitor only marks. After a resubmit the listener ran twice for the same order: the hanging call and the new one. | `StalenessMonitorTest.afterTheMonitorMarkedItFailedResubmitRunsTheListenerASecondTime` |
| Republish on restart | `spring.modulith.events.republish-outstanding-events-on-restart=true` | Without the property, a `FAILED` row stays `FAILED` after a restart and the listener is not called. With it, the listener runs at startup and the row becomes `COMPLETED`. At shutdown the log lists what is left: "Shutting down with the following publications left unfinished:". | `RepublishOnRestartTest` (two tests) |
| Abandon after N attempts (new in 2.2) | `spring.modulith.events.resubmission.abandon-after-attempts=2` | The row becomes `ABANDONED` and `resubmit(…)` no longer picks it up, even when the warehouse is back. It happened on the **third** failure, not the second (see Surprises). | `AbandonAfterAttemptsTest.withAbandonAfterTwoAttemptsThePublicationIsAbandonedOnItsThirdFailure` |
| Abandon policy bean (new in 2.2) | A bean of type `AbandonPolicy` | The policy returns `ABANDON` for this event, and the row is `ABANDONED` on its first failure. | `AbandonPolicyBeanTest.policyBeanAbandonsThePublicationOnItsFirstFailure` |

The staleness monitor needs Spring's scheduling to be on.

- `StalenessMonitorWithoutSchedulingTest.withoutSchedulingTheStalenessPropertiesDoNothing`: the same two properties, with `spring.modulith.moments.enabled=false`. The hanging publication stays `PROCESSING`. Nothing complains.
- `StalenessMonitorWithOwnSchedulingTest.withEnableSchedulingTheStalenessMonitorRunsAgain`: add `@EnableScheduling`, and the monitor runs again.

From the source: in this application the only `@EnableScheduling` is inside Modulith's [`MomentsAutoConfiguration`](https://github.com/spring-projects/spring-modulith/blob/2.2.0/spring-modulith-moments/src/main/java/org/springframework/modulith/moments/autoconfigure/MomentsAutoConfiguration.java), which comes with `spring-modulith-starter-core`.

The reference on the abandon policy, [Abandoning failed publications](https://docs.spring.io/spring-modulith/reference/events.html#publication-registry.lifecycle.abandoning):

> That property defaults to -1, which disables the framework-provided default so that, without any AbandonPolicy bean registered, publications are never abandoned and behave exactly as before 2.2.

**Read.** `case8_modulith/OrderCompletion.java`, `ReserveStock.java` (the listener), `Warehouse.java` (a stand-in for a remote system that can be down or hang).

**Who decided.** A framework default, documented as a design choice: Modulith records the failure and leaves the retry policy to you.

---

## Case 9. Renames after events are stored

This is not a default. It follows from storing events.

`storedPublicationNamesTheListenerMethodAndTheEventClassAndTheEventFields` shows what one row in `event_publication` holds:

- `listener_id`: `dev.nothingthrew.case9_renames.NotifyCustomer.on(dev.nothingthrew.case9_renames.Shipping$OrderShipped)`
- `event_type`: `dev.nothingthrew.case9_renames.Shipping$OrderShipped`
- `serialized_event`: `{"orderId":7,"trackingCode":"TRK-7"}`

A rename cannot be replayed inside one code base. So each test inserts the row that the previous version of the code would have left behind, and lets today's code resubmit it.

| What was renamed | What happens on `resubmit(…)` | Loud? | Test |
|---|---|---|---|
| An event field (`trackingNumber` became `trackingCode`) | The listener runs with `trackingCode == null`. It sends "Order 7 shipped, tracking code null". The row is marked `COMPLETED`. | No. | `renamedEventFieldArrivesAsNullAndThePublicationIsMarkedCompleted` |
| The listener method (`onOrderShipped` became `on`) | The listener is not called. `resubmit(…)` returns normally. The row stays `FAILED`, on every later resubmit too. | Only in the log, as an ERROR: "Listener … not found! Skipping invocation and leaving event publication … failed." | `renamedListenerMethodIsOnlyLoggedAndThePublicationStaysFailedForever` |
| The event class (not in the brief, added) | `resubmit(…)` throws: "Unable to locate named class …". A second, healthy `FAILED` row in the same table is not resubmitted either. | Yes, and it blocks every other resubmission. | `renamedEventClassMakesResubmitThrowAndBlocksTheHealthyPublicationToo` |

**Why.** The Spring Modulith reference, [Event Serializer](https://docs.spring.io/spring-modulith/reference/events.html#publication-registry.serialization):

> Each log entry contains the original event in serialized form.

`StoredEventContractTest.applicationsMapperReadsTheOldPayloadWithoutComplaining` shows the mechanism for the field: the application's own Jackson mapper reads the old JSON, ignores the property it does not know, and leaves the new field `null`.

**Tests that would catch it** (`StoredEventContractTest`).

- `strictReaderRejectsThePayloadStoredBeforeTheRename` and `strictReaderAcceptsThePayloadStoredByTodaysCode`: keep a stored payload as a test fixture (`src/test/resources/stored-events/`) and read it with unknown properties forbidden. The old payload fails with `UnrecognizedPropertyException` naming `trackingNumber`.
- `listenerIdsMatchTheApprovedList`: every listener id in the application is compared with a checked-in list (`src/test/resources/approved-listener-ids.txt`). Renaming a listener class, method or event type breaks this test.
- `storedRowWhoseListenerWasRenamedShowsUpAsAnOrphan`: compare the listener ids in incomplete rows with the listeners that exist. The renamed one shows up.

**The change.** For listeners, `listenerWithAnIdOfItsOwnIsStoredUnderThatId`: `@ApplicationModuleListener(id = "notify-courier-on-order-shipped")` is stored under that id, so the row no longer names the class, the method or the event type. For event fields and event classes, no equivalent switch is tested here. The tests above are what catches them.

**Read.** `case9_renames/Shipping.java`, `NotifyCustomer.java`, `NotifyCourier.java`.

**Who decided.** A consequence of your own design: stored rows hold class, method and field names, and the code moved on.

---

## Surprises

Things that behaved differently from the case descriptions in the brief, or that the brief did not mention.

1. **Case 4, new entities are mostly not silent.** With IDENTITY, PostgreSQL rejects the INSERT. With SEQUENCE it depends on Hibernate's id pool: silent while ids are in memory, an error when it has to fetch more. Only the changed managed entity is always silent.
2. **Case 4, an explicit flush is silent or loud depending on open-in-view.** Called directly, `saveAndFlush()` in a read-only transaction writes nothing and throws nothing. Behind an HTTP request with Spring Boot's default `open-in-view`, the same call is a `500`.
3. **Case 4, the open question.** Nothing I tried inside Spring or Hibernate makes a changed managed entity loud. `setValidateExistingTransaction(true)` only helps if the code happens to call a joining method such as `repository.save()`.
4. **Case 5, plain SQL after commit is committed.** The JPA `save()` is lost, but the same service writing through `JdbcTemplate` does reach the database. The `@TransactionalEventListener` javadoc says of code at this point that "changes will not be committed to the transactional resource". With `JpaTransactionManager` and this setup, that holds for JPA and not for plain SQL.
5. **Case 5, an explicit flush fails but only in the log.** The exception is logged at ERROR and the caller still gets a normal return.
6. **Case 6, Modulith changes the picture.** With its registry on, the discarded event leaves a `PUBLISHED` row behind. The listener is still not called.
7. **Case 7, flush and commit do not expose the read-only bug.** The brief listed "committing for real, `TestTransaction`, or an explicit flush" as changes that make the test go red. For the case 4 bug, an explicit flush keeps it green, and committing the test transaction keeps it green and writes the row for real. Only running the service without the test transaction makes it fail. All three changes do work for the constraint scenario from the Spring reference.
8. **Case 8, `abandon-after-attempts=2` abandoned on the third failure.** After two failed attempts the row was still `FAILED` with 2 attempts. It became `ABANDONED` on the third. My reading of [`DefaultEventPublicationRegistry`](https://github.com/spring-projects/spring-modulith/blob/2.2.0/spring-modulith-events/spring-modulith-events-core/src/main/java/org/springframework/modulith/events/core/DefaultEventPublicationRegistry.java) is that the policy sees the attempt count as loaded before the resubmission incremented it. That reading is not tested separately.
9. **Case 8, the staleness properties can silently do nothing.** They need Spring scheduling. Here scheduling is only on because Modulith's Moments module enables it. With Moments off, the properties are accepted and nothing happens.
10. **Case 8, a slow listener plus a resubmit runs the work twice.** The monitor marks a hanging publication as failed while its listener is still running.
11. **Case 8, a side observation on the schema.** This project lets Hibernate create the tables. That gives `event_publication.serialized_event` the type `varchar(255)`, where Modulith's [reference schema for PostgreSQL](https://docs.spring.io/spring-modulith/reference/appendix.html#schemas.postgresql) declares `TEXT` (`ModulithDefaultsTest.tableCreatedByHibernateLimitsTheSerializedEventTo255Characters`). What happens to a longer event is not tested here.
12. **Case 9, a renamed event class is worse than a renamed field.** One row with an unknown class name makes `resubmit(…)` throw, and no other failed publication is resubmitted.
13. **Quotes.** Every sentence quoted in the brief is unchanged in the current documentation. The brief's research was checked against Spring Framework 7.0.6, Spring Modulith 2.0.5 and pgjdbc 42.7.10. On 7.1.1, 2.2.0 and 42.7.15, cases 1, 2, 3, 5, 6, 8 and 9 reproduce as described, and cases 4 and 7 reproduce partly.

## Limits of these experiments

- One database: PostgreSQL 17. Cases 3 and 4 depend on PostgreSQL enforcing read-only transactions. Another database or driver may behave differently, and that is not tested.
- One transaction manager: `JpaTransactionManager`, as Spring Boot configures it, with HikariCP defaults.
- Self-invocation is only shown in proxy mode. AspectJ mode is not tested.
- "Nothing retries" and "stays in PROCESSING" are observed over a wait of a few seconds, not proved for all time.
- The renames in case 9 are simulated by inserting the row an older version would have stored.
