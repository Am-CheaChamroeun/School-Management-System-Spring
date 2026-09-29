# Don't touch this file just my reference

Good question — they're two completely separate systems that happen to both hold DB credentials in this project, which is why it's confusing.

┌────────────┬────────────────────────────────────────────────────┬──────────────────────────────────────────────┐
│            │                        .env                        │         application-local.properties         │
├────────────┼────────────────────────────────────────────────────┼──────────────────────────────────────────────┤
│ Read by    │ Docker Compose only                                │ Spring Boot (the Java app) only              │
├────────────┼────────────────────────────────────────────────────┼──────────────────────────────────────────────┤
│            │ Configures the Postgres container itself — what    │ Tells your Spring app what                   │
│ Purpose    │ username/password/db name it creates when it       │ URL/username/password to use when connecting │
│            │ starts                                             │                                              │
├────────────┼────────────────────────────────────────────────────┼──────────────────────────────────────────────┤
│ When it    │ Only the first time the container creates the DB   │ Every time ./mvnw spring-boot:run starts     │
│ matters    │ (or on docker compose up)                          │                                              │
└────────────┴────────────────────────────────────────────────────┴──────────────────────────────────────────────┘

They don't talk to each other automatically — nothing links them. That's why, in our setup, you have to manually keep the username/password the same in both files: .env tells Docker "create a Postgres user called postgres with password postgres," and application-local.properties tells Spring Boot "connect using username postgres, password postgres." If those two ever go out of sync (e.g. you change the password in one but not the other), the app will fail to connect even though Postgres is running fine.

Simple way to think about it: .env configures the house (the database container), application-local.properties is the key your app uses to get into that house.
