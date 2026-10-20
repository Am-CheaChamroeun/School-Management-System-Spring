Here's the roadmap, same shape as the Timetable one — entities/relations first, then the business rules that make this feature worth building, then the one new infra concept (@Scheduled).

The two entities and their relationship

Unlike Timetable, I'd start this one with its core relation in place — an invoice without a student doesn't mean anything, so there's no "plain CRUD first" phase here the way Timetable had.

Invoice
  ├─ student_id → Student        (many-to-one: a student has many invoices)
  ├─ description                  (e.g. "Term 1 Tuition")
  ├─ amount                       (total owed)
  ├─ due_date
  └─ status                       (UNPAID, PARTIALLY_PAID, PAID, OVERDUE, CANCELLED)

Payment
  ├─ invoice_id → Invoice         (many-to-one: an invoice can have multiple payments)
  ├─ amount
  ├─ paid_date
  └─ method                       (CASH, BANK_TRANSFER, CARD)

Splitting out Payment instead of just a single amountPaid column on Invoice is the deliberate choice here — it lets the status be derived from real payment history (supports partial payments, gives you an audit trail of who paid what when) instead of being a field someone can just set to whatever they want.

The business rules — where this feature earns its keep (mirrors Timetable's four rules)

1. Recording a payment against a CANCELLED invoice is rejected.
2. A payment that would push the total paid past the invoice's amount is rejected (overpayment guard).
3. Recording a payment recomputes the invoice's status automatically: sum(payments) == amount → PAID; 0 < sum < amount → PARTIALLY_PAID; sum == 0 → stays UNPAID.
4. A background job flips any UNPAID/PARTIALLY_PAID invoice past its due_date to OVERDUE — this is the new concept: @Scheduled, a periodic task that runs regardless of whether any request triggered it, unlike everything else in this app so far which only reacts to incoming requests.

Build order

┌─────────────────┬─────────────────────────────────────────────────────────────────────────────────────────────────┐
│      Step       │                                              What                                               │
├─────────────────┼─────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 1. Entities +   │ Invoice, Payment, InvoiceStatus/PaymentMethod enums.                                            │
│ migrations      │                                                                                                 │
├─────────────────┼─────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 2. Invoice CRUD │ Standard DTO/Service/Controller, same shape as every other feature —                            │
│                 │ POST/GET/GET{id}/PUT/DELETE /api/invoices.                                                      │
├─────────────────┼─────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 3. Payment      │ POST /api/invoices/{id}/payments + GET /api/invoices/{id}/payments — nested under invoice,      │
│ recording       │ since a payment only ever makes sense in the context of one. This is where rules 1–3 live.      │
├─────────────────┼─────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 4. Scheduled    │ @EnableScheduling + a @Scheduled method, rule 4.                                                │
│ overdue job     │                                                                                                 │
├─────────────────┼─────────────────────────────────────────────────────────────────────────────────────────────────┤
│ 5. Postman +    │ Postman needs manual entries for the new endpoints (Swagger is automatic, as established).      │
│ Swagger         │                                                                                                 │
├─────────────────┼─────────────────────────────────────────────────────────────────────────────────────────────────┤
│                 │ Given the test-debt lesson from Timetable, I'd write these as we go this time rather than       │
│ 6. Tests        │ deferring — the status-transition logic is exactly the kind of thing worth locking down         │
│                 │ immediately.                                                                                    │
└─────────────────┴─────────────────────────────────────────────────────────────────────────────────────────────────┘

One open question before I start: should deleting/cancelling an invoice that already has payments be blocked (data-integrity guard), or is that out of scope for v1? I'd lean toward blocking it, but wanted to flag it since it wasn't in your original ask.
