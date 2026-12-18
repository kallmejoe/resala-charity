# Bug hunt (branch `experiment/bug-hunt`)

_2026-12-18. Started from `feature/phase2-code` at `34640e9`. Not merged: keep or drop each commit._

Every bug below was first proven with a JUnit test that **fails on the old code** (checked by running the
new tests against `34640e9`). Then I made the smallest fix. Each fix is its own commit, with its test.
Result: **78 tests** (was 53), all green. `check_diagram.py` is OK. No GUI file changed.

## Bugs fixed

| # | What went wrong | Test | Fix | Commit |
|---|---|---|---|---|
| 1 | A donation of `NaN` or `Infinity` EGP was accepted (NaN was saved as 0) | `DonationPatternsTest.notANumberOrInfiniteAmountIsRejectedAndNothingIsSaved` | `DonationCreator.record`: "Amount must be a real number." | `cfc7eac` |
| 2 | 0.004 EGP was accepted, saved as 0 piastres, and paying it later failed with a vague error | `DonationPatternsTest.amountSmallerThanOnePiastreIsRejectedButOnePiastreIsFine` | "Amount must be at least 0.01 EGP." | `28b3525` |
| 3 | `recordDonation(type, null)` crashed with a NullPointerException | `DonationPatternsTest.recordingWithoutDetailsGivesAClearErrorNotANullPointer` | "Donation details are required." | `4e5dc4e` |
| 4 | Marking a PAID donation paid again sent the thank-you twice | `DonationPatternsTest.markingAnAlreadyPaidDonationAgainIsRefusedAndThanksOnlyOnce` | `markPaid` refuses: "This donation is already paid." | `785e11f` |
| 5 | Undo deleted a PAID check / in-kind donation (and the thank-you stayed in the inbox) | `CommandUndoTest.undoRefusesToRemoveADonationThatIsAlreadyPaid` | `deleteDonation` refuses a PAID donation (DESIGN.md decision 4: undo only while unpaid) | `1e2f82d`, tidied in `bb74e6b` |
| 6 | `giveAid(id, " Food ", 1)` got past the 30-day rule (spaces around the item) | `FacadeAccessTest.giveAidBlocksTheSameItemEvenWithSpacesAround` | `canReceive` trims the item | `ea8b428` |
| 7 | `recordDistribution` (and so the Command) skipped the 30-day rule | `BeneficiaryServiceTest.recordDistributionRefusesTheSameItemWithin30Days` | the rule is checked inside `recordDistribution`; the facade's copy of the check is gone | `53e56c1` |
| 8 | The impact summary listed "Food" and "food" as two items | `BeneficiaryServiceTest.impactSummaryGroupsItemsIgnoringCase` | `GROUP BY LOWER(item)` | `02cb462` |
| 9 | Deleting a beneficiary wiped their aid history (CR5) | `BeneficiaryServiceTest.cannotDeleteABeneficiaryWithAidHistory` | refused, like a donor with donations | `5343d04` |
| 10 | `distribute(" Food ", n)` matched nobody | `BeneficiaryServiceTest.distributeIgnoresSpacesAroundTheItem` | trims the item | `8ab059b` |
| 11 | Deleting a volunteer wiped their logged hours (`unassign` already refused this) | `VolunteerServiceTest.aVolunteerWithLoggedHoursCannotBeDeleted` | refused while they have hours | `eca20c9` |
| 12 | A message could be sent to a user who doesn't exist | `FacadeAccessTest.aMessageToAMissingUserIsRefused` | "User #id not found." | `e43451a` |
| 13 | `report("anything")` quietly returned the donation report | `FacadeAccessTest.anUnknownReportTypeIsRefused` | only DONATIONS / VOLUNTEERS / IMPACT | `9a8ae88` |
| 14 | `becomeVolunteer` with no skills list crashed | `FacadeAccessTest.becomeVolunteerWithNoSkillsOrPreferencesGiven` | null means an empty list | `cfda5a2` |
| 15 | "Alice" could register, but logging in as "alice" failed (register ignored case, login didn't) | `AuthServiceTest.loginIgnoresTheCaseOfTheUsername` | login ignores case too | `da7f9d3` |
| 16 | `manageUser` accepted a blank email (and a missing role crashed) | `AdminProxyTest.manageUserNeedsAnEmailAndARole` | "Email is required." / "Role is required." | `e22fc14` |

## Tests added that found no bug

These now protect the current behaviour.

- **30-day boundary:** aid 29 days ago blocks; 30 or more days ago is allowed (`thirtyDayRuleBoundary`).
- **Distribution policies:**
  - a tie gives the extra item to the first person
  - fewer items than people never over-allocates
  - one person gets everything
  - a quantity of 0 is refused
- **A failed undo:** the failed command is dropped from the list and the next undo still works. This is on purpose; otherwise undo would be stuck forever.
- **Access:** a USER can't open someone else's certificate, assignments or yearly statement. All 3 reports work on an empty database. 19 hours gives no certificate; 20 does.

## What users will notice

- New refusals, each with a clear message:
  - deleting a beneficiary who received aid
  - deleting a volunteer with logged hours
  - undoing a check or in-kind donation
- Login now ignores case: "Admin" logs in as `admin`.

## Found but not changed

These change behaviour, so it's your call.

- **No refunds:** a PAID donation can never be cancelled.
- **Event dates:** an event can be opened or started before its date, or after its date has passed.
- **Large card payments:** the provider limit (100,000 EGP) includes the fee, so a 99,000 EGP card payment is declined.
- **Duplicate profiles:** `donors.user_id` / `volunteers.user_id` are not UNIQUE in the schema.
- **Other admins:** an admin can demote or disable another admin. Only removing your *own* admin role is blocked.
- **FIFO leftovers:** the FIFO policy gives at most one item per family member, so leftovers are not handed out (this is in its class comment).
- **Command label:** `RecordDistributionCommand.describe()` shows the item as typed, with any spaces.
