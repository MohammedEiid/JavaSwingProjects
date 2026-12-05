# NOTES_FOR_TEAMMATE

## Project
- Repository: https://github.com/MohammedEiid/JavaSwingProjects
- Project folder: `HotelReservationSystem`
- Final branch reviewed: `final-project`
- Final head observed: `6de76b96d0777c4c9d593aaf1a13490b77c3c284`

## Investigated Jira tasks
| Jira | Issue | Branch | Branch head | Source files |
|---|---|---|---|---|
| MKZ-7 | Automatic DB initialization | `feature/MKZ-7-database-initialization` | `9cb1d36bae397d90ea2e9ef369e5fd50bdfe984a` | `HotelReservationSystem.java`, DAO createTable methods |
| MKZ-8 | Stable SQLite path | `feature/MKZ-8-database-path` | `26cc7ce102ef260aca908319c3f14750b1ae3f4d` | `db/DataBase.java` |
| MKZ-6 | Password security | `feature/MKZ-6-password-security` | `9d91785788702b0079353cb84b27581cad1c62b4` | `db/UserDao.java`, `security/PasswordHasher.java`, LoginView, AdminUserView |
| MKZ-10 | Duplicate payment prevention | `MKZ-10-Preventing-duplicate-payments` | `aaa15320b84dda86510190b8a3f17451ca7fe63f` | `db/PaymentDao.java`, `views/users/UserMakePaymentView.java` |

## Findings and required follow-up

### MKZ-7: Database initialization
Baseline `main` had table-creation calls commented out in the application entry point. Improved code calls `initializeDatabase()` before showing LoginView, creates users/rooms/reservations/payments tables, and aborts startup on SQLException. Attach runtime evidence for a fresh empty database and restart with existing data.

### MKZ-8: SQLite path
Baseline used `jdbc:sqlite:hotelreservation.db`, relative to the process working directory. Improved DataBase resolves a normalized absolute path, supports `hotelreservation.db.path`, prepares parent directories, and propagates errors. Test from NetBeans, packaged JAR, and multiple working directories.

### MKZ-6: Password security
The baseline DAO read and wrote plaintext passwords. Final integration uses PBKDF2-HMAC-SHA256, a per-password random salt, versioned verifier storage, and legacy migration after successful login. Profile queries omit credential fields; LoginView uses JPasswordField and clears the char array; AdminUserView no longer displays passwords. Legacy plaintext records remain until successful login. Consider forced reset for inactive legacy users, login throttling, and explicit role enforcement. Do not attribute all PBKDF2 integration solely to the initial feature branch: Jira MKZ-14 records additional integration fixes.

### MKZ-10: Duplicate payment prevention (not fully integrated)
PaymentDao.saveIfNotPaid() checks BOOKED status and absence of a previous payment in an immediate transaction. However, final UserMakePaymentView.makePayment() still calls `paymentDao.save(payment)`, and the public save() method remains unguarded. Required:
1. Call saveIfNotPaid() from the active payment UI.
2. Show success only when it returns true; handle false as refusal/failure.
3. Add a UNIQUE constraint/index on payments.reservationId with a safe migration.
4. Remove/restrict unguarded save() or make every call path enforce the invariant.
5. Test two concurrent payment attempts, already-paid and cancelled reservations.

## Additional Jira status
- MKZ-16 (admin/manager login and authorization) remains To Do.
- MKZ-15 records task ownership and earlier final-branch commits. Current GitHub final-project head observed during review: `6de76b96d0777c4c9d593aaf1a13490b77c3c284`.

## SWE 481 rubric gaps
1. Confirm instructor approval for the Java Swing hotel application as an alternative to the guideline's default Java web portal.
2. Supply at least six v1 vulnerability demonstrations, including required SQL injection and XSS, with attack steps, screenshots, and risk ratings. Do not invent web attack evidence for a Swing-only client.
3. Run SAST on v1 and v2 (SpotBugs + Find Security Bugs or SonarQube); report severity counts and false positives.
4. Address OWASP ZAP and three Burp manual tests. No HTTP web surface was identified in the inspected project; obtain instructor-approved desktop alternative if appropriate.
5. Supply direct evidence for at least eight deployment hardening controls.
6. Add team number, section, member names/IDs, and confirm contribution table.
7. Attach runtime logs/screenshots for DB initialization, path stability, password migration, and payment concurrency.
8. Review the tracked `HotelReservationSystem/hotelreservation.db`; remove it from source control if it contains real/reusable data and replace it with a sanitized fixture.

## Next coding assistant instructions
Work on a new branch from final-project only. Fix payment UI integration and database uniqueness first. Add regression tests for payment state, duplicate attempts, concurrency, and DB errors. Review admin authorization at each privileged action. Test PBKDF2 new accounts, correct/incorrect passwords, legacy migration, malformed hashes, and inactive legacy-account policy. Run `ant clean compile test jar` and report accurately whether test sources exist. Never claim SAST/DAST results without raw reports.
