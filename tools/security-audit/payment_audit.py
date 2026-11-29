"""Kiem tra logic Premium tren Backend that (Render): user Free bi chan o 14 endpoint Premium (Exam + AI) va vong doi
goi mock-purchase (30/365 ngay, gia han noi tiep, vinh vien, 409). Kiem tra het han (job) lam tay, xem INFRA.md muc 47.
Dung lai ham cua backend_audit.py (Ngay 1-2) nen phai chay trong thu muc tools/security-audit.
Gia tri nhay cam lay tu bien moi truong BASE_URL, API_KEY, APP_SIGNATURE, khong ghi trong file.
Moi lan chay tao 3 user thu secaudit.<thoi gian>.<so>@example.com (2 user mua goi MOCK) va de lai trong Neon.
Khong goi LLM: user Free bi chan truoc khi toi AI Service; user Premium chi gui 1 request bi Sanitizer chan (400).
"""
import sys
import uuid
from datetime import datetime, timedelta

import backend_audit as audit

FAKE_ID = "00000000-0000-0000-0000-000000000001"
MONTH = timedelta(days=30)
YEAR = timedelta(days=365)
# Backend tra Instant day du (co the toi nano giay), DB luu micro giay: cho lech 1 ms khi so sanh thoi diem
TOLERANCE = timedelta(milliseconds=1)

PREMIUM_ENDPOINTS = [
    ("GET", "/api/exams", None),
    ("GET", f"/api/exams/{FAKE_ID}", None),
    ("POST", f"/api/exams/{FAKE_ID}/start", None),
    ("POST", f"/api/exams/{FAKE_ID}/submit", {"sessionToken": "x", "answers": []}),
    ("GET", "/api/exams/results", None),
    ("GET", f"/api/exams/results/{FAKE_ID}", None),
    ("POST", "/api/ai/chat", {"message": "Hello"}),
    ("POST", "/api/ai/conversation", {"mode": "daily", "messages": [], "finish": False}),
    ("POST", "/api/ai/analyze-text", {"type": "grammar", "text": "She go to school."}),
    ("POST", "/api/ai/analyze-quiz", {"quizType": "grammar", "itemId": 1}),
    ("POST", "/api/ai/analyze-exam", {"resultId": FAKE_ID}),
    ("POST", "/api/ai/generate-exercise", {"category": "grammar", "topicId": 1}),
    ("POST", "/api/ai/recommend", None),
    ("POST", "/api/ai/identify-image", "multipart"),
]


def multipart_image():
    """Body multipart hop le (truong 'image') de request toi duoc ham xu ly; user Free bi chan truoc khi doc anh."""
    boundary = "lori" + uuid.uuid4().hex
    head = (f"--{boundary}\r\n"
            'Content-Disposition: form-data; name="image"; filename="x.png"\r\n'
            "Content-Type: image/png\r\n\r\n").encode()
    body = head + b"\x89PNG\r\n\x1a\n" + f"\r\n--{boundary}--\r\n".encode()
    return body, {"Content-Type": f"multipart/form-data; boundary={boundary}"}


def parse_time(value):
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def close(first, second):
    return abs(first - second) <= TOLERANCE


def span(body):
    """(startsAt, expiresAt) cua goi vua mua; None neu thieu hoac expiresAt = null (vinh vien)."""
    try:
        return parse_time(body["startsAt"]), parse_time(body["expiresAt"])
    except (KeyError, TypeError, ValueError):
        return None


def me(token):
    status, body, _ = audit.api("GET", "/api/users/me", token=token)
    return status, body


def buy(token, plan):
    return audit.api("POST", "/api/payment/mock-purchase", {"planType": plan}, token)


def group_gating(free_token):
    print("== L: user Free bi chan o 14 endpoint Premium, khong chan nham endpoint Free ==")
    for number, (method, path, payload) in enumerate(PREMIUM_ENDPOINTS, start=1):
        if payload == "multipart":
            body, headers = multipart_image()
            status, response, _ = audit.api(method, path, token=free_token, extra_headers=headers, raw_body=body)
        else:
            status, response, _ = audit.api(method, path, payload, free_token)
        # Neu cong Premium hong, endpoint danh sach tra 200 voi body la mang JSON, khong phai doi tuong
        message = response.get("message") if isinstance(response, dict) else None
        audit.record(f"L{number:02d} Free -> {method} {path.replace(FAKE_ID, '{id}')} -> 403 PREMIUM_REQUIRED",
                     status == 403 and message == "PREMIUM_REQUIRED", f"HTTP {status}, message={message}")
    audit.check_status("L15 Free -> GET /api/users/me (khong Premium) -> 200", me(free_token)[0], 200)
    audit.check_status("L16 Free -> GET /api/leaderboard/global (khong Premium) -> 200",
                       audit.api("GET", "/api/leaderboard/global", token=free_token)[0], 200)


def group_lifecycle(free_token):
    print("== M: vong doi goi mock-purchase ==")
    _, token, _ = audit.new_session()
    status, body = me(token)
    audit.record("M01 user moi: premium=false, premiumExpiresAt=null",
                 status == 200 and body.get("premium") is False and body.get("premiumExpiresAt") is None,
                 f"HTTP {status}")

    status, monthly, _ = buy(token, "MONTHLY")
    first = span(monthly)
    audit.record("M02 mua MONTHLY -> 201, MOCK, ACTIVE, het han sau dung 30 ngay",
                 status == 201 and monthly.get("planType") == "MONTHLY" and monthly.get("paymentMethod") == "MOCK"
                 and monthly.get("status") == "ACTIVE" and first is not None and first[1] - first[0] == MONTH,
                 f"HTTP {status}, {monthly.get('startsAt')} -> {monthly.get('expiresAt')}")
    status, body = me(token)
    audit.record("M03 /me sau khi mua: premium=true, premiumExpiresAt = han cua goi",
                 status == 200 and body.get("premium") is True and first is not None
                 and body.get("premiumExpiresAt") is not None
                 and close(parse_time(body["premiumExpiresAt"]), first[1]),
                 f"premium={body.get('premium')}, premiumExpiresAt={body.get('premiumExpiresAt')}")
    audit.check_status("M04 Premium -> GET /api/exams -> 200", audit.api("GET", "/api/exams", token=token)[0], 200)
    audit.check_status("M05 Premium -> POST /api/ai/chat qua cong Premium (bi Sanitizer chan, khong goi LLM) -> 400",
                       audit.api("POST", "/api/ai/chat", {"message": audit.SQLI_MESSAGE}, token)[0], 400)

    status, renewal, _ = buy(token, "MONTHLY")
    second = span(renewal)
    audit.record("M06 mua MONTHLY lan 2: bat dau dung luc het han goi cu, het han sau 30 ngay",
                 status == 201 and first is not None and second is not None
                 and close(second[0], first[1]) and second[1] - second[0] == MONTH,
                 f"HTTP {status}, {renewal.get('startsAt')} -> {renewal.get('expiresAt')}")
    status, body = me(token)
    audit.record("M07 /me: premiumExpiresAt = han cua goi vua gia han",
                 status == 200 and second is not None and body.get("premiumExpiresAt") is not None
                 and close(parse_time(body["premiumExpiresAt"]), second[1]),
                 f"premiumExpiresAt={body.get('premiumExpiresAt')}")

    status, lifetime, _ = buy(token, "LIFETIME")
    audit.record("M08 mua LIFETIME -> 201, expiresAt = null",
                 status == 201 and lifetime.get("planType") == "LIFETIME" and lifetime.get("expiresAt") is None,
                 f"HTTP {status}, expiresAt={lifetime.get('expiresAt')}")
    status, body = me(token)
    audit.record("M09 /me sau LIFETIME: premium=true, premiumExpiresAt=null",
                 status == 200 and body.get("premium") is True and body.get("premiumExpiresAt") is None,
                 f"premium={body.get('premium')}, premiumExpiresAt={body.get('premiumExpiresAt')}")
    status, body, _ = buy(token, "YEARLY")
    audit.record("M10 da LIFETIME, mua them -> 409 'Already have lifetime Premium'",
                 status == 409 and body.get("message") == "Already have lifetime Premium",
                 f"HTTP {status}, message={body.get('message')}")

    audit.check_status("M11 user Free khac van bi chan (Premium cua user khac khong lan sang)",
                       audit.api("GET", "/api/exams", token=free_token)[0], 403)

    _, other_token, _ = audit.new_session()
    status, yearly, _ = buy(other_token, "YEARLY")
    year_span = span(yearly)
    audit.record("M12 mua YEARLY (user moi) -> het han sau dung 365 ngay",
                 status == 201 and year_span is not None and year_span[1] - year_span[0] == YEAR,
                 f"HTTP {status}, {yearly.get('startsAt')} -> {yearly.get('expiresAt')}")


def main():
    if not (audit.BASE_URL and audit.API_KEY and audit.APP_SIGNATURE):
        sys.exit("Thieu bien moi truong BASE_URL, API_KEY hoac APP_SIGNATURE")
    audit.warm_up()
    _, free_token, _ = audit.new_session()
    group_gating(free_token)
    group_lifecycle(free_token)

    failed = audit.results.count(False)
    print(f"\nTong: {len(audit.results)} kiem tra, {len(audit.results) - failed} PASS, {failed} FAIL")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
