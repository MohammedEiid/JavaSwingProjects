# EVIDENCE_INDEX

## Code comparisons embedded in the PDF
| Evidence | Before | After | Annotation |
|---|---|---|---|
| Database initialization | HotelReservationSystem.java on main | feature/MKZ-7 and final-project | Red / Green |
| SQLite path | DataBase.java on main | feature/MKZ-8 and final-project | Red / Green |
| Password security | UserDao.java on main | final integration: UserDao, PasswordHasher, LoginView, AdminUserView | Red / Green |
| Duplicate payment | PaymentDao.java on main | MKZ-10 feature branch | Red / Green |

## Evidence package
- screenshots/Before: original code screenshots with red outlines.
- screenshots/After: corrected code screenshots with green outlines.
- supplementary/: additional screenshots supplied for MKZ-4, MKZ-6, MKZ-7, MKZ-8.
- architecture_trust_boundaries.png: observed desktop architecture.
- abuse_cases.png: four abuse cases and matching security use cases.
- NOTES_FOR_TEAMMATE.md: technical findings and next steps.
- SWE481_Team_Report.pdf: report based on the instructor guideline, GitHub, and Jira.

## Critical limitation
The final UserMakePaymentView.makePayment() calls paymentDao.save(payment), not paymentDao.saveIfNotPaid(payment). The after screenshot shows the guarded DAO method, not its use by the active payment UI. The report discloses this integration gap.
