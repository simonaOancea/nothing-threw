# nothing-threw

Situations in a Spring Boot application where something goes wrong and no exception reaches the caller. Cases 1 to 9 are the original nine. Cases 10 to 29 were added on the `more-cases` branch on 20 December 2026. Cases 30 to 36 are about Apache Kafka and were added on the `kafka-cases` branch on 22 December 2026.

Each one is a claim, not a fact. Every claim is checked by tests that run against a real PostgreSQL and read the database directly. The Kafka cases run against a real Kafka broker as well, and look at it from outside the application. Where a claim did not hold, the test asserts what happened instead, and the README says so.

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
- Hibernate Validator 9.1.6.Final and Spring Boot's cache starter, added for cases 19 to 22 (`spring-boot-starter-validation`, `spring-boot-starter-cache`)
- Spring for Apache Kafka 4.2.1 and the Kafka client (`kafka-clients`) 4.4.0, added for cases 30 to 36 with `spring-boot-starter-kafka`. Both versions are the ones Spring Boot 4.2.1 manages.
- Apache Kafka 4.4.0 as the broker (`apache/kafka:4.4.0`), started by the Testcontainers module `testcontainers-kafka` 2.0.5
- Maven, through the wrapper

## How to run the tests

Docker has to be running. Then:

```
./mvnw test
```

That runs 250 tests in about four and three quarter minutes (86 of them belong to cases 1 to 9, 56 to the Kafka cases). Before the Kafka cases it was 194 tests in about a minute and a half: the Kafka tests take about three minutes of their own, because a record that keeps failing takes about five seconds each time. Each Spring test context gets its own PostgreSQL container on a random host port, so port 5432 on your machine stays free. The same holds for the Kafka broker and port 9092.

## How the code is laid out

- `src/main/java/dev/nothingthrew/domain` is the shared domain: `Customer`, `Order`, `AuditEntry`. The three entities use three different id strategies on purpose. Case 4 needs them.
- `src/main/java/dev/nothingthrew/caseN_…` holds the production code of one case. Each package can be read on its own.
- `src/test/java/dev/nothingthrew/caseN_…` holds the tests of that case.
- Tests never check a result through the same persistence context. They read the row with `JdbcTemplate`, outside any transaction.

Three conventions were added with cases 10 to 29:

- **Switches.** A class such as `case11_async/AsyncSwitchedOn.java` carries one `@Enable…` annotation and is deliberately not a `@Configuration`. Component scanning does not pick it up, so the other cases run without it. A test adds it with `@Import`.
- **Beans that would disturb other cases.** Scheduled jobs (case 13) and new transactional event listeners (cases 14, 26 and 29) are not `@Component`s either. A scheduled job would run in every other case's tests, and case 9 keeps a checked-in list of every transactional listener. Their own tests add them with `@Import`. On a slide they would be ordinary `@Component`s.
- **Leads that were dropped.** `leads_dropped` holds tests for leads that were checked and not kept as cases.

Five more were added with the Kafka cases:

- **No Kafka listener is a `@Component`.** A listener would start in every other case's tests and look for a broker. Each Kafka test adds its listeners with `@Import`. With no listener and no `NewTopic` bean, Spring Boot's Kafka auto-configuration opens no connection, so cases 1 to 29 run as before. In the full run of 22 December 2026, none of the 63 test classes of the other cases logged a line that mentions Kafka.
- **A broker of its own.** `@KafkaTest` (in `src/test/java/dev/nothingthrew/kafka`) starts the whole application with PostgreSQL and one real broker per test class, from `KafkaTestcontainersConfiguration`, which is kept apart from `TestcontainersConfiguration`. The application is closed after each Kafka test class (`@DirtiesContext`), so its listeners do not keep running under later tests.
- **A look from outside.** `KafkaFromOutside` has a plain Kafka producer, consumer and admin client of its own. Tests send with it, read topics with it, and ask the broker for the offset a consumer group has committed. No result is checked through the `KafkaTemplate` or the listener under test.
- **A default has to be the default.** A test class that claims "by default" has a test named `noKafkaPropertyIsSet…`, which fails if the application sets any `spring.kafka` property. The broker's address comes through `@ServiceConnection`, not through a property. Where a class does set a property, its comment says which and why. Three classes pass an address as `spring.kafka.bootstrap-servers` instead: two have a broker of their own that the test kills or configures, and one has no broker at all.
- **Waiting without a property.** A new consumer group starts at the end of its topic (case 34). So a test waits until its listener has a partition before it sends anything, and does not set `auto-offset-reset` to get around that.

There are three test setups:

- `@PlainSpringTest` starts the application with Spring Modulith's event publication registry switched off (`src/test/resources/plain-spring.properties`). Cases 1 to 7 use it, because they are claims about Spring Framework and Hibernate. With the registry on, Modulith tracks every `@TransactionalEventListener`, not only its own.
- `@ModulithTest` starts the application as the classpath configures it, with the registry on. Cases 8 and 9 use it, and so does one extra test in case 6.
- `@KafkaTest` is `@PlainSpringTest` plus a real Kafka broker. Cases 30 to 36 use it. It is described above.

## Summary

"Who decided" uses four answers: a setting you wrote, a setting overridden by other code, a framework default, or a consequence of your own design. The Kafka cases add a fifth: a default of the Kafka client that Spring Boot carries.

| Case | Reproduced? | The test that proves it | The change that makes it loud or fixes it | Who decided the behaviour you got |
|---|---|---|---|---|
| 1. Self-invocation skips the proxy | yes | `SelfInvocationTest.selfInvokedRequiresNewAuditRollsBackTogetherWithTheOrder` | Fix: call the method through another bean (`requiresNewAuditCalledThroughAnotherBeanSurvivesTheRollback`). No way to make the self-call loud is tested here. | A framework default (proxy mode). The setting you wrote is never read. |
| 2. The joining method's settings are ignored | yes | `JoinedSettingsTest.joiningMethodSilentlyLosesItsIsolationLevel`, `…ItsReadOnlyFlag`, `…ItsTimeout`, `readWriteMethodJoiningAReadOnlyCallerSilentlyRunsReadOnly` | Loud for two of four: `setValidateExistingTransaction(true)` rejects an isolation mismatch and a read-write method inside a read-only caller. It does not catch a read-only method inside a read-write caller, or a timeout (`JoinedSettingsWithValidationTest`). | A setting you wrote, overridden by other code (the caller's transaction). Staying silent about it is a framework default. |
| 3. A read-only caller calls a method that writes | yes | `ReadOnlyCallerTest.readOnlyCallerSilentlyDropsCalleeWrite` | Loud: `setValidateExistingTransaction(true)` (`ReadOnlyCallerWithValidationTest.validationMakesTheWritingCalleeThrowInsideAReadOnlyCaller`) | A setting overridden by other code (the caller's `readOnly = true` wins over the callee's `@Transactional`). |
| 4. `readOnly` drops the write | partly | Changed entity, silent: `ReadOnlyWriteTest.readOnlyTransactionSilentlyDropsTheChangeToAManagedEntity`. New entity with IDENTITY, not silent: `newEntityWithIdentityIdIsRejectedByPostgres`. New entity with SEQUENCE, depends: `newEntityWithPooledSequenceIdIsSilentlyDroppedWhileThePoolHasIds`. Over HTTP: `ReadOnlyWriteOverHttpTest.renameEndpointAnswers200WithTheNewNameWhileTheRowKeepsTheOldOne` | Fix: `@Transactional` on the method that writes (`readWriteTransactionOnTheMethodWritesTheChange`). Loud: for a changed entity, nothing I tried inside Spring or Hibernate. Only a test that reads the row. | A setting you wrote (`readOnly = true` on the class). Hibernate carries it out, PostgreSQL enforces it for SQL. |
| 5. A write after commit goes nowhere | yes | `AfterCommitWriteTest.saveInATransactionalServiceCalledAfterCommitNeverReachesTheDatabase` | Fix: `REQUIRES_NEW` on the service (`requiresNewOnTheServiceWritesTheAuditEntry`). Loud at startup, only when `@Transactional` sits on the listener method itself (`TransactionalListenerRefusedAtStartupTest`). | A framework default, twice: the listener's default phase (after commit) and the service's default propagation (join). |
| 6. No transaction, no listener | yes | `NoTransactionNoListenerTest.eventPublishedWithoutATransactionNeverReachesTheListener` | Runs anyway: `fallbackExecution = true`. Loud: `Propagation.MANDATORY` on the publisher, or a listener that checks for a transaction itself. In the log: one DEBUG line. | A framework default (`fallbackExecution = false`) meeting a consequence of your own design (publishing outside a transaction). |
| 7. Tests that roll back hide commit-time behaviour | partly | Green while wrong: `RollbackTestHidesTheReadOnlyBugTest.naturalRollbackTestIsGreen_theRenameLooksLikeItWorks`, and for case 3 `RollbackTestHidesTheReadOnlyCallerBugTest.naturalRollbackTestIsGreen_theVisitLooksCounted` | For that test, an explicit flush and committing the test transaction do **not** make it fail. Only running without the test transaction does. Flush and commit do work for the constraint scenario from Spring's reference (`RollbackTestHidesTheConstraintViolationTest`). | A setting you wrote (`@Transactional` on the test). It overrides the service's setting, and it rolls back by framework default. |
| 8. Spring Modulith: a failing listener | yes | `ModulithDefaultsTest.failingListenerLeavesAFailedPublicationWhileTheCallerSeesNothing`, `nothingRetriesTheFailedPublicationByDefault` | You switch on what you need: `FailedEventPublications.resubmit(…)`, the staleness monitor, republish on restart, an abandon policy. One test class each. | A framework default. The reference documents it as a design choice. |
| 9. Renames after events are stored | yes | `RenamesAfterEventsAreStoredTest` (field, listener method, event class) | Catch it before production: `StoredEventContractTest`. Rename-proof listener id: `@ApplicationModuleListener(id = "…")`. | A consequence of your own design: stored rows hold class, method and field names. |
| 10. A RestClient chain that stops at `retrieve()` | yes | `RetrieveAloneSendsNothingTest.chainThatStopsAtRetrieveNeverSendsTheRequest` | Fix: a terminal operation, `.toBodilessEntity()` (`sameChainWithATerminalOperationSendsIt`). Loud: nothing at runtime. `retrieve()` carries `@CheckReturnValue` for tools that read it (not tested). | A framework default: the request is only described until something asks for the response. |
| 11. A failure in an `@Async` method | yes | `AsyncFailureTest.failureInAnAsyncVoidMethodNeverReachesTheCallerAndIsOnlyLogged`, `failureInAnAsyncMethodThatReturnsAFutureIsNotEvenLoggedWhenNobodyReadsTheFuture` | Loud for `void` methods: an `AsyncUncaughtExceptionHandler` of your own (`AsyncFailureWithOwnHandlerTest`). It is never called for a method that returns a `Future`. | A consequence of your own design (another thread). Where the failure goes is a framework default. |
| 12. Queued `@Async` work at shutdown | partly | Not dropped by default: `QueuedAsyncWorkAtShutdownTest.byDefaultTheQueuedMailsAreStillSentWhileTheApplicationShutsDown`. Dropped when the queue outlasts the shutdown phase: `whenTheQueueOutlastsTheShutdownPhaseTheRestIsInterruptedOrNeverStarted` | `spring.task.execution.shutdown.await-termination=true` with a period (`withAwaitTerminationTheSameQueueIsSentInFull`) | A framework default: a 30-second shutdown phase, then the queue is cleared. |
| 13. One stuck scheduled job stops the others | yes | `OneStuckJobTest.whileOneJobHangsNoOtherScheduledJobRunsAndNothingIsLogged` | Fix: `spring.task.scheduling.pool.size=2` (`OneStuckJobWithTwoThreadsTest`). Virtual threads free a fixed-rate job, not a fixed-delay job (`OneStuckJobWithVirtualThreadsTest`). Loud: nothing tried here. | A framework default: one scheduler thread. |
| 14. A failing after-commit listener | yes | `FailingListenerTest.failingAfterCommitListenerNeverReachesTheCallerAndIsOnlyLogged` | Loud: `@EventListener` or `phase = BEFORE_COMMIT`, which also roll the order back. Recorded: Spring Modulith's registry leaves a `FAILED` row (`FailingListenerWithModulithRegistryTest`). | A framework default that you opted into by choosing the listener type. |
| 15. Open-in-view writes a change nobody saved | yes | `OpenInViewOverHttpTest.getRequestThatOnlyShowsACardOverwritesTheNameInTheDatabase` | Fix: `spring.jpa.open-in-view=false` (`WithoutOpenInViewOverHttpTest`). Loud: nothing. One WARN line at startup. | A framework default: `spring.jpa.open-in-view` is on. |
| 16. A bulk update against a loaded entity | yes | `BulkUpdateTest.changingTheCustomerLoadedBeforeTheBulkUpdateWritesTheOldCounterBack` | Fix: bulk update first, load after. `clearAutomatically = true` moves the loss to the other change (`withClearAutomaticallyTheVisitSurvivesAndTheRenameIsLostInstead`). | A framework default (`clearAutomatically = false`), documented with its reason. |
| 17. `save()` with an id the application assigned | yes | `SaveWithAnAssignedIdTest.changeMadeAfterSaveIsLostWhenTheIdWasAssignedByTheApplication` | Fix: use what `save()` returns, or a `@Version` field (one test each). Loud: nothing. | A framework default: a non-null id means "not new", so `save()` merges. |
| 18. A checked exception commits | yes, but the caller is told | `CheckedExceptionTest.checkedExceptionReachesTheCallerAndTheOrderIsCommittedAnyway`, `methodWithItsOwnTransactionalLosesTheClassLevelRollbackRule` | Fix: `rollbackFor`, or for the whole application `rollbackOn = RollbackOn.ALL_EXCEPTIONS` (`RollbackOnAllExceptionsTest`) | A framework default: rollback on unchecked exceptions only. |
| 19. Constraints on a service method | yes | `ServiceMethodConstraintsTest.sameInvalidSignupThroughTheImportIsSavedBecauseNothingChecksTheServiceMethod` | Loud: `@Validated` on the service class (`withValidatedOnTheServiceTheInvalidSignupThrows`) | A framework default: method validation only for classes marked `@Validated`. |
| 20. Configuration properties | yes | `ConfigurationPropertiesTest.misspelledKeyIsIgnoredAndTheDefaultIsUsed`, `constraintAnnotationsWithoutValidatedAreNotChecked`, `MisspelledSpringBootPropertyTest` | Loud at startup: `ignoreUnknownFields = false`, `@Validated` (one test each). For Spring Boot's own properties: nothing tried here. | A framework default, twice. |
| 21. JSON fields that bind without complaint | partly | Silent: `JsonBindingTest.misspelledFieldInAPatchIsDroppedAndTheEndpointAnswers200WhileNothingChanges`. Not silent on Jackson 3: `primitiveFieldTheClientLeftOutIsRejectedWith400`. Silent again: `Jackson2DefaultsJsonBindingTest` | Loud: `spring.jackson.deserialization.fail-on-unknown-properties=true` (`StrictJsonBindingTest`) | A framework default: Jackson's, carried by Spring Boot. |
| 22. A cache that goes its own way | yes | `CacheEvictKeyTest.evictWithTheDefaultKeyRemovesNothingAndTheOldPriceKeepsComingBack`, `CacheAfterRollbackTest.cacheKeepsThePriceThatTheDatabaseRolledBack` | Fix: `key = "#sku"`, and `TransactionAwareCacheManagerProxy` (one test each). Loud: nothing. | A framework default in both. |
| 23. Annotations that wait for a switch | yes | `AnnotationsWithoutTheirSwitchTest` (four tests) | The switch (`AnnotationsWithTheirSwitchTest`). Loud: nothing. | A framework default, stated as a design choice. In this project a library pressed two of the switches (`SwitchedOnByALibraryTest`). |
| 24. Two requests, two fields, one update lost | yes | `LostUpdateTest.changeToTheEmailSilentlyUndoesTheOtherRequestsChangeToThePhone` | Loud: `@Version` (`withAVersionFieldTheSecondCommitThrows`). Fix without an error: `@DynamicUpdate`, or SQL. | A framework default: Hibernate writes every column of a changed entity. |
| 25. `BeanUtils.copyProperties` skips what does not match | yes | `CopyPropertiesTest.propertyWithADifferentNameOrTypeIsSkippedWithoutAWord` | Nothing in Spring. | A framework default, documented with the word "silently". |
| 26. Spring Modulith: an event from a read-only transaction | yes | `EventFromAReadOnlyTransactionTest.fromAReadOnlyTransactionAFailedListenerLeavesNothingToRetryFrom` | Fix: publish from a read-write transaction. Loud: nothing tried here. | A setting you wrote (`readOnly = true`), carried out by Hibernate, as in case 4. |
| 27. An event with a type parameter | yes | `GenericEventTest.eventWithATypeParameterReachesNoListenerAtAll` | Fix: `ResolvableTypeProvider` on the event, or one event class per type | A consequence of your own design meeting Java's type erasure. Documented. |
| 28. Plain SQL after commit, with auto-commit off | yes | `PlainSqlAfterCommitWithoutAutoCommitTest.withAutoCommitOffInThePoolThePlainSqlWriteAfterCommitIsLostToo` | As in case 5: `REQUIRES_NEW` (not tested again here) | A setting you wrote, which changes what case 5 found. |
| 29. Work on another thread | yes | `WorkOnAnotherThreadTest.asyncMethodCalledInsideTheTransactionCannotFindTheOrderAndNoConfirmationGoesOut`, `ordersSavedOnTheThreadsOfAParallelStreamSurviveTheRollback` | Fix: hand over after the commit; a plain loop | A consequence of your own design: the work left the thread that holds the transaction. |
| 30. A Kafka record that keeps failing | yes | `RecordThatKeepsFailingTest.afterTenFailedAttemptsTheRecordIsLoggedAndTheGroupsOffsetMovesPastIt`, `whenTheWarehouseIsBackNobodyTriesTheSkippedRecordAgain_notEvenAfterTheListenerRestarts` | Kept, not loud: a dead-letter topic (`RecordThatKeepsFailingWithADeadLetterTopicTest`). | A framework default: ten attempts, no pause, then a log line. |
| 31. One bad record in a batch | yes | `OneBadRecordInABatchTest.oneBadLineMakesTheListenerDiscardTheWholeBatchAfterTenAttempts`, `namingTheBadRecordInsideOneTransactionLosesTheGoodLinesBeforeIt` | Fix: `BatchListenerFailedException` with one transaction per record (`namingTheBadRecordWithOneTransactionPerLineLosesOnlyTheBadLine`). A dead-letter topic gets the good records too. | A framework default, and in the second test a consequence of your own design. |
| 32. A failed send | yes | `FailedSendTest.whenTheBrokerRefusesTheRecordTheCallerSeesNothingAndTheFailureIsOnlyLogged`, `waitingForTheFutureInAnAfterCommitListenerStillTellsTheCallerNothing`, `SendWhenTheBrokerStopsAnsweringTest`, `FailedSendInsideAListenerTest` | Loud: wait for the future before the commit (`waitingForTheFutureBeforeTheCommitReachesTheCallerAndRollsTheOrderBack`), or inside a Kafka listener. After the commit: nothing. | A framework default, two defaults of the Kafka client that Spring Boot carries, and a consequence of your own design. |
| 33. A Kafka listener that hands the work to another thread | yes | `ListenerThatHandsTheWorkOverTest.failureOnTheOtherThreadComesAfterTheRecordCountsAsConsumed_oneAttemptAndOneLogLine`, `withAFutureNobodyReadsThereIsNotEvenALogLine` | Return the future to the container, which leads to case 30 (`returningTheFutureHandsTheFailureToTheErrorHandler_tenAttemptsAndThenTheLogLineOfCase30`). | A consequence of your own design. |
| 34. A consumer group without stored offsets | yes | `NewConsumerGroupTest.recordsThatWereInTheTopicBeforeTheGroupFirstStartedAreNeverRead`, `whenTheGroupsStoredOffsetsAreGoneTheListenerStartsAtTheEndAgainAndSkipsWhatArrivedMeanwhile` | Fix: `spring.kafka.consumer.auto-offset-reset=earliest`, which sends everything again when the offsets are gone (`NewConsumerGroupThatStartsAtTheBeginningTest`). Loud: nothing. | A default of the Kafka client that Spring Boot carries. |
| 35. An `Error` in a Kafka listener | yes | `ListenerStoppedByAnErrorTest.errorInTheListenerStopsItsContainerWhileTheApplicationStaysUp`, `startingTheListenerAgainStopsItAgainAtTheSameRecord` | Visible: an `@EventListener` for `ConsumerStoppedEvent`. Nothing tried keeps the listener running. | A framework default, documented. |
| 36. A send inside a database transaction that rolls back | yes, but the caller is told | `SendInsideATransactionThatRollsBackTest.whenThePaymentIsDeclinedTheCallerGetsTheExceptionTheOrderIsRolledBackAndTheMessageIsOutAnyway`, `SendInsideAKafkaTransactionThatRollsBackTest.whenThePaymentIsDeclinedAfterAWhileAConsumerWithDefaultSettingsReceivesTheOrderThatWasRolledBack` | Fix on the consumer's side: `isolation.level=read_committed`. | A consequence of your own design. With Kafka transactions, a default of the Kafka client that Spring Boot carries. |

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

**The same holds for case 3.** Added on 22 December 2026. `showProfile()` is `readOnly = true` and loses the visit that the method it calls records. The natural test calls `showProfile()` and reads the visits back through the repository (`RollbackTestHidesTheReadOnlyCallerBugTest`).

| Change to the natural test | Does it fail now? | Test |
|---|---|---|
| None | No. Green. | `naturalRollbackTestIsGreen_theVisitLooksCounted` |
| Add an explicit `flush()` and `clear()` | No. Still green. | `addingAnExplicitFlushKeepsItGreen` |
| Commit the test transaction with `TestTransaction` | No. Still green, and the visit is really counted. That never happens in production. | `committingTheTestTransactionKeepsItGreen_andReallyCountsTheVisit` |
| Remove `@Transactional` from the test | Yes. | `withoutATestTransactionTheNaturalAssertionFails` |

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

## Case 10. A RestClient chain that stops at `retrieve()`

`ShipmentNotifier` tells a partner system that an order has shipped. Nobody needs the response, so the chain ends with `.retrieve()`.

**What you'd expect.** The POST goes out.

**What happens.** Nothing is sent. Not even a connection is opened. Nothing throws and nothing is logged.

- `chainThatStopsAtRetrieveNeverSendsTheRequest`: the partner endpoint receives nothing.
- `sameChainWithATerminalOperationSendsIt`: with `.toBodilessEntity()` added, it receives order 42.
- `chainThatStopsAtRetrieveDoesNotNoticeAPartnerThatAnswers500`: no request, so no error either.
- `withATerminalOperationAPartnerThatAnswers500Throws`: `HttpServerErrorException`.
- `chainThatStopsAtRetrieveDoesNotNoticeAPartnerThatIsNotThere`: an address where nothing listens raises no error. The fixed chain throws `ResourceAccessException` for the same address.

**Why.** The Spring reference, [REST Clients](https://docs.spring.io/spring-framework/reference/integration/rest-clients.html#rest-restclient):

> Calling `retrieve()` by itself is a no-op and returns a `ResponseSpec`. Applications must invoke a terminal operation on the `ResponseSpec` to have any side effect. If consuming the response has no interest for your use case, you can use `retrieve().toBodilessEntity()`.

The javadoc of [`RestClient.RequestHeadersSpec.retrieve()`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/client/RestClient.RequestHeadersSpec.html#retrieve()):

> Note that this method does not actually execute the request until you call one of the returned `ResponseSpec`. Use the `exchange(ExchangeFunction)` variants if you need to separate request execution from response extraction.

No reason for the lazy design is stated in either place.

**Read.** `case10_restclient/ShipmentNotifier.java`. `PartnerSystem.java` stands in for the partner.

**The change.** One more call: `.toBodilessEntity()`. Nothing makes the short chain loud at runtime. From the source: `retrieve()` is annotated with Spring's [`@CheckReturnValue`](https://github.com/spring-projects/spring-framework/blob/v7.1.1/spring-core/src/main/java/org/springframework/lang/CheckReturnValue.java), a hint for static analysis tools. Whether an IDE or a build picks it up is not tested here.

**Who decided.** A framework default: the request is only described until something asks for the response. The code here never asks.

**Not tested.** `WebClient` and HTTP interface clients. This project has no WebFlux.

---

## Case 11. A failure in an `@Async` method

`Registration.register()` calls `WelcomeMailer.send()`, which is `@Async`. The mail server is down.

**What you'd expect.** Someone finds out that the welcome mail was not sent.

**What happens.** It depends on the return type of the `@Async` method.

| The `@Async` method returns | What the caller sees | What is logged | Test |
|---|---|---|---|
| `void` | nothing | one ERROR line: "Unexpected exception occurred invoking async method" | `failureInAnAsyncVoidMethodNeverReachesTheCallerAndIsOnlyLogged` |
| `CompletableFuture<Void>`, and the caller ignores it | nothing | nothing at all | `failureInAnAsyncMethodThatReturnsAFutureIsNotEvenLoggedWhenNobodyReadsTheFuture` |
| `CompletableFuture<Void>`, and the caller calls `join()` | `CompletionException` | | `futureCarriesTheFailureForACallerWhoAsks` |

So changing `void` to a `Future`, for example to be able to wait for it in a test, removes the only trace.

**Why.** The Spring reference, [Exception Management with `@Async`](https://docs.spring.io/spring-framework/reference/integration/scheduling.html#scheduling-annotation-support-exception):

> When an `@Async` method has a `Future`-typed return value, it is easy to manage an exception that was thrown during the method execution, as this exception is thrown when calling `get` on the `Future` result. With a `void` return type, however, the exception is uncaught and cannot be transmitted. You can provide an `AsyncUncaughtExceptionHandler` to handle such exceptions.

**Read.** `case11_async/WelcomeMailer.java` and `Registration.java`. `AsyncSwitchedOn.java` is the `@EnableAsync` switch, which the tests add with `@Import`.

**The change.** An `AsyncUncaughtExceptionHandler` of your own (`loud/RecordAsyncFailures.java`).

- `AsyncFailureWithOwnHandlerTest.ownHandlerIsToldAboutTheFailureInTheVoidMethod`: it is called for the `void` method.
- `ownHandlerIsNeverToldAboutTheFailureInTheMethodThatReturnsAFuture`: it is not called for the method that returns a `Future`.

**Who decided.** A consequence of your own design: the work was moved to another thread. Where the failure then goes is a framework default.

---

## Case 12. Queued `@Async` work at shutdown

The lead said: work that still waits in the executor's queue is dropped when the application shuts down. With every setting at its default that is **not** what happens.

`MonthlyReports.sendAll(20)` hands 20 mails of one second each to Spring Boot's default executor, which runs 8 at a time. The test then closes the application.

| Setup | Mails delivered | Test |
|---|---|---|
| Every setting at its default | all 20. Shutdown waits for the queue. | `byDefaultTheQueuedMailsAreStillSentWhileTheApplicationShutsDown` |
| `spring.lifecycle.timeout-per-shutdown-phase=1500ms`, so that the queue outlasts the wait | 8. The next 8 are interrupted, the last 4 never start. | `whenTheQueueOutlastsTheShutdownPhaseTheRestIsInterruptedOrNeverStarted` |
| The same, plus `spring.task.execution.shutdown.await-termination=true` and a period of 30 seconds | all 20 | `withAwaitTerminationTheSameQueueIsSentInFull` |

In the second row the log has one INFO line ("Shutdown phase … ends with 1 bean still running after timeout of 1500ms: [applicationTaskExecutor]") and 8 ERROR lines, one per interrupted mail. The 4 mails that never started leave no line of their own.

The default for that timeout is 30 seconds. So the loss needs more than 30 seconds of queued work at the moment of shutdown. That is not tested at the real 30 seconds.

**Why.** The javadoc of [`setWaitForTasksToCompleteOnShutdown`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/scheduling/concurrent/ExecutorConfigurationSupport.html#setWaitForTasksToCompleteOnShutdown(boolean)):

> The default is `false`, with a coordinated lifecycle stop first (unless "acceptTasksAfterContextClose" has been set) and then an immediate shutdown through interrupting ongoing tasks and clearing the queue. Switch this flag to `true` if you prefer fully completed tasks at the expense of a longer shutdown phase.

**Read.** `case12_shutdown/MonthlyReports.java` and `ReportMailer.java`.

**Who decided.** A framework default: a 30-second shutdown phase, then the queue is cleared.

**Not tested.** Virtual threads (`spring.threads.virtual.enabled=true`), which use a different executor.

---

## Case 13. One stuck scheduled job stops the others

Two `@Scheduled` jobs. `PartnerExport` calls a partner system. `PaymentReminders` has nothing to do with it.

**What you'd expect.** If the export hangs, the reminders still go out.

**What happens.** While the export hangs, no other scheduled job runs. Nothing is logged.

- `whileOneJobHangsNoOtherScheduledJobRunsAndNothingIsLogged`: both jobs run every 100 ms. The partner stops answering. For the two seconds the test waits, the reminder job does not run once, and the log stays empty.
- `remindersStartAgainOnlyWhenTheStuckJobReturns`.
- `noSchedulingPropertyIsSetInThisApplication`: the application sets no scheduling property.

A job that throws is a different story, and a milder one:

- `FailingJobTest.jobThatThrowsIsLoggedAndSimplyRunsAgainNextTime`: one ERROR line per run ("Unexpected error occurred in scheduled task"), and the job runs again.

**Why.** The Spring Boot reference, [Task Execution and Scheduling](https://docs.spring.io/spring-boot/reference/features/task-execution-and-scheduling.html):

> The `ThreadPoolTaskScheduler` uses one thread by default and its settings can be fine-tuned using the `spring.task.scheduling` namespace

Spring Framework on its own has the same default, according to the javadoc of [`@EnableScheduling`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/scheduling/annotation/EnableScheduling.html):

> If neither of the two is resolvable, a local single-threaded default scheduler will be created and used within the registrar.

That second default is not tested here: this project always runs with Spring Boot. No reason for the single thread is stated in either place.

For the job that throws, the javadoc of [`TaskUtils.LOG_AND_SUPPRESS_ERROR_HANDLER`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/scheduling/support/TaskUtils.html#LOG_AND_SUPPRESS_ERROR_HANDLER):

> An ErrorHandler strategy that will log the Exception but perform no further handling. This will suppress the error so that subsequent executions of the task will not be prevented.

**With virtual threads.** Added on 22 December 2026. `spring.threads.virtual.enabled=true` swaps the scheduler, and then the answer depends on how a job is scheduled (`OneStuckJobWithVirtualThreadsTest`).

| With virtual threads on | While the export job (`fixedDelay`) hangs | Test |
|---|---|---|
| The scheduler | It is a `SimpleAsyncTaskScheduler`, no longer a thread pool. | `withVirtualThreadsSpringBootUsesAnotherScheduler` |
| The reminders, also `fixedDelay` | They do not run once in two seconds, as before. | `withVirtualThreadsAHangingFixedDelayJobStillStopsTheOtherFixedDelayJob` |
| `StockSync`, the same job with `fixedRate` | It keeps running. | `withVirtualThreadsAFixedRateJobKeepsRunningWhileTheFixedDelayJobHangs` |

The Spring Boot reference, on the same page as above:

> If virtual threads are enabled (using Java 21+ and `spring.threads.virtual.enabled` set to `true`) this will be a `SimpleAsyncTaskScheduler` that uses virtual threads.

The javadoc of [`SimpleAsyncTaskScheduler`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/scheduling/concurrent/SimpleAsyncTaskScheduler.html):

> NOTE: Scheduling with a fixed delay enforces execution on a single scheduler thread, in order to provide traditional fixed-delay semantics! Prefer the use of fixed rates or cron triggers instead which are a better fit with this thread-per-task scheduler variant.

From the source: all fixed-delay jobs share one executor, created as `new ScheduledThreadPoolExecutor(1, …)` in [`SimpleAsyncTaskScheduler`](https://github.com/spring-projects/spring-framework/blob/v7.1.1/spring-context/src/main/java/org/springframework/scheduling/concurrent/SimpleAsyncTaskScheduler.java). A job with a cron trigger is not tested here.

**Read.** `case13_scheduling/PartnerExport.java` and `PaymentReminders.java`, and `StockSync.java` for the fixed-rate job. None is a `@Component`: a scheduled job would also run in every other case's tests, so this case's tests add them with `@Import`.

**The change.** `spring.task.scheduling.pool.size=2` (`OneStuckJobWithTwoThreadsTest.withASecondSchedulerThreadTheRemindersKeepRunningWhileTheExportHangs`). A timeout on the call to the partner would be the other fix. That is not tested here. Virtual threads are not a fix for jobs with a fixed delay, as the table above shows.

**Who decided.** A framework default: one scheduler thread.

**Not tested.** What happens to the stuck job itself.

---

## Case 14. A failing after-commit listener

`placeOrder()` publishes `OrderPlaced`. A listener reserves stock in a warehouse system, and the warehouse is down. The listener body is the same three times. Only its annotation differs.

**What you'd expect.** The failure reaches whoever placed the order.

**What happens.**

| The listener is | What the caller sees | The order | Test |
|---|---|---|---|
| `@EventListener` | the exception | rolled back | `failingEventListenerReachesTheCallerAndRollsTheOrderBack` |
| `@TransactionalEventListener` (after commit) | nothing | committed, with no stock reserved | `failingAfterCommitListenerNeverReachesTheCallerAndIsOnlyLogged` |
| `@TransactionalEventListener(phase = BEFORE_COMMIT)` | the exception | rolled back | `failingBeforeCommitListenerReachesTheCallerAndRollsTheOrderBack` |

In the second row the log has one ERROR line: "TransactionSynchronization.afterCompletion threw exception".

Changing `@EventListener` to `@TransactionalEventListener` is one word. It is often done for a good reason: the listener should only run once the data is committed. It also changes who hears about a failure.

**Why.** From the source: an after-commit listener runs inside [`afterCompletion`](https://github.com/spring-projects/spring-framework/blob/v7.1.1/spring-tx/src/main/java/org/springframework/transaction/event/TransactionalApplicationListenerSynchronization.java). The javadoc of [`TransactionSynchronization.afterCompletion`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/support/TransactionSynchronization.html#afterCompletion(int)) says about exceptions:

> `RuntimeException` - in case of errors; will be logged but not propagated (note: do not throw TransactionException subclasses here!)

No reason is stated there.

**Read.** `case14_listenerfails/inline/ReserveStock.java`, then `aftercommit/ReserveStock.java`. One annotation differs.

**The change.** Nothing on the listener makes it loud. What is tested:

- Keeping `@EventListener` or using `BEFORE_COMMIT`: loud, and the order is rolled back.
- `FailingListenerWithModulithRegistryTest.withTheRegistryTheCallerStillSeesNothingButAFailedRowStaysBehind`: with Spring Modulith's event publication registry on, the caller still sees nothing, and a `FAILED` row stays in `event_publication`.

**Who decided.** A framework default (failures after completion are logged, not propagated) that you opted into by choosing the listener type.

---

## Case 15. Open-in-view writes a change nobody saved

`CustomerCards.cardFor()` loads a customer, shortens the name to initials for display, writes an access-log entry, and returns the card. It never saves the customer.

**What you'd expect.** A GET request that shows a card changes nothing about the customer.

**What happens.** Behind an HTTP request, the name in the database is overwritten with the initials.

| How `cardFor()` is called | Name in the database afterwards | Test |
|---|---|---|
| Over HTTP, `spring.jpa.open-in-view` at its default (on) | "A. L." | `OpenInViewOverHttpTest.getRequestThatOnlyShowsACardOverwritesTheNameInTheDatabase` |
| Over HTTP, the variant without the access-log entry | "Ada Lovelace" | `withoutALaterTransactionTheSameChangeIsNotWritten` |
| The same bean method called directly, as a scheduled job would | "Ada Lovelace" | `sameMethodCalledOutsideAWebRequestLeavesTheNameAlone` |
| Over HTTP with `spring.jpa.open-in-view=false` | "Ada Lovelace" | `WithoutOpenInViewOverHttpTest.withoutOpenInViewTheSameGetRequestLeavesTheNameAlone` |

The endpoint answers `200` with the same body in every row.

**Why.** With open-in-view, one `EntityManager` lives for the whole request. The customer stays managed after the read-only transaction that loaded it has ended. The access-log entry is saved in a second, read-write transaction, and its commit writes everything that changed in that `EntityManager`, the customer included. This explanation fits the four tests above. The flush itself is not observed directly.

The Spring Boot reference, [Open EntityManager in View](https://docs.spring.io/spring-boot/reference/data/sql.html#data.sql.jpa-and-spring-data.open-entity-manager-in-view):

> If you are running a web application, Spring Boot by default registers `OpenEntityManagerInViewInterceptor` to apply the "Open EntityManager in View" pattern, to allow for lazy loading in web views. If you do not want this behavior, you should set `spring.jpa.open-in-view` to `false` in your `application.properties`.

The javadoc of [`OpenEntityManagerInViewInterceptor`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/orm/jpa/support/OpenEntityManagerInViewInterceptor.html):

> Spring web request interceptor that binds a JPA EntityManager to the thread for the entire processing of the request. Intended for the "Open EntityManager in View" pattern, i.e. to allow for lazy loading in web views despite the original transactions already being completed.

Spring Boot does say something at startup, once, at WARN level. From [`JpaBaseConfiguration`](https://github.com/spring-projects/spring-boot/blob/v4.2.1/module/spring-boot-jpa/src/main/java/org/springframework/boot/jpa/autoconfigure/JpaBaseConfiguration.java):

> spring.jpa.open-in-view is enabled by default. Therefore, database queries may be performed during view rendering. Explicitly configure spring.jpa.open-in-view to disable this warning

The warning is about queries. It does not mention writes.

**Read.** `case15_openinview/CustomerCards.java`. That one method is the whole case.

**The change.** `spring.jpa.open-in-view=false`. Nothing tried here makes the write loud.

**Who decided.** A framework default: `spring.jpa.open-in-view` is on.

This closes a loose end of case 4: what a later read-write transaction in the same request does with an earlier unsaved change.

---

## Case 16. A bulk update against a loaded entity

`VisitCounters.recordVisit()` is a `@Modifying` query: `update Customer c set c.visits = c.visits + 1`. One statement, so two requests cannot lose a visit between them.

**What you'd expect.** After the update the visit is counted.

**What happens.** If the same transaction loaded the customer before the update, the loaded object still says 0. If that object is then changed in any way, the 0 is written back.

| What the transaction does | Row afterwards | Test |
|---|---|---|
| load, bulk update, load again | `visits = 1`. The code got 0. | `afterTheBulkUpdateTheSameTransactionStillReadsTheOldCounter` |
| load, bulk update, rename the loaded customer | `visits = 0`, new name. The visit is gone. | `changingTheCustomerLoadedBeforeTheBulkUpdateWritesTheOldCounterBack` |
| the same with `@Modifying(clearAutomatically = true)` | `visits = 1`, **old** name. The rename is gone instead. | `withClearAutomaticallyTheVisitSurvivesAndTheRenameIsLostInstead` |
| bulk update first, then load and rename | `visits = 1`, new name | `bulkUpdateBeforeLoadingTheCustomerKeepsBoth` |

Nothing throws in any row.

**Why.** The Spring Data JPA reference, [Modifying Queries](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html#jpa.modifying-queries):

> As the `EntityManager` might contain outdated entities after the execution of the modifying query, we do not automatically clear it (see the JavaDoc of `EntityManager.clear()` for details), since this effectively drops all non-flushed changes still pending in the `EntityManager`. If you wish the `EntityManager` to be cleared automatically, you can set the `@Modifying` annotation's `clearAutomatically` attribute to `true`.

That is the reason, and row three shows the other half of it: clearing detaches the customer loaded earlier, so the change made to it afterwards is dropped.

**Read.** `case16_bulkupdate/CheckIn.java` and `VisitCounters.java`.

**The change.** Run the bulk update before loading the entity. `clearAutomatically = true` is the documented switch, and it only helps if nothing loaded before the update is changed after it.

**Who decided.** A framework default (`clearAutomatically = false`), documented with its reason.

---

## Case 17. `save()` with an id the application assigned

`Invoice` gets its id in the constructor, a `UUID`. `Invoicing.issue()` creates an invoice, calls `save()`, and then marks it as sent.

**What you'd expect.** The invoice is stored as sent. That is what happens with a generated id.

**What happens.** The row says `DRAFT`. The caller gets an invoice that says `SENT`. Nothing throws.

- `changeMadeAfterSaveIsLostWhenTheIdWasAssignedByTheApplication`.
- `samePatternWithAGeneratedIdKeepsTheChange`: the same three lines with `Customer`, whose id comes from a sequence.

**Why.** Spring Data decides between `persist()` and `merge()` by looking at the id. From [`SimpleJpaRepository.save()`](https://github.com/spring-projects/spring-data-jpa/blob/4.2.1/spring-data-jpa/src/main/java/org/springframework/data/jpa/repository/support/SimpleJpaRepository.java): a new entity is passed to `persist()` and returned as it is. Any other is passed to `merge()`, and what `merge()` returns is a different, managed object.

The Spring Data JPA reference, [Entity State Detection Strategies](https://docs.spring.io/spring-data/jpa/reference/jpa/entity-persistence.html#jpa.entity-persistence.saving-entities.strategies):

> By default Spring Data JPA inspects first if there is a Version-property of non-primitive type. If there is, the entity is considered new if the value of that property is `null`. Without such a Version-property Spring Data JPA inspects the identifier property of the given entity. If the identifier property is `null`, then the entity is assumed to be new. Otherwise, it is assumed to be not new.

> Option 1 is not an option for entities that use manually assigned identifiers and no version attribute as with those the identifier will always be non-`null`.

And the javadoc of [`CrudRepository.save`](https://docs.spring.io/spring-data/commons/docs/current/api/org/springframework/data/repository/CrudRepository.html#save(S)):

> Saves a given entity. Use the returned instance for further operations as the save operation might have changed the entity instance completely.

**Read.** `case17_assignedid/Invoicing.java` and `Invoice.java`.

**The change.** Two fixes, both tested:

- `workingWithWhatSaveReturnsKeepsTheChange`: `invoice = invoices.save(invoice)`.
- `withAVersionFieldTheSameCodeKeepsTheChange`: a `@Version` field of type `Long` on the entity. The service code stays the same.

Nothing tried here makes the original code loud.

**Who decided.** A framework default: an entity whose id is not null counts as "not new", so `save()` merges.

---

## Case 18. A checked exception commits

`Checkout.checkout()` is `@Transactional`. It saves the order and then charges the card. The payment gateway throws `PaymentDeclinedException`, a checked exception.

This case differs from the others in one respect: **the caller is told.** The exception reaches it. What nobody is told is that the order was committed anyway.

- `checkedExceptionReachesTheCallerAndTheOrderIsCommittedAnyway`: the caller gets `PaymentDeclinedException`, and `orders` has 1 row.
- `runtimeExceptionFromTheSameLineRollsTheOrderBack`: an `IllegalStateException` from the same line leaves 0 rows.
- `rollbackForOnTheMethodRollsTheOrderBack` and `rollbackForOnTheClassRollsTheOrderBack`: `rollbackFor = Exception.class` works in both places.
- `methodWithItsOwnTransactionalLosesTheClassLevelRollbackRule`: the class has `@Transactional(rollbackFor = Exception.class)`. One method adds `@Transactional(timeout = 30)`. That method commits on a checked exception again: 1 row.

**Why.** The Spring reference, [Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html):

> Checked exceptions that are thrown from a transactional method do not result in a rollback in the default configuration.

The reason is hinted at in the javadoc of [`@EnableTransactionManagement.rollbackOn`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/annotation/EnableTransactionManagement.html#rollbackOn()), which also gives the framework's own advice:

> Unless you rely on EJB-style business exceptions with commit behavior, it is advisable to switch to `RollbackOn.ALL_EXCEPTIONS` for a consistent rollback even in case of a (potentially accidental) checked exception.

For the lost class-level rule, the Spring reference, [Using `@Transactional`](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html):

> The most derived location takes precedence when evaluating the transactional settings for a method.

The method-level annotation replaces the class-level one as a whole. The two are not merged.

**Read.** `case18_checkedexception/Checkout.java` and `CheckoutWithClassLevelRule.java`.

**The change.** For the whole application: `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)`, available since Spring Framework 6.2 (`RollbackOnAllExceptions.java`).

- `RollbackOnAllExceptionsTest.withTheSwitchACheckedExceptionRollsThePlainTransactionalMethodBack`.
- `withTheSwitchTheMethodThatLostItsClassLevelRuleRollsBackToo`.

**Who decided.** A framework default: roll back on unchecked exceptions only.

---

## Case 19. Constraints on a service method

`SignupRequest` has `@NotBlank` and `@Email`. The controller takes it as `@Valid @RequestBody`. The service method takes it as `@Valid` too, "to be safe". Later a file import is added, which calls the same service without the controller in front.

**What you'd expect.** An invalid signup is rejected whichever way it comes in.

**What happens.**

| The way in | Result | Test |
|---|---|---|
| The controller, `@Valid @RequestBody` | `400`, nothing saved | `controllerRejectsTheInvalidSignupWith400` |
| The controller, `@Email` directly on a `@RequestParam` | `400` | `controllerRejectsAnInvalidRequestParameterWith400` |
| The file import, calling `Signups.signUp(@Valid …)` | saved. The row has an empty name and the email "not-an-email". | `sameInvalidSignupThroughTheImportIsSavedBecauseNothingChecksTheServiceMethod` |
| The same service with `@Validated` on the class | `ConstraintViolationException`, nothing saved | `withValidatedOnTheServiceTheInvalidSignupThrows` |

The controller has no `@Validated` either. The same annotation is checked on a controller method and ignored on a service method.

**Why.** For services, the Spring reference, [Spring-driven Method Validation](https://docs.spring.io/spring-framework/reference/core/validation/beanvalidation.html#validation-beanvalidation-spring-method):

> To be eligible for Spring-driven method validation, target classes need to be annotated with Spring's `@Validated` annotation, which can optionally also declare the validation groups to use.

For controllers, the Spring reference, [Validation](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html) in Spring MVC:

> Java Bean Validation is applied to the method when `@Constraint` annotations such as `@Min`, `@NotBlank` and others are declared directly on method parameters, or on the method for the return value

No reason for the difference is stated in either place.

**Read.** `case19_validation/Signups.java`, `SignupController.java`, `SignupImport.java`. Then `ValidatedSignups.java`: one annotation differs.

**The change.** `@Validated` on the service class.

**Who decided.** A framework default: method validation applies only to classes marked `@Validated`.

**A lead that did not hold.** `controllerRejectsAListWithAnInvalidSignupWith400`: a `@Valid @RequestBody List<SignupRequest>` with an invalid element is rejected with `400` on this version. The elements are checked.

---

## Case 20. Configuration properties

`PartnerApiProperties` is a `@ConfigurationProperties("partner-api")` record with `@NotBlank String apiKey` and `@Min(1) int maxAttempts`, default 3.

**What you'd expect.** A key that is spelled wrong, or a value that breaks a constraint, stops the application at startup.

**What happens.** The application starts.

| What the properties say | Result | Test |
|---|---|---|
| `partner-api.max-atempts=10` (one "t" missing) | starts, `maxAttempts` is 3 | `misspelledKeyIsIgnoredAndTheDefaultIsUsed` |
| the same, with `ignoreUnknownFields = false` on the class | does not start: "The elements [partner-api.max-atempts] were left unbound" | `withIgnoreUnknownFieldsFalseTheMisspelledKeyStopsTheStartup` |
| no `api-key`, `max-attempts=0` | starts, `apiKey` is null and `maxAttempts` is 0 | `constraintAnnotationsWithoutValidatedAreNotChecked` |
| the same, with `@Validated` on the class | does not start | `withValidatedTheSameValuesStopTheStartup` |
| `spring.jpa.open-in-veiw=false` ("veiw"), one of Spring Boot's own properties | starts, and open-in-view is still on | `MisspelledSpringBootPropertyTest.applicationStartsAndOpenInViewIsStillOn` |

The last row connects to case 15: an attempt to switch open-in-view off, with a typo, changes nothing and says nothing.

**Why.** The javadoc of [`@ConfigurationProperties.ignoreUnknownFields`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/context/properties/ConfigurationProperties.html#ignoreUnknownFields()), default `true`:

> Flag to indicate that when binding to this object unknown fields should be ignored. An unknown field could be a sign of a mistake in the Properties.

The Spring Boot reference, [`@ConfigurationProperties` Validation](https://docs.spring.io/spring-boot/reference/features/external-config.html#features.external-config.typesafe-configuration-properties.validation):

> Spring Boot attempts to validate `@ConfigurationProperties` classes whenever they are annotated with Spring's `@Validated` annotation.

No reason for either default is stated there.

**Read.** `case20_configproperties/PartnerApiProperties.java`, then the two variants next to it. The tests for your own properties run in small contexts without a database.

**The change.** For your own properties: `ignoreUnknownFields = false` and `@Validated`. For Spring Boot's own properties, nothing tried here.

**Who decided.** A framework default, twice: unknown keys are ignored, and constraints are checked only with `@Validated`.

---

## Case 21. JSON fields that bind without complaint

The lead said: a JSON body with an unknown or a missing field binds without complaint. On this version that is half true.

| Request | Spring Boot 4 defaults (Jackson 3) | With `spring.jackson.use-jackson2-defaults=true` |
|---|---|---|
| `PATCH {"dailyLimt":20}` to a record with nullable fields (a misspelled field) | `200`, nothing changes. `misspelledFieldInAPatchIsDroppedAndTheEndpointAnswers200WhileNothingChanges` | not tested |
| `PUT {"dailyLimit":20}` to a record with a primitive `boolean emailEnabled` (a missing field) | `400`. `primitiveFieldTheClientLeftOutIsRejectedWith400` | `200`, `email_enabled` is stored as `false`. `primitiveFieldTheClientLeftOutIsStoredAsFalse` |
| `PUT {"emailEnabled":true,"dailyLimt":20}` (a misspelled primitive field) | `400`. `misspelledPrimitiveFieldIsRejectedWith400` | `200`, `daily_limit` is stored as 0. `misspelledPrimitiveFieldIsDroppedAndTheRealOneIsStoredAsZero` |

So on a fresh Spring Boot 4 application the silent part is the unknown field. It bites where every field may be absent, as in a PATCH: the client misspells a field, gets `200`, and nothing was changed. The missing primitive is only silent with the Jackson 2 defaults.

**Why.** The `400` comes from Jackson, with this message in the log: "Cannot map `null` into type `boolean` (set `DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES` to 'false' to allow)".

The switch back is documented in the Spring Boot how-to guide, [Customize the Jackson JsonMapper](https://docs.spring.io/spring-boot/how-to/spring-mvc.html#howto.spring-mvc.customize-jackson-jsonmapper):

> To ease the migration when working on an application that previously used Jackson 2, the auto-configured `JsonMapper` can be configured to use defaults that are as close as possible to those that Spring Boot used for Jackson 2. To enable these defaults, set `spring.jackson.use-jackson2-defaults` to `true`.

Why unknown fields are ignored by default is not stated in the Spring Boot reference. Jackson's own documentation was not read for this.

**Read.** `case21_json/PreferencesController.java`.

**The change.** `spring.jackson.deserialization.fail-on-unknown-properties=true` (`StrictJsonBindingTest.misspelledFieldInAPatchIsRejectedWith400`).

**Who decided.** A framework default: Jackson's, carried by Spring Boot. With the migration property, a setting you wrote.

---

## Case 22. A cache that goes its own way

`PriceList.priceOf(sku)` is `@Cacheable("prices")`. Two things go wrong around it, independently.

### 22a. The evict that removes nothing

`changePrice(String sku, int newPrice)` is annotated `@CacheEvict("prices")`.

**What you'd expect.** After a price change the next read gets the new price.

**What happens.** The database has the new price. The application keeps answering with the old one.

- `evictWithTheDefaultKeyRemovesNothingAndTheOldPriceKeepsComingBack`: the row says 20, `priceOf("BOOK")` says 10.
- `springBootsDefaultCacheIsAPlainMapWithoutAnExpiryTime`: the default cache is a `ConcurrentMapCacheManager`. Nothing expires.
- `evictWithTheSkuAsKeyMakesTheNextReadGoToTheDatabase`: with `key = "#sku"`, the next read says 20.

**Why.** The Spring reference, [Default Key Generation](https://docs.spring.io/spring-framework/reference/integration/cache/annotations.html#cache-annotations-cacheable-default-key):

> * If no parameters are given, return `SimpleKey.EMPTY`.
> * If only one parameter is given, return that instance.
> * If more than one parameter is given, return a `SimpleKey` that contains all parameters.

`priceOf(sku)` stores under the sku. `changePrice(sku, newPrice)` evicts the key made of the sku and the new price together. No entry has that key, and evicting a key that is not there is not an error.

### 22b. The cache keeps what the database rolled back

`SeasonalSale.apply()` changes several prices in one transaction. Each change goes through a `@CachePut` method. One price is invalid, so the sale is rolled back.

- `CacheAfterRollbackTest.cacheKeepsThePriceThatTheDatabaseRolledBack`: the row says 10 again. `priceOf("BOOK")` says 5, a price that never existed.
- `TransactionAwareCacheAfterRollbackTest.transactionAwareCacheDropsThePriceTogetherWithTheRollback`: with the cache manager wrapped, `priceOf("BOOK")` says 10.
- `transactionAwareCacheStillStoresThePriceWhenTheSaleCommits`.

**Why.** The cache is not part of the transaction unless you make it so. The javadoc of [`TransactionAwareCacheManagerProxy`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/cache/transaction/TransactionAwareCacheManagerProxy.html):

> Proxy for a target `CacheManager`, exposing transaction-aware `Cache` objects which synchronize their `Cache.put(java.lang.Object, java.lang.Object)` operations with Spring-managed transactions (through Spring's `TransactionSynchronizationManager`), performing the actual cache put operation only in the after-commit phase of a successful transaction.

No reason is stated for leaving this off by default.

**Read.** `case22_caching/PriceList.java` and `SeasonalSale.java`. `CachingSwitchedOn.java` is the `@EnableCaching` switch.

**The change.** 22a: name the key, `key = "#sku"`. 22b: `TransactionAwareCacheManagerProxy` (`TransactionAwareCache.java`). Nothing tried here makes either one loud.

**Who decided.** A framework default in both: the key is built from all parameters, and the cache does not wait for the commit.

---

## Case 23. Annotations that wait for a switch

Four annotated methods from this project: `@Async` (case 11), `@Scheduled` (case 13), `@Cacheable` (case 22) and `@Retryable`, which is new in Spring Framework 7.

**What you'd expect.** An annotation that is not active says so.

**What happens.** Without its switch, each annotation does nothing, and nothing is said.

| Annotation | Without its switch (`AnnotationsWithoutTheirSwitchTest`) | With it (`AnnotationsWithTheirSwitchTest`) |
|---|---|---|
| `@Async` | runs on the caller's thread: `asyncMethodRunsOnTheCallersThread` | `@EnableAsync`: another thread |
| `@Retryable(maxRetries = 3)` | called once, and the first failure reaches the caller: `retryableMethodIsCalledOnceAndTheFirstFailureReachesTheCaller` | `@EnableResilientMethods`: called three times, returns "UP" |
| `@Cacheable` | goes to the database every time: `cacheableMethodGoesToTheDatabaseEveryTime` | `@EnableCaching`: answers from the cache |
| `@Scheduled(fixedDelay = 100)` | never runs: `scheduledJobNeverRuns` | `@EnableScheduling`: runs |

The row that fits "nothing threw" best is `@Scheduled`: a job that never runs has no caller to notice.

**The switch can be pressed by someone else.** This project has no `@EnableAsync` and no `@EnableScheduling` of its own. `SwitchedOnByALibraryTest` runs the application as its classpath configures it:

- `asyncMethodRunsOnAnotherThreadBecauseSpringModulithsEventRegistrySwitchedAsyncOn`.
- `scheduledJobRunsBecauseSpringModulithsMomentsModuleSwitchedSchedulingOn`.

From the source: `@EnableAsync` sits on Spring Modulith's [`EventPublicationAutoConfiguration`](https://github.com/spring-projects/spring-modulith/blob/2.2.0/spring-modulith-events/spring-modulith-events-core/src/main/java/org/springframework/modulith/events/config/EventPublicationAutoConfiguration.java), and `@EnableScheduling` on its [`MomentsAutoConfiguration`](https://github.com/spring-projects/spring-modulith/blob/2.2.0/spring-modulith-moments/src/main/java/org/springframework/modulith/moments/autoconfigure/MomentsAutoConfiguration.java). Take the starter away, or switch Moments off with one property, and the application's own `@Async` and `@Scheduled` methods change behaviour without a word. The first table shows that state: its tests run without the registry and with `spring.modulith.moments.enabled=false`.

**Why.** The Spring reference, [Enabling Resilient Methods](https://docs.spring.io/spring-framework/reference/core/resilience.html#resilience-annotations-configuration):

> Like many of Spring's core annotation-based features, `@Retryable` and `@ConcurrencyLimit` are designed as metadata that you can choose to honor or ignore.

**Read.** `case23_switches/PartnerClient.java` and `ResilienceSwitchedOn.java`. The other three methods live in cases 11, 13 and 22.

**The change.** The switch. Nothing tried here makes a missing switch loud.

**Who decided.** A framework default, stated as a design choice. In this project a library decided for two of the four.

**Not tested.** `@EnableRetry` from the older Spring Retry project together with the new `@Retryable`, and `@PreAuthorize` without `@EnableMethodSecurity` (Spring Security is not in this project).

---

## Case 24. Two requests, two fields, one update lost

Two requests for the same contact at the same time. One changes the email, the other changes the phone number. The email change takes a while, because it verifies the address first.

**What you'd expect.** Both changes are stored. They touch different columns.

**What happens.** The new phone number disappears. Both requests return normally.

| The entity | Row afterwards | Test |
|---|---|---|
| `Contact`, a plain entity | new email, **old** phone | `changeToTheEmailSilentlyUndoesTheOtherRequestsChangeToThePhone` |
| the same email change written as SQL, `update contacts set email = ?` | new email, new phone | `sameEmailChangeWrittenAsSqlKeepsThePhone` |
| `VersionedContact`, with a `@Version` field | old email, new phone. The email request gets `ObjectOptimisticLockingFailureException`. | `withAVersionFieldTheSecondCommitThrows` |
| `DynamicUpdateContact`, with `@DynamicUpdate` | new email, new phone | `withDynamicUpdateBothChangesSurvive` |

**Why.** Hibernate writes every column of a changed entity, with the values it loaded. The email request loaded the old phone number and writes it back. The javadoc of [`@DynamicUpdate`](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/DynamicUpdate.html) describes the alternative, and the reason it is not the default:

> Specifies that SQL `update` statements for the annotated entity are generated dynamically, and only include columns which are actually being updated.
>
> This might result in improved performance if it is common to change only some of the attributes of the entity. However, there is a cost associated with generating the SQL at runtime.

**Read.** `case24_lostupdate/ContactService.java`. `EmailCheck.java` stands in for the slow verification, and the test holds it open to make the overlap certain.

**The change.** `@Version` makes it loud. `@DynamicUpdate` removes the loss for changes to different fields, and stays silent when both requests change the same field. That last part is not tested.

**Who decided.** A framework default: Hibernate's full-row update.

---

## Case 25. `BeanUtils.copyProperties` skips what does not match

`Registrations.register()` copies a form object into a draft with `BeanUtils.copyProperties`. In the form, `email` was renamed to `emailAddress`. `visits` is a `String` in the form and an `int` in the draft.

**What you'd expect.** A property that cannot be copied is reported.

**What happens.** It is skipped.

- `propertyWithADifferentNameOrTypeIsSkippedWithoutAWord`: `name` is copied. `email` stays null. `visits` stays 0.
- `customerIsRegisteredWithoutTheEmailTheFormCarried`: the customer row has the name and a null email.

**Why.** The javadoc of [`BeanUtils.copyProperties`](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/beans/BeanUtils.html#copyProperties(java.lang.Object,java.lang.Object)):

> Note: The source and target classes do not have to match or even be derived from each other, as long as the properties match. Any bean properties that the source bean exposes but the target bean does not will silently be ignored.

The javadoc names the missing property. The skipped type mismatch is from the test, not from that sentence.

**Read.** `case25_copyproperties/Registrations.java`.

**The change.** Nothing in Spring. Copy the fields by hand, or keep a test that compares every field.

**Who decided.** A framework default, documented with the word "silently".

---

## Case 26. Spring Modulith: an event from a read-only transaction

Case 8 is settled: when a listener fails, its row stays in `event_publication` until you retry it. This case is about when that row is never written.

`Reports` is a reporting service with `@Transactional(readOnly = true)` on the class. `requestOrderReport()` reads, then publishes `ReportRequested`. An `@ApplicationModuleListener` mails the report.

**What you'd expect.** The registry records the publication, as it does for any event with a transactional listener.

**What happens.** The listener runs. No row is written, whether the listener succeeds or fails.

- `fromAReadWriteTransactionAFailedListenerLeavesAFailedRow`: the reference point. One `FAILED` row.
- `fromAReadOnlyTransactionTheListenerStillRunsButNoPublicationRowIsEverWritten`: the mail goes out, and `event_publication` has no row for it.
- `fromAReadOnlyTransactionAFailedListenerLeavesNothingToRetryFrom`: the mail server is down. The listener ran once and failed. No row. The caller sees nothing. The test output shows one ERROR line from Spring's async support, which the test does not assert.

**Why.** The Spring Modulith reference, [The Event Publication Registry](https://docs.spring.io/spring-modulith/reference/events.html#publication-registry):

> On event publication, it finds out about the transactional event listeners that will get the event delivered and writes entries for each of them (dark blue) into an event publication log as part of the original business transaction.

"As part of the original business transaction" is the point. From the source: the JPA flavour of the registry stores the entry with [`entityManager.persist()`](https://github.com/spring-projects/spring-modulith/blob/2.2.0/spring-modulith-events/spring-modulith-events-jpa/src/main/java/org/springframework/modulith/events/jpa/JpaEventPublicationRepository.java). The business transaction here is read-only, and case 4 showed what Hibernate does with a write inside one: it is never sent.

The reference does not mention read-only transactions. This is not listed as a possible bug, because each part behaves as documented. It is the combination that is not written down anywhere.

**Read.** `case26_modulithreadonly/Reports.java` and `MailReport.java`.

**The change.** Publish from a read-write transaction. Nothing tried here makes the read-only publish loud.

**Who decided.** A setting you wrote (`readOnly = true`), carried out by Hibernate, as in case 4.

**Not tested.** Spring Modulith's JDBC flavour of the registry. With plain SQL, PostgreSQL rejected the write in case 3, so the result may well differ.

---

## Case 27. An event with a type parameter

`EntityCreated<T>` is one event class for every kind of entity. `Welcome` has two listeners: one for `EntityCreated<Customer>`, one for `EntityCreated<Order>`.

**What you'd expect.** Publishing `new EntityCreated<>(customer)` calls the customer listener.

**What happens.** It calls nobody.

- `eventWithATypeParameterReachesNoListenerAtAll`: neither listener is called. Nothing throws.
- `eventThatTellsSpringItsTypeReachesTheListenerForThatType`: the same event implementing `ResolvableTypeProvider` reaches the customer listener only.

**Why.** The Spring reference, [Generic Events](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html#context-functionality-events-generics):

> Due to type erasure, this works only if the event that is fired resolves the generic parameters on which the event listener filters (that is, something like `class PersonCreatedEvent extends EntityCreatedEvent<Person> { ... }`).

**Read.** `case27_genericevents/Welcome.java`, `EntityCreated.java`, `TypedEntityCreated.java`.

**The change.** `ResolvableTypeProvider` on the event, or one event class per entity type. Nothing tried here makes the undelivered event loud.

**Who decided.** A consequence of your own design (a generic event) meeting Java's type erasure. It is documented.

---

## Case 28. Plain SQL after commit, with auto-commit off

Case 5 left a question open: why does the plain SQL write after commit reach the database when the JPA write does not? This case answers it with one setting.

- `PlainSqlAfterCommitWithAutoCommitTest.withThePoolsDefaultThePlainSqlWriteAfterCommitLands`: the reference point, case 5's result.
- `PlainSqlAfterCommitWithoutAutoCommitTest.withAutoCommitOffInThePoolThePlainSqlWriteAfterCommitIsLostToo`: the same code from case 5 with `spring.datasource.hikari.auto-commit=false`. The order is there, the audit row is not. Nothing throws.

**Why.** Both test classes ask the connection, right after the commit, whether auto-commit is on. That is the moment an after-commit listener runs.

| The pool hands out connections with | Auto-commit right after the commit | What a plain SQL statement does at that moment | Test |
|---|---|---|---|
| auto-commit on (the default) | on | It is committed on its own. | `rightAfterTheCommitTheConnectionIsInAutoCommitMode` |
| auto-commit off | off | It opens a new database transaction, and nothing commits that one. | `rightAfterTheCommitTheConnectionIsNotInAutoCommitMode` |

So in case 5 the SQL write landed because, by the time the listener ran, the connection behaved as if there were no transaction at all. The JPA write in case 5 is a different matter: Hibernate never sent it.

Which class switches auto-commit back on after the commit was not traced in the source.

`spring.datasource.hikari.auto-commit=false` is not an exotic setting. From the source: when it is set, Spring Boot's [`HibernateJpaConfiguration`](https://github.com/spring-projects/spring-boot/blob/v4.2.1/module/spring-boot-hibernate/src/main/java/org/springframework/boot/hibernate/autoconfigure/HibernateJpaConfiguration.java) also sets Hibernate's `provider_disables_autocommit`. What that saves is not measured here.

**Read.** The test classes in `src/test/java/dev/nothingthrew/case28_sqlaftercommit/`. There is no new production code: the tests use case 5's `jdbc` variant as it is.

**The change.** As in case 5: `REQUIRES_NEW` on the service called after commit. That is not tested again here with auto-commit off.

**Who decided.** A setting you wrote (auto-commit off in the pool), which changes what case 5 found.

---

## Case 29. Work on another thread

Two ways a transactional method hands work to another thread.

### 29a. An `@Async` call inside the transaction

`OrderDesk.placeOrder()` saves the order, calls the `@Async` method `Confirmations.sendFor(orderId)`, and carries on with the rest of its transaction.

**What happens.** The other thread looks for the order and does not find it: it is not committed yet. No confirmation goes out.

- `asyncMethodCalledInsideTheTransactionCannotFindTheOrderAndNoConfirmationGoesOut`: 1 order row, no confirmation, and one ERROR line in the log (`NoSuchElementException`, as in case 11).
- `handingOverAfterTheCommitSendsTheConfirmation`: the same `@Async` method called from a `@TransactionalEventListener`.

"The rest of its transaction" is a 300 ms sleep in `placeOrder()`. Without it the outcome is a race, and that is not tested.

### 29b. A parallel stream inside the transaction

`OrderDesk.importOrders()` is `@Transactional` and saves 200 orders with `parallelStream()`. The last one is invalid, so the method throws.

**What happens.** The caller is told: it gets the exception. But the import is not rolled back as a whole.

- `ordersSavedOnTheThreadsOfAParallelStreamSurviveTheRollback`: more than 0 and fewer than 200 order rows remain. The saves on the stream's other threads committed one by one. The saves on the caller's thread were rolled back.
- `sameImportOnTheCallersThreadRollsEverythingBack`: with a plain loop, 0 rows.

**Why.** The Spring reference, [Understanding the Spring Framework's Declarative Transaction Implementation](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-decl-explained.html):

> `@Transactional` commonly works with thread-bound transactions managed by `PlatformTransactionManager`, exposing a transaction to all data access operations within the current execution thread. Note: This does *not* propagate to newly started threads within the method.

**Read.** `case29_otherthread/OrderDesk.java` and `Confirmations.java`.

**The change.** 29a: hand over after the commit (`ConfirmAfterCommit.java`). 29b: a plain loop. Nothing tried here makes either one loud.

**Who decided.** A consequence of your own design: the work left the thread that holds the transaction.

---

## Case 30. A Kafka record that keeps failing

`ReserveStock` is a `@KafkaListener`. It reserves stock in a warehouse system, and the warehouse is down.

**What you'd expect.** The record comes back until the work is done. Kafka delivers at least once.

**What happens.** The listener is called ten times, with no pause that Spring adds. Then the record is logged, and the consumer group's offset moves past it.

- `whenTheWarehouseIsUpTheStockIsReserved`: the test a team would naturally write. It is green.
- `afterTenFailedAttemptsTheRecordIsLoggedAndTheGroupsOffsetMovesPastIt`: ten attempts, no stock reserved, and the offset that the group has committed, read from the broker, is one past the record. The log has one ERROR line: "Backoff FixedBackOffExecution[interval=0, currentAttempts=10, maxAttempts=9] exhausted for orders.placed-0@…".
- `whenTheWarehouseIsBackNobodyTriesTheSkippedRecordAgain_notEvenAfterTheListenerRestarts`: the warehouse comes back and the listener is stopped and started. The next record is processed. For the two seconds the test waits, the skipped record is not tried again. It is still in the topic. No listener of this group will read it.
- `listenerStoppedDuringTheTenAttemptsGetsTheRecordAgainAfterItRestarts`: the offset moves only after the tenth attempt. A listener that stops earlier gets the record again.
- `noKafkaPropertyIsSetInThisApplication`.

**How long the ten attempts take.** About 4.6 seconds in the runs here (between 4,559 and 4,585 ms in five runs, printed by the second test, which asserts only "less than 30 seconds"). The configured pause between attempts is 0. My reading is that the time comes from the consumer waiting for its fetch after each seek (`fetch.max.wait.ms`, 500 ms by default). That reading is not tested. So an outage of the warehouse that lasts longer than about five seconds loses the record.

**Why.** The Spring for Apache Kafka reference, [DefaultErrorHandler](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html#default-eh):

> The error handler can recover (skip) a record that keeps failing. By default, after ten failures, the failed record is logged (at the `ERROR` level).

And about its default back-off, on the same page:

> For a record listener, this will retry a delivery up to 2 times (3 delivery attempts) with a back off of 1 second, instead of the default configuration (`FixedBackOff(0L, 9)`). Failures are simply logged after retries are exhausted.

No reason for ten attempts or for the missing pause is stated there, or in the javadoc of [`DefaultErrorHandler`](https://github.com/spring-projects/spring-kafka/blob/v4.2.1/spring-kafka/src/main/java/org/springframework/kafka/listener/DefaultErrorHandler.java) ("the default back off (9 retries, no delay)").

**Read.** `case30_failingrecord/ReserveStock.java`. `Warehouse.java` stands in for the warehouse.

**The change.** A dead-letter topic: one bean, `deadletter/DeadLetterTopic.java`. Spring Boot hands a `CommonErrorHandler` bean to the listener container factory it configures.

- `RecordThatKeepsFailingWithADeadLetterTopicTest.withADeadLetterTopicTheRecordIsStillGivenUpAfterTenAttemptsButItIsKeptInTheDeadLetterTopic`: still ten attempts, and the record is in `orders.placed-dlt` afterwards.

So the fix most people name does work for a listener that takes one record at a time. Case 31 shows where it does less.

**Who decided.** A framework default: the error handler of Spring for Apache Kafka, with ten attempts, no pause and a recoverer that only logs.

**Not tested.** A pause between the attempts, `@RetryableTopic`, and what happens when the send to the dead-letter topic fails.

---

## Case 31. One bad record in a batch

`ImportOrders` is a batch listener (`batch = "true"`). It gets a list of lines such as "Ada,100" and imports them in one database transaction. One line, "Carl,12o", is not a number.

**What you'd expect.** The bad line is given up, as in case 30. The good lines are imported.

**What happens.** All five lines are given up, the four good ones too.

| Listener | Rows in `orders` afterwards | Test |
|---|---|---|
| `ImportOrders`: one transaction for the batch | none. The listener is called ten times with all five lines, then the log has one ERROR line: "Records discarded: orders.imported-0@0,…,orders.imported-0@4". | `oneBadLineMakesTheListenerDiscardTheWholeBatchAfterTenAttempts` |
| The same, with the dead-letter topic of case 30 | none. All five lines are in `orders.imported-dlt`, the four good ones too. | `OneBadRecordInABatchWithADeadLetterTopicTest.withADeadLetterTopicTheFourGoodLinesGoToTheDeadLetterTopicTogetherWithTheBadOne` |
| `ImportOrdersAndNameTheBadRecord`: the documented way, one transaction per line | Ada, Bob, Dora, Eve | `namingTheBadRecordWithOneTransactionPerLineLosesOnlyTheBadLine` |
| `ImportOrdersInOneTransactionAndNameTheBadRecord`: the documented way, still one transaction for the batch | Dora, Eve. Ada and Bob are gone. | `namingTheBadRecordInsideOneTransactionLosesTheGoodLinesBeforeIt` |

- `batchOfGoodLinesIsImported`: the test a team would naturally write. It is green.
- In the first row the ten attempts took between 8 and 14 ms in the runs here (printed by the test, which asserts only "less than 30 seconds"). The batch is retried from memory, so nothing waits for a fetch.
- In the last row the service was called with 5, 3, 3, 3, 3, 3, 3, 3, 3, 3 and 2 lines. Ada and Bob never came back: the container had committed their offsets, and the transaction that held their rows had rolled back.

**Why.** The Spring for Apache Kafka reference, [Retrying Complete Batches](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html#retrying-batch-eh), gives the reason:

> There is no guarantee that, when a batch is redelivered, the batch has the same number of records and/or the redelivered records are in the same order. It is impossible, therefore, to easily maintain retry state for a batch.

And what follows from it:

> If a batch listener throws an exception that is not a `BatchListenerFailedException`, the retries are performed from the in-memory batch of records.

> If/when retries are exhausted, the `ConsumerRecordRecoverer` is called for each record in the batch.

For the documented way, [DefaultErrorHandler](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html#default-eh) on the same page lists what the container does when the listener names the failed record. The first step is the one that costs Ada and Bob:

> Commit the offsets of the records before the index.

The reference does not mention a transaction around the batch at that point.

**Read.** `case31_batch/ImportOrders.java` and `OrderImport.java`. Then the two listeners that name the bad record.

**The change.** Throw `BatchListenerFailedException` with the index of the bad record, and do not keep the records before it in a transaction that this exception rolls back.

**Who decided.** A framework default: without the index, the container cannot know which record failed. In the last row, a consequence of your own design meeting that default.

**Not tested.** A batch that arrives in more than one poll, and Kafka transactions around the listener.

---

## Case 32. A failed send

`OrderService.placeOrder()` saves an order and publishes `OrderPlaced`. `AnnounceOrderPlaced` is a `@TransactionalEventListener`. After the commit it calls `kafkaTemplate.send(…)`.

**What you'd expect.** If the message cannot be sent, whoever placed the order hears about it.

**What happens.** It depends on when the send fails. Only a failure that the client finds before it sends anything throws from `send()`. And behind an after-commit listener, not even that reaches the caller.

| How the send fails | What `send()` does | Behind the after-commit listener, the caller of `placeOrder()` sees | Test |
|---|---|---|---|
| The record is larger than the client's own limit (`max.request.size`, 1 MB) | throws `KafkaException: Send failed` | not tested | `FailedSendTest.recordLargerThanTheClientsOwnLimitThrowsFromSend` |
| The serializer cannot handle the value | throws `SerializationException` | not tested | `valueThatTheSerializerCannotHandleThrowsFromSend` |
| The broker refuses the record | returns normally. The future fails a moment later. | nothing. The order is committed. One ERROR line from `LoggingProducerListener`. | `whenTheBrokerRefusesTheRecordTheCallerSeesNothingAndTheFailureIsOnlyLogged` |
| There is no broker at the address | waits for `max.block.ms`, then throws `KafkaException: Send failed` | nothing, after the wait. The order is committed. One ERROR line: "TransactionSynchronization.afterCompletion threw exception". | `SendWithoutABrokerTest.withoutABrokerSendBlocksForMaxBlockMsAndThenThrows`, `fromAnAfterCommitListenerThatExceptionIsOnlyLoggedAndTheOrderStaysCommitted` |
| The broker was there and is killed | the same: waits, then throws | nothing, after the wait. The message never goes out, also not when the broker is back. | `SendWhenTheBrokerStopsAnsweringTest.whenTheBrokerIsGoneSendWaitsAndThrows_andBehindAnAfterCommitListenerTheCallerSeesNothing` |
| The broker was there and is frozen | returns at once. The future fails after `delivery.timeout.ms`. | nothing. One ERROR line: "Expiring 1 record(s) … The request has not been sent, or no server response has been received yet." And the record **is** in the topic once the broker wakes up. | `whenTheBrokerIsFrozenTheCallerSeesNothing_theSendIsLoggedAsFailed_andTheRecordArrivesAnyway` |
| The topic does not exist | succeeds. The broker of this image creates the topic. | not tested | `FailedSendTest.sendToATopicThatDoesNotExistSucceedsBecauseTheBrokerCreatesTheTopic` |

- `whenTheBrokerAcceptsTheRecordTheMessageGoesOut`: the test a team would naturally write. It is green.
- `noKafkaPropertyIsSetInThisApplication_andAcksAllIsAlreadyTheClientsDefault`: `FailedSendTest` sets no Kafka property. `acks=all` and `retries=2147483647` are already the Kafka client's defaults, so neither is a fix.

How the tests make a send fail:

- **The broker refuses the record.** The topic gets a size limit of 300 bytes, and the order has a customer name of 240 characters. That is a setting of the topic, not of the application.
- **Killed and frozen.** `SendWhenTheBrokerStopsAnsweringTest` has a broker of its own, kills it with `docker kill` or freezes it with `docker pause`, and brings it back.
- **Not tested at the default.** Three waits of the Kafka client are shortened in `SendWhenTheBrokerStopsAnsweringTest` and `SendWithoutABrokerTest`: `max.block.ms` from 60 seconds to 2, `delivery.timeout.ms` from 120 seconds to 3, `request.timeout.ms` from 30 seconds to 1. One run on 22 December 2026 had `max.block.ms` at its default by accident: `placeOrder()` returned normally after 60.01 seconds.

**The fixes people believe in.**

| The fix | Does it help? | Test |
|---|---|---|
| Read the future: `send(…).get()` | Yes, for a caller that calls `send()` itself. | `futureCarriesTheFailureForACallerWhoAsks` |
| Wait for the future inside the after-commit listener: `send(…).join()` | No. The exception is thrown after the commit, and there it is only logged (case 14). The caller sees nothing, the order is committed, no message. | `waitingForTheFutureInAnAfterCommitListenerStillTellsTheCallerNothing` |
| Wait for the future before the commit (`phase = BEFORE_COMMIT`) | Yes. The caller gets the exception and the order is rolled back. | `waitingForTheFutureBeforeTheCommitReachesTheCallerAndRollsTheOrderBack` |
| Raise `max.request.size`, which the exception for a large record names | It makes things quieter. `send()` no longer throws for a 2 MB record. The broker, with its own limit unchanged, refuses it, and that refusal is only in the future and in the log. | `SendOfALargeRecordWithARaisedClientLimitTest.afterRaisingTheClientLimitSendNoLongerThrowsAndTheBrokersRefusalIsOnlyInTheFutureAndTheLog` |
| Send inside the transaction, not after it | For a send that throws: the caller gets the exception and the order is rolled back. For a send that fails later: not tested, and case 36 shows what this placement costs. | `SendWithoutABrokerTest.fromInsideTheTransactionTheSameExceptionReachesTheCallerAndRollsTheOrderBack` |

**The same send inside a Kafka listener** (`FailedSendInsideAListenerTest`). `ForwardCheckedPayments` reads a payment and passes it on with `kafkaTemplate.send(…)`. The application has the dead-letter topic of case 30.

- `whenTheSendFailsTheConsumedRecordIsCommittedAndNeitherRetriesNorTheDeadLetterTopicSeeIt`: the listener returned normally, so the record counts as done. No retry, nothing in the dead-letter topic, one ERROR line from `LoggingProducerListener`.
- `whenTheListenerWaitsForTheSendTheFailedRecordGoesThroughTheRetriesAndEndsInTheDeadLetterTopic`: with `.join()` the failed send is a failed record, and case 30 takes over.

**Why.** The Spring for Apache Kafka reference, [Sending Messages](https://docs.spring.io/spring-kafka/reference/kafka/sending-messages.html):

> Notice that the send methods return a `CompletableFuture<SendResult>`.

> By default, the template is configured with a `LoggingProducerListener`, which logs errors and does nothing when the send is successful.

From the source: [`KafkaTemplate.doSend()`](https://github.com/spring-projects/spring-kafka/blob/v4.2.1/spring-kafka/src/main/java/org/springframework/kafka/core/KafkaTemplate.java) throws only when the producer's own future is already done when it returns ("Maybe an immediate failure").

The Kafka client's configuration documentation gives the two waits. [`delivery.timeout.ms`](https://kafka.apache.org/44/configuration/producer-configs/), 120000 by default:

> An upper bound on the time to report success or failure after a call to `send()` returns.

[`max.block.ms`](https://kafka.apache.org/44/configuration/producer-configs/), 60000 by default:

> For `send()` this timeout bounds the total time waiting for both metadata fetch and buffer allocation

A killed broker and a missing broker take the same path because the client forgets what it knew about the cluster. The log says "Rebootstrapping with …". [`metadata.recovery.strategy`](https://kafka.apache.org/44/configuration/producer-configs/), `rebootstrap` by default:

> Controls how the client recovers when none of the brokers known to it is available. If set to `none`, the client fails. If set to `rebootstrap`, the client repeats the bootstrap process using `bootstrap.servers`.

Why the failure stays in the log after the commit is case 14.

**Read.** `case32_failedsend/aftercommit/` (two small files). Then `waiting/AnnounceOrderPlaced.java` and `beforecommit/AnnounceOrderPlaced.java`: one call and one attribute differ. Then `insidelistener/`.

**The change.** Nothing on the listener makes an after-commit send loud for the caller. What is tested: waiting for the future before the commit, and for a Kafka listener, waiting for the future inside the listener. A table that records what still has to be sent (an outbox) is not built here. From the source: Spring Modulith's Kafka externalizer returns the future of `send()`, and its registry completes a publication only when that future does. That is not tested.

**Who decided.** A framework default (the send returns a future, and failures go to a listener that logs), two defaults of the Kafka client that Spring Boot carries (`max.block.ms`, `delivery.timeout.ms`), and a consequence of your own design (sending after the commit).

**Not tested.** A cluster with more than one broker, a broker that does not create topics by itself on the sending side, and a send that fails while the application shuts down.

---

## Case 33. A Kafka listener that hands the work to another thread

`SendConfirmations` is a `@KafkaListener`. The mail server is slow, so the listener calls an `@Async` method and returns. The mail server is down.

**What you'd expect.** A record whose work failed comes back, or at least reaches the error handler of case 30.

**What happens.** The record counts as consumed when the listener returns. The work fails afterwards, on another thread, and Kafka knows nothing about it.

| The listener | Attempts | The log | Test |
|---|---|---|---|
| calls an `@Async void` method | 1 | one ERROR line from Spring's async support, as in case 11 | `failureOnTheOtherThreadComesAfterTheRecordCountsAsConsumed_oneAttemptAndOneLogLine` |
| calls an `@Async` method that returns a `Future`, and ignores it | 1 | nothing at all | `withAFutureNobodyReadsThereIsNotEvenALogLine` |
| returns that `Future` to the container (the documented way since 3.2) | 10 | the ERROR line of case 30 | `returningTheFutureHandsTheFailureToTheErrorHandler_tenAttemptsAndThenTheLogLineOfCase30` |

- `whenTheMailServerIsUpTheConfirmationGoesOut`: the test a team would naturally write. It is green.
- `noKafkaPropertyIsSetInThisApplication`.

So the documented way leads back to case 30: ten attempts, one log line, and the listener moves on.

**Why.** For the first two rows: case 11, with a listener in front. For the third, the Spring for Apache Kafka reference, [Asynchronous `@KafkaListener` Return Types](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/async-returns.html):

> The `AckMode` will be automatically set the `MANUAL` and enable out-of-order commits when async return types are detected; instead, the asynchronous completion will ack when the async operation completes. When the async result is completed with an error, whether the message is recover or not depends on the container error handler.

**One more finding, listed under "Possible bugs" below and not counted as part of this case.** With the returned `Future`, the group's offset moves past the record after the first failed attempt, while the other nine are still to come. `returningTheFuture_theOffsetIsCommittedAfterTheFirstFailure_soAListenerStoppedDuringTheRetriesLosesTheRecord` shows it, and shows that a listener stopped in that window does not get the record back. The blocking listener of case 30 does (`listenerStoppedDuringTheTenAttemptsGetsTheRecordAgainAfterItRestarts`).

**Read.** `case33_handoff/SendConfirmations.java`, then the two listeners next to it. `ConfirmationMailer.java` has the `@Async` methods. The mail server and the `@EnableAsync` switch are those of case 11.

**The change.** Do the work on the listener's thread, or return the future. Neither keeps the record: both end in case 30.

**Who decided.** A consequence of your own design: the work left the thread whose return tells the container that the record is done.

**Not tested.** Work that is still queued in memory when the process is killed, and `Mono` or Kotlin `suspend` listeners.

---

## Case 34. A consumer group without stored offsets

`ShipPaidOrders` is a `@KafkaListener` with `id = "shipping"`. Three records are in the topic before the application starts for the first time.

**What you'd expect.** A consumer that is new to a topic reads what is in the topic.

**What happens.** It starts at the end. The three records are never read.

- `recordsThatWereInTheTopicBeforeTheGroupFirstStartedAreNeverRead`: the listener ships order 4, which arrives after it started. For the two seconds the test waits, orders 1 to 3 do not arrive. The group's committed offset is 4.
- `groupWithStoredOffsetsCarriesOnWhereItStopped`: the reference point. The listener is stopped, two records arrive, the listener starts again and ships both.
- `whenTheGroupsStoredOffsetsAreGoneTheListenerStartsAtTheEndAgainAndSkipsWhatArrivedMeanwhile`: the same stop and start, but the group's offsets are gone in between. The two records that arrived meanwhile are skipped.
- `noKafkaPropertyIsSetInThisApplication_andTheClientsDefaultIsToStartAtTheEnd`.

"New" covers more than a new service. A group is new to the broker after the listener's `id` or `groupId` was renamed too. And a group's offsets go away by themselves: the broker drops them when the group has had no member for `offsets.retention.minutes`, 7 days by default. The test does not wait a week. It deletes the group, and labels the real expiry as not tested.

**Why.** The Kafka client's configuration documentation, [`auto.offset.reset`](https://kafka.apache.org/44/configuration/consumer-configs/), `latest` by default:

> What to do when there is no initial offset in Kafka or if the current offset does not exist any more on the server (e.g. because that data has been deleted)

The same entry warns about a third way to get there, which is not tested here:

> Note that increasing a topic's partition count while this config is set to `latest` may cause silent message loss: producers may begin appending records to a newly created partition before the consumer discovers it, and `latest` resets the position to the log end offset, skipping any records produced during that discovery gap.

The broker's [`offsets.retention.minutes`](https://kafka.apache.org/44/configuration/broker-configs/):

> For subscribed consumers, committed offset of a specific partition will be expired and discarded when 1) this retention period has elapsed after the consumer group loses all its consumers (i.e. becomes empty)

No reason for `latest` as the default is stated in that entry. Spring Boot sets nothing here: from the source, `spring.kafka.consumer.auto-offset-reset` has no default in [`KafkaProperties`](https://github.com/spring-projects/spring-boot/blob/v4.2.1/module/spring-boot-kafka/src/main/java/org/springframework/boot/kafka/autoconfigure/KafkaProperties.java). Spring for Apache Kafka's own [quick tour](https://docs.spring.io/spring-kafka/reference/quick-tour.html) sets `spring.kafka.consumer.auto-offset-reset=earliest` in its Spring Boot example.

**Read.** `case34_newgroup/ShipPaidOrders.java`. The test support class `RecordsSentBeforeTheListenerStarts` puts the three records into the topic while the application starts, before any listener does.

**The change.** `spring.kafka.consumer.auto-offset-reset=earliest` (`NewConsumerGroupThatStartsAtTheBeginningTest`).

- `withEarliestANewGroupReadsWhatWasInTheTopicBeforeItStarted`.
- `withEarliestAGroupWhoseOffsetsAreGoneGetsEveryRecordInTheTopicAgain`: the other side of the same setting. Orders 1 to 3 are shipped a second time.

**Who decided.** A default of the Kafka client that Spring Boot carries. The seven days are a default of the broker.

**Not tested.** The real expiry after seven days, a topic that gets more partitions, and `by_duration`, the third value the client offers.

---

## Case 35. An `Error` in a Kafka listener

`ImportCategories` is a `@KafkaListener`. It reads a category path with a recursive method. One record is nested 500,000 levels deep, and the method ends in a `StackOverflowError`.

**What you'd expect.** The error handler of case 30 deals with it: ten attempts, a log line, the next record.

**What happens.** The listener's container stops. The application stays up.

- `ordinaryRecordIsImported`: the test a team would naturally write. It is green.
- `errorInTheListenerStopsItsContainerWhileTheApplicationStaysUp`:
  - one attempt, and an ERROR line: "Stopping container due to an Error". In the runs here a second ERROR line followed, "Error while stopping the container", which the test does not assert. The error handler is never asked.
  - the application context is running, and a database query works.
  - a record sent afterwards is not read in the two seconds the test waits.
  - the group's offset is still at the deep record.
  - outside the log, two things say so: the container's `isRunning()` is false, and a `ConsumerStoppedEvent` with reason `ERROR` was published.
- `startingTheListenerAgainStopsItAgainAtTheSameRecord`: the deep record is still the next one, so the listener stops again. The record behind it is never reached.
- `noKafkaPropertyIsSetInThisApplication`.

**Why.** The Spring for Apache Kafka reference, [DefaultErrorHandler](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html#default-eh), in a box marked IMPORTANT:

> The `DefaultErrorHandler` only processes exceptions that inherit from `RuntimeException`. Exceptions inheriting from `Error` bypass the error handler entirely, causing the consumer to terminate immediately, close the Kafka connection, and skip all retry/recovery mechanisms. This critical distinction means applications may report healthy status despite having terminated consumers that no longer process messages.

No reason is stated there.

**Read.** `case35_stoppedlistener/ImportCategories.java` and `CategoryTree.java`.

**The change.** Nothing tried here keeps the listener running. What makes the stop visible: an `@EventListener` for `ConsumerStoppedEvent`, as the test's own `KafkaEvents` class has.

**Who decided.** A framework default, documented.

**Not tested.** A health endpoint: this project has no Spring Boot Actuator. From the source: Spring Boot 4.2.1 has no health indicator for Kafka (no class with "Health" in its name mentions Kafka). Also not tested: an `OutOfMemoryError`, and a dead-letter topic, which the quote above rules out.

---

## Case 36. A send inside a database transaction that rolls back

`OrderService.placeOrder()` is `@Transactional`. It saves the order, sends a message with `KafkaTemplate`, and charges the payment. The payment is declined.

This case differs from the others in the same way as case 18: **the caller is told.** It gets the exception. What nobody is told is where the message went.

**Without Kafka transactions** (`SendInsideATransactionThatRollsBackTest`, every Kafka setting at its default).

- `whenThePaymentIsDeclinedTheCallerGetsTheExceptionTheOrderIsRolledBackAndTheMessageIsOutAnyway`: no order row, and a message about that order in the topic.

**With Kafka transactions, the fix most people name** (`SendInsideAKafkaTransactionThatRollsBackTest`, with `spring.kafka.producer.transaction-id-prefix` set and nothing else).

- `withKafkaTransactionsOnATransactionalMethodThatDoesNotNameItsManagerThrowsOnEveryCall`: the first effect is loud. Spring Boot now has two transaction managers, and every `@Transactional` method fails with `NoUniqueBeanDefinitionException`. So this case's service says `@Transactional("transactionManager")`.
- `whenThePaymentIsDeclinedAfterAWhileAConsumerWithDefaultSettingsReceivesTheOrderThatWasRolledBack`: the payment takes half a second before it is declined. The caller gets the exception, the order is rolled back, and the Kafka transaction is aborted. A consumer that reads committed records does not see the message. A consumer with default settings receives it.
- `onlyTheTransactionIdPrefixIsSet_andReadUncommittedIsTheDefaultOfTheClientAndOfSpringBoot`.

The half second matters. In one exploratory run without it, the record never left the client, and no consumer saw it. That is a race, so no test asserts it. A test with a payment that fails at once would probably be green.

**Why.** The Spring for Apache Kafka reference, [Transaction Synchronization](https://docs.spring.io/spring-kafka/reference/kafka/transactions.html#transaction-synchronization):

> The interceptor for the `@Transactional` annotation starts the transaction and the `KafkaTemplate` will synchronize a transaction with that transaction manager; each send will participate in that transaction.

The Kafka client's configuration documentation, [`isolation.level`](https://kafka.apache.org/44/configuration/consumer-configs/):

> If set to `read_uncommitted` (the default), consumer.poll() will return all messages, even transactional messages which have been aborted.

Spring Boot repeats that default: from the source, `spring.kafka.consumer.isolation-level` is `READ_UNCOMMITTED` in [`KafkaProperties`](https://github.com/spring-projects/spring-boot/blob/v4.2.1/module/spring-boot-kafka/src/main/java/org/springframework/boot/kafka/autoconfigure/KafkaProperties.java). No reason is stated in either place.

**Read.** `case36_rollback/OrderService.java`, then `PrepareParcels.java` and `PrepareParcelsForCommittedOrders.java`: one property differs.

**The change.** `isolation.level=read_committed` on every consumer of the topic, which usually means in other services.

**Who decided.** Without Kafka transactions, a consequence of your own design. With them, a default of the Kafka client that Spring Boot carries, on the consumer's side.

**Not tested.** A send from an after-commit listener with Kafka transactions on, and a Kafka commit that fails after the database commit. For the second, the reference says the exception "will be thrown to the caller".

---

### Kafka leads that were checked and dropped

Their tests are in `leads_dropped/kafka`.

- **A record that cannot be deserialized.** With a JSON deserializer set up as the Spring Boot reference shows, a record that is not JSON does not stop the listener and is not skipped. The listener fails on the same record again and again without a pause: 71,139 ERROR lines in 3 seconds in one run. Nothing behind the record is read. That is the opposite of quiet (`RecordThatCannotBeDeserializedTest`). With an `ErrorHandlingDeserializer`, which the error message asks for, the record is given up at the first attempt with one ERROR line, as in case 30 (`RecordThatCannotBeDeserializedWithAnErrorHandlingDeserializerTest`).
- **A listener for a topic that does not exist.** The application starts. On the broker as the image comes, the broker creates the misspelled topic, the Kafka client writes a WARN line while it does (one, in the runs here), and the listener waits there (`ListenerForAMisspelledTopicTest`). On a broker with `auto.create.topics.enable=false`, the listener runs without a partition, and the only trace is a WARN line that repeats, five times in the first seconds of one run (`ListenerForAMisspelledTopicWithoutAutoCreationTest`). Dropped because the listener never works at all, so a team finds it at once. `spring.kafka.listener.missing-topics-fatal` is `false` by default and is not tested here.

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

### Surprises in cases 10 to 29

Leads that turned out differently from how they were stated, and things no lead mentioned.

1. **Case 12, Spring does wait for queued `@Async` work at shutdown.** The lead said the queue is dropped. With defaults all 20 queued mails were sent. They are dropped only when the queue outlasts the shutdown phase, 30 seconds by default.
2. **Case 21, Jackson 3 rejects a missing primitive field.** The lead said a missing `boolean` silently becomes `false`. On Spring Boot 4 it is a `400`. It is silent again with `spring.jackson.use-jackson2-defaults=true`, the property meant for applications that come from Spring Boot 3.
3. **Case 19, a list in the request body is validated.** `@Valid @RequestBody List<…>` with an invalid element is a `400` on this version.
4. **Case 16, the documented switch has a loss of its own.** `clearAutomatically = true` keeps the bulk update and silently drops the change made to the entity that was loaded before it.
5. **Case 18, a method-level `@Transactional` drops the class-level rollback rule.** Adding `@Transactional(timeout = 30)` to one method of a class annotated with `rollbackFor = Exception.class` makes that method commit on a checked exception again.
6. **Case 23, a library pressed the switch.** This project's `@Async` and `@Scheduled` methods work only because Spring Modulith's event registry and Moments module switch async and scheduling on.
7. **Case 26, the event registry writes nothing for an event published from a read-only transaction.** A failed listener then leaves no row to retry from.
8. **Case 28, the plain SQL write after commit from case 5 depends on the connection pool.** With `spring.datasource.hikari.auto-commit=false` it is lost like the JPA write.
9. **Case 11, Spring Boot wraps `AsyncConfigurer` beans.** A bean that implements `AsyncConfigurer` cannot be injected by its own class afterwards: the bean under that name is Spring Boot's wrapper. This cost one test run and has nothing to do with quiet failures.
10. **A background job from one test class logs into the next.** Spring's test framework keeps application contexts alive between test classes, so a `@Scheduled` job from one class kept running under the next. The scheduling tests therefore close their context with `@DirtiesContext`.
11. **Case 13, virtual threads do not free jobs with a fixed delay.** Found on 22 December 2026. With `spring.threads.virtual.enabled=true` a hanging `fixedDelay` job still stops every other `fixedDelay` job. A `fixedRate` job keeps running.

### Surprises in cases 30 to 36

Leads that turned out differently from how they were stated, and things no lead mentioned.

1. **Case 30, the ten attempts are over in about five seconds.** Nothing in Spring waits between them. A blocking listener that stops during the ten attempts does get the record again; only the tenth failure moves the offset.
2. **Case 31, a batch is given up in about 10 ms.** The ten attempts for a batch run from memory. One bad record takes the good ones with it, and a dead-letter topic receives all of them.
3. **Case 31, the documented fix can lose records.** `BatchListenerFailedException` thrown from inside one transaction for the batch loses the records before the bad one: their offsets are committed, their rows are rolled back.
4. **Case 32, most failed sends do not come out of `send()`.** A record that is too large for the client and a value that cannot be serialized throw. A refusal by the broker does not.
5. **Case 32, waiting for the future does not help after the commit.** `send(…).join()` in an after-commit listener throws at a point where, as case 14 shows, an exception is only logged.
6. **Case 32, a killed broker makes `send()` wait.** The lead expected the record to sit in the client until `delivery.timeout.ms`. That happens with a frozen broker. With a killed one the client forgets the cluster ("Rebootstrapping"), and the next `send()` waits for `max.block.ms`, 60 seconds by default, on the caller's thread.
7. **Case 32, a send that is logged as failed can arrive.** With a frozen broker the producer reported "Expiring 1 record(s)", and the record was in the topic when the broker woke up. The test first expected the opposite and failed.
8. **Case 32, the setting named in the exception makes a large record quiet.** After `max.request.size` is raised, `send()` no longer throws, and the broker's refusal is only in the future and the log.
9. **Case 32, a wrong topic name is no failure.** The broker of this image creates the topic, and the send succeeds.
10. **Case 33, with a returned future the offset moves after the first failed attempt.** See "Possible bugs".
11. **Case 34, Kafka's own documentation says "silent message loss".** It says so about new partitions and `auto.offset.reset=latest`, the default.
12. **Case 36, Kafka transactions are loud first.** One property gives Spring Boot a second transaction manager, and every `@Transactional` method without a name fails.
13. **Case 36, an aborted record reaches a consumer with default settings,** but only when the record had time to leave the client before the rollback.
14. **A record that cannot be deserialized is not quiet at all.** The lead asked: stop, repeat or skip? It repeats, about 12,000 times a second in one run, with two ERROR lines each time.
15. **The log capture holds the application's start.** `CapturedOutput` in the first test of a class includes what was logged while the application started. One Kafka test relies on that, and two assertions had to be narrowed because of it.

## Possible bugs

Listed separately and not counted as cases.

- **Spring for Apache Kafka: with an asynchronous return type, a failed record's offset is committed before the retries.** `ListenerThatHandsTheWorkOverTest.returningTheFuture_theOffsetIsCommittedAfterTheFirstFailure_soAListenerStoppedDuringTheRetriesLosesTheRecord` shows it on 4.2.1: after the first failed attempt the group's committed offset is past the record, and a listener stopped during the retries does not get it back. From the source: [`MessagingMessageListenerAdapter.asyncFailure()`](https://github.com/spring-projects/spring-kafka/blob/v4.2.1/spring-kafka/src/main/java/org/springframework/kafka/listener/adapter/MessagingMessageListenerAdapter.java) acknowledges the record before it hands it to the retry. The reference calls redelivery "the usual at-least-once contract for async listeners". This is already reported: [spring-kafka#5027](https://github.com/spring-projects/spring-kafka/issues/5027), "Async `@KafkaListener`: a failed record's offset is committed before redelivery or recovery, so a restart in that window skips it", opened on 7 December 2026, open and without a comment on 22 December 2026. If it is fixed, that test will fail, and that is the signal to delete it.

## Limits of these experiments

- One database: PostgreSQL 17. Cases 3 and 4 depend on PostgreSQL enforcing read-only transactions. Another database or driver may behave differently, and that is not tested.
- One transaction manager: `JpaTransactionManager`, as Spring Boot configures it, with HikariCP defaults.
- Self-invocation is only shown in proxy mode. AspectJ mode is not tested.
- "Nothing retries" and "stays in PROCESSING" are observed over a wait of a few seconds, not proved for all time.
- The renames in case 9 are simulated by inserting the row an older version would have stored.
- Cases 10 to 29: timing. Cases 12, 13, 24 and 29 use waits of 300 ms to 2 seconds to line threads up. "Never runs" and "is not logged" are observed over those waits, not proved for all time.
- Cases 10 to 29: quotes. The quoted sentences were copied from the documentation sources and the javadoc at the version tags (Spring Framework v7.1.1, Spring Boot v4.2.1, Spring Data 4.2.1, Spring Modulith 2.2.0, Hibernate ORM 7.4.18). The links point at the published pages. Eight of the quotes were checked against the published pages on 20 December 2026.
- Not built: anything with Spring Security, Spring AMQP, WebFlux or `WebClient`, virtual threads (except the scheduler in case 13), and a second data source.
- Cases 30 to 36: one broker with one partition per topic. Nothing here is tested with several brokers, several partitions, several consumers in a group, or a rebalance.
- Cases 30 to 36: the broker is the `apache/kafka:4.4.0` image as it comes, where the broker creates topics that do not exist. One dropped lead has a broker with that switched off.
- Cases 30 to 36: three waits of the Kafka client are shortened in two test classes of case 32 (`max.block.ms`, `delivery.timeout.ms`, `request.timeout.ms`). The class comments say so. What happens at the real defaults of 60 and 120 seconds is not tested.
- Cases 30 to 36: timing. "Is not tried again", "is never read" and "does not arrive" are observed over waits of one to three seconds, not proved for all time. Case 36 uses a wait of 500 ms to let a record leave the client before a rollback.
- Cases 30 to 36: quotes. The sentences from the Spring for Apache Kafka reference were copied from its documentation sources at the tag v4.2.1. The sentences about Kafka client and broker settings were copied from the configuration descriptions in the Kafka 4.4.0 source, from which the published configuration pages are generated. The links point at the published pages. The eighteen passages that are set as block quotes were checked against the published pages on 22 December 2026 by a fetch tool, and matched: eleven from the Spring for Apache Kafka reference, which showed version 4.2.1, and seven from the Kafka 4.4 configuration pages. The line from the quick tour is there too. The pages were not opened by hand. Two short phrases quoted inside a sentence ("will be thrown to the caller" and "the usual at-least-once contract for async listeners") were not checked.
- Cases 30 to 36: not built. Kafka Streams, Spring Cloud Stream, reactive Kafka, a schema registry, `@RetryableTopic`, Spring Modulith's event externalization to Kafka, and Spring Boot Actuator.
