"""Exercise the dedicated team course. Fixed UUIDs make repeated runs idempotent."""
import csv
import json
import sys
import uuid
from contextlib import ExitStack
from pathlib import Path
from urllib.request import Request, urlopen
from urllib.error import HTTPError

ROOT = Path(__file__).resolve().parents[2]
COURSE = "1704252-2026B-A"


def key(label):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "alertauni/2026b/phase1/" + label))


def main():
    if sys.argv[1:] != ["--write-test-course"] or not __debug__:
        raise SystemExit("Requires --write-test-course and enabled assertions. Creates two posts and comments.")
    props = dict(line.split("=", 1) for line in (ROOT / "AlertaUNI/local.properties").read_text().splitlines()
                 if "=" in line and not line.startswith("#"))
    base = props["SUPABASE_URL"].replace(r"\:", ":").rstrip("/")
    assert base == "https://pvveshoahnnmvybjmznx.supabase.co"
    with (ROOT / ".local/cuentas_pruebas_2026B.csv").open(encoding="utf-8-sig") as f:
        accounts = {row["correo"]: row["contrasena"] for row in csv.DictReader(f)}
    sessions = {}
    ids = {}

    def request(who, path, data=None, expected=200):
        headers = {"apikey": props["SUPABASE_PUBLIC_KEY"], "Content-Type": "application/json"}
        if who in sessions:
            headers["Authorization"] = "Bearer " + sessions[who]
        req = Request(base + path, None if data is None else json.dumps(data).encode(), headers)
        try:
            with urlopen(req, timeout=30) as response:
                status, result = response.status, json.loads(response.read() or "{}")
        except HTTPError as error:
            status, result = error.code, json.loads(error.read())
        assert status == expected, (who, path, status, expected, result.get("code") if isinstance(result, dict) else "")
        return result

    def call(who, service, data=None, expected=200):
        return request(who, "/functions/v1/service-" + service, data or {}, expected).get("data")

    with ExitStack() as stack:
        for who in ["docente1", "estudiante1", "estudiante2", "estudiante3"]:
            email = who + "@example.com"
            login = request(who, "/auth/v1/token?grant_type=password", {"email": email, "password": accounts[email]})
            sessions[who] = login["access_token"]
            stack.callback(request, who, "/auth/v1/logout?scope=local", {}, 204)
            ids[who] = login["user"]["id"]
        teacher, target, peer, outside = ids
        roster = call(teacher, "course-student", {"course_catalog_id": COURSE})
        assert {s["student_id"] for s in roster} == {ids[target], ids[peer]}
        call(peer, "course-student", {"course_catalog_id": COURSE}, 403)
        print("PASS roster and roles")
        for private in [False, True]:
            name = "privado" if private else "público"
            service = "post-private-add" if private else "post-add"
            payload = dict(course_catalog_id=COURSE, request_id=key(name), allow_comments=private,
                           title="[Prueba de integración] Anuncio " + name,
                           content="Verificación de audiencia y permisos del curso de prueba. No requiere respuesta.")
            if private:
                payload["receiver_private"] = ids[target]
                call(teacher, service, dict(payload, receiver_private=ids[outside], request_id=key("outsider")), 403)
            call(peer, service, dict(payload, request_id=key("student-" + name)), 403)
            post = call(teacher, service, payload)
            pid = post["post_id"]
            assert post["request_id"] == payload["request_id"]
            assert call(teacher, service, payload)["post_id"] == pid
            call(teacher, service, dict(payload, title="Conflicto de UUID"), 409)
            print("PASS", name, pid, "author, retry and conflict")
            query = {"post_id": str(pid)}
            for who in ids:
                allowed = who in (teacher, target) or (not private and who == peer)
                rows = [p for p in call(who, "posts") if p["post_id"] == pid]
                assert len(rows) == int(allowed), (who, name, "wall")
                detail = call(who, "post-detail", query, 200 if allowed else 404)
                direct = request(who, "/rest/v1/post?select=post_id&post_id=eq." + str(pid))
                assert len(direct) == int(allowed)
                if allowed:
                    assert detail["is_private"] == private and detail["allow_comments"] == private
                    assert detail["receiver_private"] == payload.get("receiver_private")
                    assert detail["author_id"] == ids[teacher]
                else:
                    call(who, "comments", query, 404)
                print("PASS", name, who, "visible" if allowed else "hidden", "wall, detail, RLS")
            for who in [teacher, target, peer, outside]:
                body = dict(query, content="Comprobación de comentarios de prueba.", request_id=key(name + who))
                allowed = private and who in (teacher, target)
                reply = call(who, "comment-add", body, 200 if allowed else 403)
                if allowed:
                    call(peer, "comment-detail", {"comment_id": str(reply["comment_id"])}, 404)
            for who in [teacher, target]:
                replies = call(who, "comments", query)
                assert len(replies) == (2 if private else 0)
            print("PASS", name, "comments and visibility")


if __name__ == "__main__":
    main()
