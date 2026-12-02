#!/usr/bin/env python3
"""Fills a LOCAL, running application with a small fictional school.

Everything goes through the public API, so the same rules apply as for real use.
Needs only Python 3. No password is built in; you choose them:

    ADMIN_EMAIL=...  ADMIN_PASSWORD=...  DEMO_PASSWORD=...  python3 scripts/demo_data.py

ADMIN_* is an existing administrator. DEMO_PASSWORD is given to every demo
account (at least 8 characters). BASE_URL defaults to http://localhost:8080.
Run it once; a second run stops without changing anything.
"""
import datetime as dt
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
DOMAIN = "demo.invalid"  # reserved: mail to it can never be delivered
MARKER = "DEMO-MATH"


def fail(message):
    sys.exit("demo data: " + message)


def env(name):
    value = os.environ.get(name)
    if not value:
        fail(f"set the {name} environment variable (see the top of this file)")
    return value


class Api:
    def __init__(self, token=None):
        self.token = token

    def call(self, method, path, body=None):
        request = urllib.request.Request(BASE + path, method=method)
        request.add_header("Accept", "application/json")
        if self.token:
            request.add_header("Authorization", "Bearer " + self.token)
        data = None
        if body is not None:
            data = json.dumps(body).encode()
            request.add_header("Content-Type", "application/json")
        # A proxy from the environment must not see a local password.
        opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        try:
            with opener.open(request, data, timeout=30) as response:
                text = response.read().decode()
        except urllib.error.HTTPError as error:
            fail(f"{method} {path} returned {error.code}: {error.read().decode()[:500]}")
        except urllib.error.URLError as error:
            fail(f"cannot reach {BASE} ({error.reason}). Is the application running?")
        return json.loads(text) if text else None

    def get(self, path):
        return self.call("GET", path)

    def post(self, path, body=None):
        return self.call("POST", path, body)

    def put(self, path, body=None):
        return self.call("PUT", path, body)

    def patch(self, path, body=None):
        return self.call("PATCH", path, body)


def sign_in(email, password):
    token = Api().post("/api/auth/login", {"email": email, "password": password})["accessToken"]
    return Api(token)


def every(api, path):
    """All rows of a paged list."""
    page = 1
    while True:
        result = api.get(f"{path}?page={page}&size=100")
        yield from result["data"]
        if len(result["data"]) < 100:
            return
        page += 1


def school_days(count, before):
    """The last `count` weekdays before a date, oldest first."""
    days, day = [], before
    while len(days) < count:
        day -= dt.timedelta(days=1)
        if day.weekday() < 5:
            days.append(day)
    return list(reversed(days))


def main():
    if urllib.parse.urlparse(BASE).hostname not in ("localhost", "127.0.0.1", "::1"):
        fail("this script only writes to an application on this computer")
    demo_password = env("DEMO_PASSWORD")
    if len(demo_password) < 8 or len(demo_password.encode()) > 72:
        fail("DEMO_PASSWORD must be 8 to 72 characters")
    admin = sign_in(env("ADMIN_EMAIL"), env("ADMIN_PASSWORD"))

    if any(s["code"] == MARKER for s in every(admin, "/api/subjects")):
        fail("the demo data is already there; nothing was changed")

    today = dt.date.today()
    term = admin.post("/api/terms", {
        "name": f"Demo Term {today.year}",
        "startDate": str(today - dt.timedelta(days=60)),
        "endDate": str(today + dt.timedelta(days=60))})
    current = any(t.get("current") for t in admin.get("/api/terms"))
    if not current:
        admin.patch(f"/api/terms/{term['id']}/activate")

    # Years may not overlap, so an existing one is left alone.
    year_start, year_end = today - dt.timedelta(days=90), today + dt.timedelta(days=270)
    overlapping = any(y["startDate"] <= str(year_end) and y["endDate"] >= str(year_start)
                      for y in admin.get("/api/academic-years"))
    if not overlapping:
        year = admin.post("/api/academic-years", {
            "name": f"Demo Year {today.year}", "startDate": str(year_start), "endDate": str(year_end)})
        admin.put(f"/api/academic-years/{year['id']}/terms/{term['id']}")

    subjects = {code: admin.post("/api/subjects", {"name": name, "code": code, "credits": credits})
                for code, name, credits in ((MARKER, "Demo Mathematics", 4),
                                            ("DEMO-ENG", "Demo English", 3),
                                            ("DEMO-SCI", "Demo Science", 3))}

    teachers = []
    for first, last, codes in (("Sophea", "Demo", (MARKER, "DEMO-SCI")), ("Vannak", "Demo", ("DEMO-ENG",))):
        email = f"{first.lower()}.teacher@{DOMAIN}"
        teacher = admin.post("/api/teachers", {"firstName": first, "lastName": last, "email": email})
        admin.put(f"/api/teachers/{teacher['id']}/subjects", {"subjectIds": [subjects[c]["id"] for c in codes]})
        admin.post("/api/users/teacher-accounts", {"teacherId": teacher["id"], "password": demo_password})
        teachers.append((teacher, email, codes))

    classroom = admin.post("/api/classrooms", {
        "name": "Demo 7A", "gradeLevel": 7, "capacity": 25, "teacherId": teachers[0][0]["id"]})

    slot = 8
    for teacher, _, codes in teachers:
        for code in codes:
            for day in ("MONDAY", "WEDNESDAY", "FRIDAY"):
                admin.post("/api/timetables", {
                    "title": subjects[code]["name"], "dayOfWeek": day,
                    "startTime": f"{slot:02d}:00:00", "endTime": f"{slot:02d}:50:00",
                    "classRoomId": classroom["id"], "subjectId": subjects[code]["id"], "teacherId": teacher["id"]})
            slot += 1

    students = []
    for first in ("Dara", "Sreyneang", "Piseth", "Chanthy", "Rithy", "Bopha"):
        email = f"{first.lower()}.student@{DOMAIN}"
        student = admin.post("/api/students", {
            "firstName": first, "lastName": "Demo", "email": email, "classRoomId": classroom["id"],
            "dateOfBirth": f"{today.year - 13}-03-15",
            "admissionDate": str(today - dt.timedelta(days=60))})
        admin.post("/api/users/student-accounts", {"studentId": student["id"], "password": demo_password})
        students.append((student, email))

    parent_email = f"sokha.parent@{DOMAIN}"
    parent = admin.post("/api/guardians", {"firstName": "Sokha", "lastName": "Demo", "email": parent_email})
    admin.put(f"/api/guardians/{parent['id']}/students", {"studentIds": [students[0][0]["id"], students[1][0]["id"]]})
    admin.post("/api/users/guardian-accounts", {"guardianId": parent["id"], "password": demo_password})

    enrollments = {}
    for code, subject in subjects.items():
        enrollments[code] = [admin.post("/api/enrollments", {
            "studentId": s["id"], "subjectId": subject["id"], "termId": term["id"],
            "enrolledDate": str(today - dt.timedelta(days=55)), "status": "ACTIVE"})["id"]
            for s, _ in students]

    for n, day in enumerate(school_days(5, today)):
        statuses = ["PRESENT"] * len(students)
        statuses[n % len(students)] = "ABSENT"
        statuses[(n + 2) % len(students)] = "LATE"
        admin.post("/api/attendances/bulk", {"attendanceDate": str(day), "entries": [
            {"enrollmentId": e, "status": s} for e, s in zip(enrollments[MARKER], statuses)]})

    exam_day = school_days(10, today)[0]
    for offset, code in enumerate(subjects):
        admin.post("/api/grades/bulk", {"examType": "MIDTERM", "examDate": str(exam_day), "entries": [
            {"enrollmentId": e, "score": 55 + (i * 7 + offset * 5) % 45}
            for i, e in enumerate(enrollments[code])]})

    for i, (student, _) in enumerate(students):
        invoice = admin.post("/api/invoices", {
            "studentId": student["id"], "description": "Demo tuition", "amount": "250.00",
            "dueDate": str(today + dt.timedelta(days=14))})
        if i == 3:
            admin.put(f"/api/invoices/{invoice['id']}/installments", {"installments": [
                {"dueDate": str(today + dt.timedelta(days=14)), "amount": "125.00"},
                {"dueDate": str(today + dt.timedelta(days=44)), "amount": "125.00"}]})
        if i == 4:
            admin.post(f"/api/invoices/{invoice['id']}/adjustments",
                       {"type": "DISCOUNT", "amount": "25.00", "reason": "Demo sibling discount"})
        if i < 3:
            admin.post(f"/api/invoices/{invoice['id']}/payments", {
                "amount": "250.00" if i == 0 else "100.00", "paidDate": str(today),
                "method": "CASH", "reference": f"DEMO-{invoice['id']}"})

    exam_date = today + dt.timedelta(days=28)
    while exam_date.weekday() >= 5:
        exam_date += dt.timedelta(days=1)
    period = admin.post("/api/exam-periods", {
        "termId": term["id"], "examType": "FINAL", "name": "Demo final exams",
        "startDate": str(exam_date), "endDate": str(exam_date + dt.timedelta(days=4))})
    room = admin.post("/api/rooms", {"name": "Demo Exam Hall", "capacity": 30})
    admin.post("/api/exam-sessions", {
        "examPeriodId": period["id"], "subjectId": subjects[MARKER]["id"], "classRoomId": classroom["id"],
        "roomId": room["id"], "invigilatorId": teachers[1][0]["id"], "examDate": str(exam_date),
        "startTime": "13:00:00", "endTime": "14:30:00"})

    teacher_api = sign_in(teachers[0][1], demo_password)
    assignment = teacher_api.post("/api/assignments", {
        "subjectId": subjects[MARKER]["id"], "teacherId": teachers[0][0]["id"],
        "title": "Demo: fractions worksheet", "description": "Answer questions 1 to 10.",
        "dueDate": str(today + dt.timedelta(days=7)), "maxScore": "20"})
    sign_in(students[0][1], demo_password).post(
        f"/api/assignments/{assignment['id']}/submissions", {"content": "My answers: 1) 1/2  2) 3/4"})

    admin.post("/api/announcements", {
        "title": "Welcome to the demo school", "body": "All people and records here are fictional.",
        "audience": "EVERYONE", "pinned": True})
    holiday = today + dt.timedelta(days=21)
    admin.post("/api/holidays", {"name": "Demo school holiday", "startDate": str(holiday), "endDate": str(holiday)})

    print("Demo data created. Sign in with your DEMO_PASSWORD as:")
    print("  teacher ", teachers[0][1])
    print("  student ", students[0][1])
    print("  parent  ", parent_email)
    if current:
        print(f"Another term is already current. To show the demo on dashboards, activate '{term['name']}'.")


if __name__ == "__main__":
    main()
