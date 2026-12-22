# Which cases go into the talk

The project has 29 cases. The talk can show six or seven. This file records the choice, one decision at a time.

A case earns a place when all three are true:

1. It is likely to happen in production.
2. It does real damage.
3. The audience does not already know it.

And it has to fit the title: no exception reaches the caller.

## Decisions

| Case | Decision | Minutes (estimate) | Decided on |
|---|---|---|---|
| 15. Open-in-view writes a change nobody saved | **in** | 6 | 22 December 2026 |
| 8. Spring Modulith: a failing listener | not a candidate | | before the review |
| 9. Renames after events are stored | out | | before the review |

Minutes used by cases: 6 of 45. Opening and closing are not counted yet.

Every other case is not decided yet.

## Notes per decision

### Case 15: in

The three ratings are judgement from the review, not findings.

- **Likely in production: medium.** `spring.jpa.open-in-view` is on by default. The damage also needs request code that changes a loaded entity outside a transaction, and a later read-write transaction in the same request. A test that calls the service directly does not see it (`sameMethodCalledOutsideAWebRequestLeavesTheNameAlone`).
- **Damage: high.** A GET request overwrites the customer's name (`getRequestThatOnlyShowsACardOverwritesTheNameInTheDatabase`).
- **Known to the audience: low** for the write, high for open-in-view itself. The startup warning speaks of queries, not of writes.

Evidence that people hit it, read through the Stack Exchange API on 22 December 2026:

- [CrudRepository.save() appears to cascade](https://stackoverflow.com/questions/60675809): score 1, 1,469 views. A controller loads an entity, calls a setter on it, saves a different entity, and the first one is written too. The accepted answer names dirty checking and open-in-view.
- [When does a object become detached in Spring Data JPA?](https://stackoverflow.com/questions/51156727): score 1, 1,190 views. A service without `@Transactional` finds its loaded entity still managed. The accepted answer names `spring.jpa.open-in-view`.

Both reports have the same shape: a loaded entity is changed, then something else is saved. Neither changed an entity "for display", as the example in this project does.

### Case 8: not a candidate

Keeping a failed event in its table until you retry it is a documented design choice.

### Case 9: out

It is about renaming stored events, not about quiet behaviour.
