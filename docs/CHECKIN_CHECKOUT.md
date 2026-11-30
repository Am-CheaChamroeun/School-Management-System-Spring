Good feature choice — this is a nice step up in difficulty because it introduces a genuinely new concept: trusting (or not trusting) something about the network a request came from, not just who's logged in. Let me walk through the restaurant analogy first, then the roadmap.

The analogy

Think of a physical time clock bolted to the wall just inside the office door. You can only punch your card if you're standing in front of that machine — which means you're physically on-site. We're recreating that constraint in software: the "machine" is our API, and "standing in front of it" becomes the request arrived from the office WiFi's IP address.

The central decision (read this before anything else)

There are two ways an app could try to prove "I'm on company WiFi":

1. Server checks the request's source IP against an allowlist (recommended). Every HTTP request carries the sender's IP address — that's not something the client can just lie about in the request body, because it's read off the actual network connection, not submitted data. The office router has a known public IP (or small range); we check incoming IP against that.
2. Client reports its WiFi SSID/network name in the request body. This sounds intuitive but is not real enforcement — anyone using Postman or curl can type any SSID they want. A backend-only API (which is what this repo is) has no way to ask "what WiFi is this device actually connected to" — only a trusted native mobile app with OS-level permissions could attempt that, and that's a different, much bigger project.

I'm designing around option 1. It's the only one our Spring Boot API can actually enforce server-side.

Roadmap (following the project's build order)

Package: new top-level checkin/ (one feature, matches our new convention).

1. Entity — CheckIn

One row = one "session" on-site: who, when they arrived, when they left, and the IPs seen at each end (useful for an audit trail).

CheckIn
- id
- requesterRole (STUDENT / TEACHER)   — same dual-role pattern as LeaveRequest
- student (nullable FK)  /  teacher (nullable FK)
- checkInTime (LocalDateTime)
- checkInIpAddress (String)
- checkOutTime (LocalDateTime, nullable until they check out)
- checkOutIpAddress (String, nullable)

Rule: a person can't have two open sessions (checked in, not yet checked out) at once — that's what stops double check-ins and is the thing a unique-ish lookup (findByRequester...AndCheckOutTimeIsNull) will enforce.

2. Repository

findOpenSessionFor(studentId/teacherId), plus history queries (by date range, paginated) for both "my history" and admin's "everyone's history."

3. Config — the allowlist

A new concept for this project: CIDR notation. An office network isn't one IP, it's a range (e.g. 192.168.1.0/24 means "any IP from .1 to .254 on that subnet"). We'll add a config value like:

app.checkin.allowed-networks=203.0.113.5/32,192.168.1.0/24

...and a small IpAllowlist utility class that parses those CIDR strings and answers "is this IP inside any of these ranges?" — this is the one genuinely new algorithm in the whole feature, and a good thing to study since Java has no built-in CIDR matcher.

4. DTOs

Barely any — check-in/check-out need no request body (everything — who, when, from where — is derived server-side from the logged-in user, the clock, and the request's IP, same spirit as NotificationController.markAsRead). Just a CheckInResponse for what comes back.

5. Service — the real logic

- checkIn(ipAddress):
  a. Resolve requester (student or teacher) via CurrentUserProvider — same isStudent()/isTeacher() branch as LeaveRequestServiceImpl.
  b. Validate ipAddress is in the allowlist → else NotOnCompanyNetworkException (403).
  c. Validate no existing open session → else AlreadyCheckedInException (409).
  d. Save checkInTime = now, checkInIpAddress = ipAddress.
- checkOut(ipAddress):
  a. Same network check (checking out off-site shouldn't count either, by the same logic).
  b. Find the open session → else NoOpenCheckInException (404/409).
  c. Set checkOutTime = now, checkOutIpAddress = ipAddress.
- getMine / getAll (admin) — paginated history.

6. Controller

POST api/check-ins/check-in
POST api/check-ins/check-out
GET  api/check-ins/me
GET  api/check-ins          (admin)
The controller's one extra job: read the caller's real IP off the incoming HttpServletRequest and pass it into the service as a plain String — keeping the service a plain, framework-agnostic, easily-testable method (it just takes a String ipAddress, doesn't know anything about servlets).

7. Exceptions → GlobalExceptionHandler

NotOnCompanyNetworkException (403 Forbidden), AlreadyCheckedInException (409), NoOpenCheckInException (404/409).

8. Tests

- Unit test the IpAllowlist CIDR matcher in isolation (easy to get subtly wrong — good to pin down with examples).
- Service tests mocking the allowlist + repository, same Mockito style as LeaveRequestServiceImplTest.

Things I need you to decide before I start building

1. Where does the allowlist live? Simplest: a config value in application.properties/.env (one or a few office IPs/ranges, admin edits the config file to change it). More flexible but more work: a DB-backed table an admin manages through the API. For a learning project I'd start with config — want that, or the DB-managed version?
2. Can someone check in/out more than once a day (e.g., left for lunch, came back)? My design above allows that naturally (you just need to be checked-out before checking in again) — confirming that's the behavior you want.
3. Are you behind a reverse proxy/load balancer in how you'll deploy this eventually? It changes how we read the "real" client IP (X-Forwarded-For vs. the raw socket address) — fine to punt on this now and revisit later, just flagging it exists.
