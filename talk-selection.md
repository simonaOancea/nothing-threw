# Which cases go into the talk

The project has 36 cases. Cases 30 to 36 are about Kafka. They were built on the `kafka-cases` branch, which was merged into `main` on 22 December 2026. The talk can show six or seven. This file records the choice, one decision at a time.

A case earns a place by these tests, in this order:

1. Most teams have this in their code today. This test counts most.
2. It does real damage.
3. The audience does not already know it. This test only decides between two cases that are equally common.

And it has to fit the title: no exception reaches the caller.

The order changed on 22 December 2026. Before that the three tests counted the same, and the first one read "it is likely to happen in production". Every decision before case 30 was made under the old rule.

## The list

The cases are in the order of the review, strongest first. "In", "maybe", "out" and "not a candidate" are decisions. Everything else is still open.

| Case | Status | Minutes (estimate) | Decided on | Topic |
|---|---|---|---|---|
| 15. Open-in-view writes a change nobody saved | **in** | 5 | 22 December 2026 | Database |
| 24. Two requests, two fields, one update lost | **in** | 5 | 22 December 2026 | Database |
| 3. A read-only caller calls a method that writes | **in** | 4 | 22 December 2026 | Database |
| 19. Constraints on a service method | **maybe** | 4 | 22 December 2026 | Validation |
| 13. One stuck scheduled job stops the others | **in** | 4 | 22 December 2026 | Scheduling |
| 11. A failure in an `@Async` method | **in**, with both halves | 4 | 26 December 2026 | Async |
| 14. A failing after-commit listener | **out** | | 26 December 2026 | Events |
| 17. `save()` with an id the application assigned | **out** | | 22 December 2026 | Database |
| 22b. The cache keeps what the database rolled back | **out** | | 22 December 2026 | Caching |
| 10. A RestClient chain that stops at `retrieve()` | **maybe** | 1 | 22 December 2026 | HTTP client |
| 2. The joining method's settings are ignored | **maybe**, as extra minutes inside case 3 | 1 | 22 December 2026 | Database |
| 7a. A rollback test hides the read-only bug | **maybe**, as the reveal after case 3 | 2 | 22 December 2026 | Testing |
| 6. No transaction, no listener | **maybe** | 2 | 26 December 2026 | Events |
| 30. A Kafka record that keeps failing | **in** | 3 | 22 December 2026 | Kafka |
| 32. A failed send | **in**, as two minutes right after case 30 | 2 | 26 December 2026 | Kafka |
| 34. A consumer group without stored offsets | **maybe** | 2 | 26 December 2026 | Kafka |
| 31. One bad record in a batch | **out** | | 26 December 2026 | Kafka |
| 33. A Kafka listener that hands the work to another thread | **out** | | 26 December 2026 | Kafka |
| 35. An `Error` in a Kafka listener | **out** | | 26 December 2026 | Kafka |
| 36. A send inside a database transaction that rolls back | **out** | | 26 December 2026 | Kafka |
| 5, 4, 29a, 16, 26, 25, 22a, 23, 12, 20, 21, 27, 28, 1, 18, 29b | set aside in the first pass, not confirmed | | | mixed |
| 8. Spring Modulith: a failing listener | not a candidate | | before the review | Events (Spring Modulith) |
| 9. Renames after events are stored | out | | before the review | Events (Spring Modulith) |

Minutes used by the cases marked "in": 27 of 45. The cases marked "maybe" would add 12. Opening and closing are not counted yet.

Every estimate was lowered by one minute on 22 December 2026, because earlier estimates of stage time ran at least a minute too long for each part. The figures stay rough until there is spoken text to time.

The cases marked "in", by topic: Database 14 minutes (cases 15, 24 and 3), Scheduling 4 (case 13), Async 4 (case 11), Kafka 5 (cases 30 and 32).

## Notes per decision

The ratings in these notes are judgement from the review, not findings.

### Case 15: in

- **Likely in production: medium.** `spring.jpa.open-in-view` is on by default. The damage also needs request code that changes a loaded entity outside a transaction, and a later read-write transaction in the same request. A test that calls the service directly does not see it (`sameMethodCalledOutsideAWebRequestLeavesTheNameAlone`).
- **Damage: high.** A GET request overwrites the customer's name (`getRequestThatOnlyShowsACardOverwritesTheNameInTheDatabase`).
- **Known to the audience: low** for the write, high for open-in-view itself. The startup warning speaks of queries, not of writes.

Evidence that people hit it, read through the Stack Exchange API on 22 December 2026:

- [CrudRepository.save() appears to cascade](https://stackoverflow.com/questions/60675809): score 1, 1,469 views. A controller loads an entity, calls a setter on it, saves a different entity, and the first one is written too. The accepted answer names dirty checking and open-in-view.
- [When does a object become detached in Spring Data JPA?](https://stackoverflow.com/questions/51156727): score 1, 1,190 views. A service without `@Transactional` finds its loaded entity still managed. The accepted answer names `spring.jpa.open-in-view`.

Both reports have the same shape: a loaded entity is changed, then something else is saved. Neither changed an entity "for display", as the example in this project does.

### Case 24: in

- **Likely in production: high.** It needs an entity without `@Version` and two transactions that overlap on one row. A test that runs one request after the other cannot see it.
- **Damage: high.** The new phone number is replaced by the old one, and both callers are told it worked (`changeToTheEmailSilentlyUndoesTheOtherRequestsChangeToThePhone`).
- **Known to the audience: medium.** The plain lost update and `@Version` are well known. That two requests changing different fields still collide is less known.

Evidence, read through the Stack Exchange API on 22 December 2026. Titles and counts only, the questions were not read:

- [Default @Transactional in spring and the default lost update](https://stackoverflow.com/questions/49365965): score 8, 5,050 views.
- [The Lost Update - Java, Spring and JPA](https://stackoverflow.com/questions/46180196): score 4, 1,739 views.
- For the two-field form: no question found, searching by title only.

Not tested: the UPDATE statement itself (the tests read the row), `@DynamicUpdate` when both requests change the same field, and an overlap that the test does not force.

### Case 3: in

- **Likely in production: medium.** It needs a read-only method that calls, through another bean, a method that changes an entity: a visit counter, a "last seen". A test of the writing method alone is green (`calleeOnItsOwnWritesTheVisit`), and the response carries the new value.
- **Damage: high.** The visit is never counted, and the response says it was (`readOnlyCallerSilentlyDropsCalleeWrite`).
- **Known to the audience: medium.** That an inner `@Transactional` joins the outer transaction is well known. That the write is then lost without an error is less known, and so is the switch that makes it loud, `setValidateExistingTransaction(true)` (`validationMakesTheWritingCalleeThrowInsideAReadOnlyCaller`).

Evidence: no conference talk found that shows this case, and no Stack Overflow question found for this form, searching by title only on 22 December 2026. Neither proves that the audience does not know it.

Still open, as separate decisions: case 4 as its explanation, case 2 as one slide, and case 7a as the reveal.

### Case 19: maybe

- **Likely in production: medium.** It needs `@Valid` on a service method whose class has no `@Validated`, and a caller that does not come through the controller: an import, a message listener, a scheduled job. Tests on the endpoint stay green (`controllerRejectsTheInvalidSignupWith400`).
- **Damage: high.** A check is never applied, and an invalid signup is stored (`sameInvalidSignupThroughTheImportIsSavedBecauseNothingChecksTheServiceMethod`).
- **Known to the audience: medium.** That method validation needs `@Validated` on the class is fairly well known. That a controller checks the same annotation without `@Validated` is less known (`controllerRejectsAnInvalidRequestParameterWith400`).

Why it is a maybe: it is the weakest of the first four on the third test. It competes for the remaining minutes with cases 13, 11, 14 and 17, which were not looked at yet. It would be the first chosen case outside the database.

### Case 13: in

- **Likely in production: high.** It needs two scheduled jobs, the default scheduler, and one remote call without a timeout that stops answering. No ordinary test catches it.
- **Damage: high.** Every scheduled job stops for as long as one hangs, and nothing is logged (`whileOneJobHangsNoOtherScheduledJobRunsAndNothingIsLogged`).
- **Known to the audience: medium, close to high,** for the single scheduler thread. **Low** for the half found during the review: with `spring.threads.virtual.enabled=true`, jobs with a fixed delay still share one thread (`withVirtualThreadsAHangingFixedDelayJobStillStopsTheOtherFixedDelayJob`), while a fixed-rate job keeps running (`withVirtualThreadsAFixedRateJobKeepsRunningWhileTheFixedDelayJobHangs`).

Evidence that teams keep the default, from GitHub's code search on 22 December 2026. The counts are rough: public code only, files and not projects, and the same setting written as nested YAML is not counted.

- `@EnableScheduling` in Java files: 151,296.
- Files that change the scheduler's thread count: 9,776 (`ThreadPoolTaskScheduler` with `setPoolSize`), 4,304 (`implements SchedulingConfigurer`), 4,072 (`spring.task.scheduling.pool.size`).
- `spring.threads.virtual.enabled`: 13,376 files.

Evidence that the single thread is known: [Does spring @Scheduled annotated methods runs on different threads?](https://stackoverflow.com/questions/21993464), score 117, 125,846 views, as read on 20 December 2026.

Not tested: a job with a cron trigger under virtual threads, a real network call without a timeout, and a hang longer than two seconds.

### Case 11: in, with both halves

First rated on 22 December 2026 under the old rule, as a maybe. Decided again on 26 December 2026 under the new rule: in, with both halves, about 4 minutes.

- **Most teams have it: high, among teams that use `@Async`.** About 91% of 121,344 files with `@Async` have no `AsyncUncaughtExceptionHandler`, as counted below. The bad day for the `void` half is any day the mail server is down. The `Future` half also needs a method that returns a `Future` and a caller that ignores it.
- **Damage: high.** A message never goes out (`failureInAnAsyncVoidMethodNeverReachesTheCallerAndIsOnlyLogged`). With a `Future` nobody reads, there is not even a log line (`failureInAnAsyncMethodThatReturnsAFutureIsNotEvenLoggedWhenNobodyReadsTheFuture`).
- **Known to the audience: high** for the `void` half, **medium** for the `Future` half. That an unread `Future` hides its exception is general Java knowledge.

Why it was a maybe: the audience knows the `void` half.

Why it is in now: under the new rule, "the audience knows it" no longer keeps a common case out. The `void` half is the one most teams have. The `Future` half is the part that may be new: changing `void` to a `Future` removes the only log line, and an `AsyncUncaughtExceptionHandler` of your own is never called for it (`ownHandlerIsNeverToldAboutTheFailureInTheMethodThatReturnsAFuture`).

Where it would go in the sequence. This is Claude's suggestion: next to case 13, because both are about work that runs away from the caller.

Where it is weak:

- The README calls it "a consequence of your own design": the work was moved to another thread. Only where the failure then goes is a framework default.
- The `void` half leaves one ERROR line, so an alert on the log can catch it. The `Future` half leaves nothing.

Not tested: a retry, and what a handler of your own should do with the failure.

### Case 14: out

First rated on 22 December 2026 under the old rule, as a maybe that leaned towards out. Decided on 26 December 2026 under the new rule: out.

- **Most teams have it: medium.** Only teams that use after-commit listeners have it, on the first day the other system is down. `@TransactionalEventListener` is in 33,152 public Java files on GitHub, against 119,808 with `@Async`. Counted with GitHub's code search on 26 December 2026. The counts are rough: files and not projects.
- **Damage: high.** An order is committed with no stock reserved, and the only trace is one log line (`failingAfterCommitListenerNeverReachesTheCallerAndIsOnlyLogged`).
- **Known to the audience: medium, close to high.** Whoever chooses "after commit" knows the order cannot be rolled back. That the caller does not even get the exception is less known. Oliver Drotbohm showed this on a stage at SpringOne 2020.

Why it is out:

- The new rule does not help it. The first test counts most, and there it is weaker than the six cases that are in.
- Its story is told by case 11, which is in: the caller has left, and the failure is only a log line. Case 11 reaches more teams.
- Nothing on the listener makes it loud, so it has no simple change to show.
- It sits close to case 8, which is not a candidate.

Its mechanism is still named in the note of case 32, as the reason why waiting for the future after the commit does not help.

### Case 17: out

It fails the first test. The change is lost every time, not only on a bad day, so anyone who looks at the row finds it before release (`changeMadeAfterSaveIsLostWhenTheIdWasAssignedByTheApplication`). The damage is real and the explanation is new to many, but that does not make up for it.

### Case 22b: out

It is unlikely: it needs Spring's cache annotations, a `@CachePut` inside a larger transaction, and a failure after the put. It also fits the title only partly, because the caller of the failed sale does get the exception (`cacheKeepsThePriceThatTheDatabaseRolledBack`). Only the later readers get the wrong price without a word.

### Case 10: maybe

- **Likely in production: low.** The request is never sent, from the first day, so anyone who looks at the partner's side once finds it. It survives only where nobody watches the other side (`chainThatStopsAtRetrieveNeverSendsTheRequest`).
- **Damage: high.** A message never goes out, and no error can ever show it (`chainThatStopsAtRetrieveDoesNotNoticeAPartnerThatAnswers500`).
- **Known to the audience: low.** `RestClient` has been out since Spring Framework 6.1.0, released on 16 November 2023, so the client itself is known. That the chain sends nothing without a terminal operation is probably not.

Why it is a maybe: it fails the first test, but it takes about a minute and is the shortest way to show what the title means. It could sit inside the opening and cost no case minutes.

Not tested: whether an IDE or a build warns about the ignored result of `retrieve()`.

### Case 2: maybe, as extra minutes inside case 3

It is the rule behind case 3, shown for the other settings: a method that joins its caller's transaction loses its own isolation level, timeout and read-only flag (`JoinedSettingsTest`).

- **Likely in production: medium at most.** An explicit isolation level or timeout is assumed to be rare.
- **Damage: medium.** A protection is never applied. The tests show which setting is in force, not a wrong row.
- **Known to the audience: low.** No conference talk found that shows it, or the switch.

What it would add to case 3: `setValidateExistingTransaction(true)` catches only two of the four mismatches. A dropped timeout stays silent even with the switch on (`JoinedSettingsWithValidationTest`). The table of four rows is one slide.

### Case 7a: maybe, as the reveal after case 3

A test marked `@Transactional` opens its own read-write transaction, so the service joins it and its `readOnly = true` is ignored. Inside the test the bug of case 3 does not exist.

- **Likely in production: high.** Most Spring test suites are assumed to have `@Transactional` tests that roll back.
- **Damage: none of its own.** It hides the damage of case 3 from the test that should have noticed.
- **Known to the audience: medium.** That rollback tests hide what happens at commit is known, and Philip Riecks gave a talk with this trap in 2026. That a flush and a commit do not help here is less known.

Tested for case 3's own code on 22 December 2026 (`RollbackTestHidesTheReadOnlyCallerBugTest`): the natural test is green, it stays green with an explicit flush, it stays green when the test transaction is committed, and only without the test transaction does it fail.

It fits the title only as part of case 3, not alone. It answers the objection "my tests would catch that".

### Case 6: maybe

- **Likely in production: medium.** The usual route is assumed to be a second publisher: the listener was written when every publisher had a transaction, and later an importer or a job publishes the same event without one.
- **Damage: high.** A confirmation never goes out, and at the default log level there is no trace at all (`eventPublishedWithoutATransactionNeverReachesTheListener`, `atTheDefaultLogLevelTheDiscardLeavesNoTraceInTheLog`).
- **Known to the audience: high,** by Simona's own judgement before the review. Nothing found overturns it or confirms it. The javadoc says it in one sentence.

Looked at again on 26 December 2026 under the new rule: it stays a maybe.

- **Most teams have it: medium to low.** It needs an after-commit listener and a publisher without a transaction. `@TransactionalEventListener` is in 33,152 public Java files on GitHub, and `fallbackExecution` in 5,200. So about 84% of those files keep the default. Counted with GitHub's code search on 26 December 2026. The counts are rough: files and not projects, and the word can stand in a file for another reason.
- **What speaks for it:** there is not even a log line, one attribute changes it (`fallbackExecutionRunsTheListenerWithoutATransaction`), and it takes about 2 minutes.
- **Why it is not in:** it is not common enough to go in ahead of case 19 or the short form of case 32.

Case 14, the other listener case, is out since the same day.

### Case 8: not a candidate

Keeping a failed event in its table until you retry it is a documented design choice.

### Case 9: out

It is about renaming stored events, not about quiet behaviour.

### The rule: "most teams have this in their code" now counts most

Decided on 22 December 2026, after the Kafka investigation. The reason: a talk of rare cases that nobody has heard of is worth less than a talk of common ones, even when part of the room already knows them.

What it changes:

- A case is rated first by one question: do you have this unless you did something about it?
- "The audience does not already know it" no longer keeps a common case out.
- Cases 11, 14 and 6 became "maybe" mainly because the audience knows them. They were rated under the old rule. All three were looked at again on 26 December 2026: case 11 is in, case 14 is out, and case 6 stays a maybe.

Shares of public files on GitHub that keep the default, counted on 22 December 2026. They are rough: files and not projects, and one configuration file serves many classes, so the shares are too high. They separate common from rare, no more.

- An entity without `@Version` (case 24): 97% of 5,980,160 files with `@Entity`.
- `@Async` without an `AsyncUncaughtExceptionHandler` (case 11): 91% of 121,344.
- A Kafka listener without an error handler (case 30): about 90% of 101,376.
- `kafkaTemplate.send(` without `whenComplete` in the same file (case 32): about 89% of 74,880. Reading the future with `.get()` could not be counted.
- One scheduler thread (case 13): 88% of 151,296 files with `@EnableScheduling`.
- Open-in-view left on (case 15): about 84%, from 192,256 files that switch it off against 1,196,032 that name `spring-boot-starter-data-jpa`.
- A batch listener at all (case 31): about 3% of the files with `@KafkaListener`.

### Case 30: in

The first case decided under the new rule. It was built on the `kafka-cases` branch, which was merged into `main` on 22 December 2026.

- **Most teams have it: high, among teams that use Kafka.** You have it unless you defined an error handler. How many Spring teams use Kafka at all is not counted.
- **Damage: high.** After ten attempts the record is logged, the consumer group's offset moves past it, and the work for it never happens (`afterTenFailedAttemptsTheRecordIsLoggedAndTheGroupsOffsetMovesPastIt`). A restart does not bring it back (`whenTheWarehouseIsBackNobodyTriesTheSkippedRecordAgain_notEvenAfterTheListenerRestarts`).
- **Known to the audience: medium, close to high.** The reference says it in one sentence. Less known: the ten attempts are over in about 4.6 seconds, so an outage longer than that loses every record that arrives during it.

Evidence that people hit it, read through the Stack Exchange API on 22 December 2026:

- [My Kafka consumer retry for 10 times abnormally](https://stackoverflow.com/questions/76127013): score 4, 9,371 views. The asker sent one record and the listener received it ten times.
- [Dead letter queue (DLQ) for Kafka with spring-kafka](https://stackoverflow.com/questions/49507709): score 24, 46,453 views.

The one change that keeps the record: a dead-letter topic, which is one bean (`RecordThatKeepsFailingWithADeadLetterTopicTest`). It does not make the failure loud.

Not tested: a pause between the attempts, `@RetryableTopic`, and what happens when the send to the dead-letter topic fails. Case 31 (one bad record in a batch) could have been an extra minute inside this case. It is out since 26 December 2026.

### Case 32: in, as two minutes right after case 30

Decided on 26 December 2026, under the new rule. It was first marked as a maybe. Later on the same day Simona wanted more on Kafka in the talk, and it went in, in its short form.

- **Most teams have it: high for the plain shape, among teams that send to Kafka.** The shape is a `kafkaTemplate.send(…)` whose future nobody reads: about 89% of 74,880 files, as counted above. Not counted: how many teams send from an after-commit listener, which the main form of the case needs. The README calls that part "a consequence of your own design".
- **Damage: high.** The work is done and the message about it never goes out. In the main form the order is committed and the caller gets a normal return (`whenTheBrokerRefusesTheRecordTheCallerSeesNothingAndTheFailureIsOnlyLogged`). Inside a Kafka listener the consumed record counts as done, with no retry and nothing in the dead-letter topic (`whenTheSendFailsTheConsumedRecordIsCommittedAndNeitherRetriesNorTheDeadLetterTopicSeeIt`).
- **Known to the audience: medium** for "send returns a future". That waiting for the future after the commit does not help, and that a dead-letter topic never sees a failed send, are probably less known. That is a guess.

Where it goes in the sequence. This is Claude's suggestion, noted because Simona asked for it:

1. Case 30 as decided: the record that keeps failing, and the dead-letter topic as the change.
2. Directly after it, case 32 in its short form, about 2 minutes. A listener reads a record and passes it on with `kafkaTemplate.send(…)`. The send fails, the listener returns normally, and the dead-letter topic that was just added never sees the record.
3. The change is one call: `.join()` on the send. Then the failed send is a failed record, and the retries and the dead-letter topic of case 30 take over (`whenTheListenerWaitsForTheSendTheFailedRecordGoesThroughTheRetriesAndEndsInTheDeadLetterTopic`).

The Kafka part of the talk is then about 5 minutes.

Where it is weak:

- In the short form the tests make the send fail in one way only: the broker refuses a record that is too large for the topic. A broker outage in that form is not tested.
- It speaks only to the teams that use Kafka. That was the reason it was first a maybe: cases 11 and 19 reach more of the room. Case 11 went in on the same day, and case 19 is still a maybe.

Why not as a case of its own, which would take about 4 minutes:

- The main form needs the after-commit listener, and its mechanism after the commit is case 14.
- It has no one-line change. `send(…).join()` in the after-commit listener does not help (`waitingForTheFutureInAnAfterCommitListenerStillTellsTheCallerNothing`). Waiting before the commit does (`waitingForTheFutureBeforeTheCommitReachesTheCallerAndRollsTheOrderBack`). An outbox is not built in this project.

An alarm on the log: every tested form writes one ERROR line, so an alert can tell a team that a message was lost. Three limits:

- It tells them after the loss, and it does not send the message again.
- There are two different lines: one from `LoggingProducerListener`, and "TransactionSynchronization.afterCompletion threw exception".
- A frozen broker gives a false alarm: the send is logged as failed, and the record arrives anyway (`whenTheBrokerIsFrozenTheCallerSeesNothing_theSendIsLoggedAsFailed_andTheRecordArrivesAnyway`).

The alarm itself is not tested. Case 30 is logged at ERROR in the same way.

Evidence that people hit it, taken from the Kafka investigation report of 22 December 2026 and not read again:

- [Kafka producer TimeoutException: Expiring 1 record(s)](https://stackoverflow.com/questions/46649748): score 36, 97,264 views. This is the log line of the frozen-broker test.
- [KafkaTemplate send method safe to use without manual (blocking) check of returned future](https://stackoverflow.com/questions/59632296): score 3, 3,901 views.

Not tested: the Kafka client's waits at their defaults (the tests shorten 60 and 120 seconds to 2 and 3), a broker outage in the Kafka-listener form, and a send that fails later when the send is inside the transaction.

### Case 34: maybe

Decided on 26 December 2026, under the new rule. About 2 minutes. It is the next Kafka case after cases 30 and 32, if the talk gets more on Kafka.

- **Most teams have it: medium.** A consumer group without stored offsets starts at the end of the topic. That is the Kafka client's default, `latest`, and Spring Boot sets nothing here. Every team with a listener has it unless it sets `spring.kafka.consumer.auto-offset-reset`. Many do: `auto-offset-reset` is in 61,632 public files on GitHub and `AUTO_OFFSET_RESET_CONFIG` in 32,768 Java files, against 99,328 Java files with `@KafkaListener`. Counted with GitHub's code search on 26 December 2026. The counts are rough: files and not projects, and a file that names the setting can set either value. How many teams keep the default cannot be said from them.
- **Damage: medium to high.** Records that were in the topic before the group first started are never read (`recordsThatWereInTheTopicBeforeTheGroupFirstStartedAreNeverRead`). The same happens when the group's stored offsets are gone (`whenTheGroupsStoredOffsetsAreGoneTheListenerStartsAtTheEndAgainAndSkipsWhatArrivedMeanwhile`).
- **Known to the audience: probably high.** That is a guess. Spring for Apache Kafka's own quick tour sets `earliest`.

What speaks for it:

- It is a pure default, and one property changes it.
- Neither value of the property is safe. With `earliest`, a group whose offsets are gone gets every record in the topic again (`withEarliestAGroupWhoseOffsetsAreGoneGetsEveryRecordInTheTopicAgain`). So it shows a default that has to be chosen on purpose.

Where it is weak:

- It is a default of the Kafka client that Spring Boot carries, not a default of Spring.
- It is probably the best known of the Kafka cases.

Where it would go in the sequence. This is Claude's suggestion: after case 32, as the last Kafka case. The Kafka part of the talk would then be about 7 minutes.

Not tested: the real expiry of a group's offsets after seven days (the test deletes the group), a topic that gets more partitions, and `by_duration`, the third value the client offers.

### Cases 31, 33, 35 and 36: out

Decided on 26 December 2026, under the new rule.

- **Case 31, one bad record in a batch.** The damage is high: one bad line makes the listener give up the four good lines too (`oneBadLineMakesTheListenerDiscardTheWholeBatchAfterTenAttempts`). But it needs a batch listener, and about 3% of the files with `@KafkaListener` have one. `BatchListenerFailedException`, the fix, is in 294 Java files, counted on 26 December 2026. In the Kafka investigation it ranked second for the stage, under the old rule, because the audience probably does not know it. Under the new rule a shape that few teams have does not earn minutes.
- **Case 33, a listener that hands the work to another thread.** It is case 11 with a Kafka listener in front: the work fails on the other thread after the record counts as consumed (`failureOnTheOtherThreadComesAfterTheRecordCountsAsConsumed_oneAttemptAndOneLogLine`). Case 11 is in and tells it. The README calls it "a consequence of your own design". `@KafkaListener` and `@Async` are in the same file in 356 Java files, counted on 26 December 2026. That count is too low, because the `@Async` method is usually in another class.
- **Case 35, an `Error` in a listener.** Every team with a listener has the default, but an `Error` is a rare day. When it happens the damage is high: the listener's container stops and the application stays up (`errorInTheListenerStopsItsContainerWhileTheApplicationStaysUp`). Nothing tried in the project keeps the listener running.
- **Case 36, a send inside a database transaction that rolls back.** It fails the title: the caller gets the exception (`whenThePaymentIsDeclinedTheCallerGetsTheExceptionTheOrderIsRolledBackAndTheMessageIsOutAnyway`). It is out for the same reason as a case where the caller is told.
