"""Real Auth and endpoint checks. Credentials stay in process memory only.

Run interactively; enter the two account passwords at the hidden prompts.
Only reads and rejected write attempts are tested; no announcements are seeded.
Each test session is logged out with local scope, preserving Android sessions.
"""
from pathlib import Path
import getpass
import json
import uuid
import urllib.request
import urllib.error


def run_checks(accounts):
    config_file = Path(__file__).resolve().parents[2] / 'AlertaUNI/local.properties'
    props = dict(line.split('=', 1) for line in config_file.read_text(encoding='utf-8').splitlines()
                 if '=' in line and not line.lstrip().startswith('#'))
    base = props['SUPABASE_URL'].replace(r'\:', ':').rstrip('/')
    key = props['SUPABASE_PUBLIC_KEY']

    def request(path, body, token=None, expected=200):
        headers = {'apikey': key, 'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = 'Bearer ' + token
        req = urllib.request.Request(base + path, headers=headers,
                                     data=json.dumps(body).encode(), method='POST')
        try:
            with urllib.request.urlopen(req, timeout=30) as response:
                status = response.status
                raw = response.read()
                value = json.loads(raw) if raw else {}
        except urllib.error.HTTPError as error:
            status = error.code
            value = json.loads(error.read())
        if status != expected:
            # Avoid printing raw auth responses, which may contain session tokens.
            raise RuntimeError(f'{path}: HTTP {status}, expected {expected}; code={value.get("code", "unknown")}')
        return value

    results = []
    for role, (email, password) in accounts.items():
        token = None
        try:
            login = request('/auth/v1/token?grant_type=password', {'email': email, 'password': password})
            token = login['access_token']
            uid = login['user']['id']
            login = None

            def call(name, body=None, expected=200):
                return request('/functions/v1/' + name, body or {}, token, expected)

            profile = call('service-check-profile')['data']
            assert profile['user_id'] == uid and profile['user_type'] == role
            assert profile['user_email'] == email
            courses = call('service-course-catalog')['data']
            assert any(c['course_catalog_id'] == 'IDNP-2026B-A' for c in courses)
            enrollments = call('service-student-enrollment')['data']
            assert any(c['course_catalog_id'] == 'IDNP-2026B-A' for c in enrollments)
            posts = call('service-posts')['data']
            assert isinstance(posts, list)
            checks = ['login', 'server_profile', 'courses', 'enrollment', 'wall']
            if role == 'PROFESSOR':
                students = call('service-course-student', {'course_catalog_id': 'IDNP-2026B-A'})['data']
                assert any(s['email'] == 'esuarezlo@gmail.com' for s in students)
                denied = call('service-post-add', {
                    'request_id': str(uuid.uuid4()), 'course_catalog_id': 'COURSE-NOT-ASSIGNED',
                    'title': 'Permission probe', 'content': 'Must be rejected',
                }, 403)
                assert denied['code'] == 'COURSE_FORBIDDEN'
                checks += ['authorized_roster', 'foreign_course_rejected']
            else:
                denied = call('service-course-student', {'course_catalog_id': 'IDNP-2026B-A'}, 403)
                assert denied['code'] == 'COURSE_FORBIDDEN'
                denied = call('service-post-add', {
                    'request_id': str(uuid.uuid4()), 'course_catalog_id': 'IDNP-2026B-A',
                    'title': 'Permission probe', 'content': 'Must be rejected',
                }, 403)
                assert denied['code'] == 'COURSE_FORBIDDEN'
                checks += ['roster_rejected', 'student_publication_rejected']
            denied = call('service-create-account', {'user_type': 'PROFESSOR'}, 403)
            assert denied['code'] == 'ACCOUNT_ADMIN_ONLY'
            checks += ['client_role_assignment_rejected']
            results.append({'role': role, 'checks': checks, 'course_count': len(courses),
                            'post_count': len(posts)})
            print(f'PASS: {role}: {len(checks)} checks; courses={len(courses)}; posts={len(posts)}')
        finally:
            if token:
                request('/auth/v1/logout?scope=local', {}, token, expected=204)
                token = None
    return results


if __name__ == '__main__':
    credentials = {}
    for role, email in [('PROFESSOR', 'esuarezlo@unsa.edu.pe'), ('STUDENT', 'esuarezlo@gmail.com')]:
        credentials[role] = (email, getpass.getpass(f'Password for {email}: '))
    try:
        run_checks(credentials)
    finally:
        credentials.clear()
