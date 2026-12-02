## Route

┌──────────────────────┬──────────────────────────────────────────────────────────┬───────────────────────────────┐
│        Thing         │                           URL                            │             Notes             │
├──────────────────────┼──────────────────────────────────────────────────────────┼───────────────────────────────┤
│ Swagger UI           │                                                          │ Click the lock icon to paste  │
│ (interactive,        │ http://localhost:8080/swagger-ui/index.html              │ a JWT after /api/auth/login   │
│ try-it-out)          │                                                          │                               │
├──────────────────────┼──────────────────────────────────────────────────────────┼───────────────────────────────┤
│ Raw OpenAPI spec     │ http://localhost:8080/v3/api-docs                        │                               │
├──────────────────────┼──────────────────────────────────────────────────────────┼───────────────────────────────┤
│ Mailbox (fake SMTP   │                                                          │ Mailpit — grade-posted and    │
│ inbox)               │ http://localhost:8025                                    │ overdue-invoice emails land   │
│                      │                                                          │ here                          │
├──────────────────────┼──────────────────────────────────────────────────────────┼───────────────────────────────┤
│ API base             │ http://localhost:8080                                    │                               │
├──────────────────────┼──────────────────────────────────────────────────────────┼───────────────────────────────┤
│ Postman collection   │ postman/school-management-system.postman_collection.json │ Import into Postman for a     │
│                      │                                                          │ pre-built request set         │
└──────────────────────┴──────────────────────────────────────────────────────────┴───────────────────────────────┘

## All API

The full list of endpoints, with roles and request bodies, is in section 9 of [SUMMARY.md](SUMMARY.md).
It is also live in Swagger UI, and the Postman collection has a ready-made request for each one.
