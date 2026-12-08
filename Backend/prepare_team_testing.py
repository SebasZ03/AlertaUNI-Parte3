"""Owner-only hosted fixture and real-account checks; no passwords in source/Git.

Run --apply to create/reuse exactly the eight documented users. Passwords are read
with hidden prompts, or passed to provision() in process memory. This does not
send email, change required-account passwords, deploy code, or activate FCM.
"""
import argparse
import csv
import getpass
import json
import os
from pathlib import Path
import subprocess
import urllib.error
import urllib.request
import uuid

ROOT = Path(__file__).resolve().parents[1]
REF = 'pvveshoahnnmvybjmznx'
FIXTURE = ROOT / 'Backend/supabase/seeds/team_testing_2026B.sql'
CATALOGS = {
    1: ['1704252-2026B-A', '1704254-2026B-A'],
    2: ['1704255-2026B-A', '1704256-2026B-A'],
    3: ['1704257-2026B-A', '1704258-2026B-A'],
    4: ['1704259-2026B-B', '1704260-2026B-A'],
}


def email(role, member):
    return f'{role}{member}@example.com'


def accounts():
    return [(role, member, email(role, member))
            for member in range(1, 5) for role in ('docente', 'estudiante')]


class Hosted:
    def __init__(self):
        props = dict(line.split('=', 1) for line in
            (ROOT / 'AlertaUNI/config/backend.properties').read_text(encoding='utf-8').splitlines()
            if '=' in line and not line.lstrip().startswith('#'))
        self.base = props['SUPABASE_URL'].rstrip('/')
        if self.base != f'https://{REF}.supabase.co':
            raise RuntimeError('The shared configuration does not target the team project.')
        self.public_key = props['SUPABASE_PUBLIC_KEY']
        self.admin_key = None
        self.cli_path = ROOT / '.local/supabase-cli/node_modules/.bin/supabase.cmd'

    def cli(self, *args):
        result = subprocess.run([str(self.cli_path), *args], cwd=ROOT / 'Backend',
            capture_output=True, text=True, encoding='utf-8',
            env={**os.environ, 'DO_NOT_TRACK': '1', 'PYTHONUTF8': '1'},
            creationflags=subprocess.CREATE_NO_WINDOW if os.name == 'nt' else 0)
        if result.returncode:
            # Raw CLI errors can contain sensitive input. Do not echo them.
            raise RuntimeError('Supabase administration command failed; output was withheld.')
        return json.loads(result.stdout)

    def db(self, sql):
        return self.cli('db', 'query', '--remote=' + REF, '--read-only', sql)['rows']

    def apply_fixture(self):
        self.cli('db', 'query', '--remote=' + REF, '--file', str(FIXTURE), '--yes')

    def load_admin_key(self):
        rows = self.cli('projects', 'api-keys', '--remote=' + REF, '--reveal', '--output', 'json')
        self.admin_key = next(row['api_key'] for row in rows if row['name'] == 'service_role')

    def request(self, path, body=None, token=None, admin=False, method='POST', expected=200):
        key = self.admin_key if admin else self.public_key
        headers = {'apikey': key, 'Content-Type': 'application/json'}
        if admin or token:
            headers['Authorization'] = 'Bearer ' + (key if admin else token)
        req = urllib.request.Request(self.base + path, headers=headers, method=method,
            data=json.dumps(body).encode('utf-8') if body is not None else None)
        try:
            with urllib.request.urlopen(req, timeout=30) as response:
                status, raw = response.status, response.read()
        except urllib.error.HTTPError as error:
            status, raw = error.code, error.read()
        if status != expected:
            # Never print Auth bodies, tokens, passwords, or administrative keys.
            raise RuntimeError(f'{method} {path.split("?", 1)[0]}: HTTP {status}; expected {expected}')
        return json.loads(raw) if raw else {}

    def find_test_users(self):
        targets = {address for _, _, address in accounts()}
        found = {}
        page = 1
        while True:
            users = self.request(f'/auth/v1/admin/users?page={page}&per_page=100',
                                 admin=True, method='GET')['users']
            found.update({u['email']: u for u in users if u.get('email') in targets})
            if len(users) < 100:
                return found
            page += 1


def check(condition, message):
    if not condition:
        raise RuntimeError(message)


def verify(hosted, passwords):
    results = []
    for role, member, address in accounts():
        token = None
        checks = 0
        try:
            login = hosted.request('/auth/v1/token?grant_type=password',
                                   {'email': address, 'password': passwords[address]})
            token, uid = login['access_token'], login['user']['id']
            check(bool(login['user'].get('email_confirmed_at')), 'Test user was not confirmed.')
            checks += 2  # Successful password login and confirmed email.
            login = None

            def call(service, body=None, expected=200):
                return hosted.request('/functions/v1/' + service, body or {}, token=token, expected=expected)

            profile = call('service-check-profile')['data']
            check(profile['user_id'] == uid and profile['user_email'] == address
                  and profile['user_type'] == ('PROFESSOR' if role == 'docente' else 'STUDENT'),
                  'Unexpected server identity/role for team fixture.')
            checks += 1
            courses = call('service-course-catalog')['data']
            expected_courses = set(CATALOGS[member])
            if role == 'estudiante':
                expected_courses.update(CATALOGS[4 if member == 1 else member - 1])
            check({c['course_catalog_id'] for c in courses} == expected_courses,
                  'The course access matrix does not match the fixture.')
            checks += 1
            enrollments = call('service-student-enrollment')['data']
            check({c['course_catalog_id'] for c in enrollments} == expected_courses,
                  'The enrollment endpoint does not match the course matrix.')
            checks += 1
            check(isinstance(call('service-posts')['data'], list), 'Wall query failed.')
            checks += 1

            if role == 'docente':
                for course in CATALOGS[member]:
                    students = call('service-course-student', {'course_catalog_id': course})['data']
                    check({s['email'] for s in students} == {
                        email('estudiante', member), email('estudiante', member % 4 + 1)},
                        'Unexpected student roster for test professor.')
                    checks += 1
                foreign = CATALOGS[member % 4 + 1][0]
                denied = call('service-post-add', {
                    'request_id': str(uuid.uuid4()), 'course_catalog_id': foreign,
                    'title': 'Rejected test', 'content': 'Must never be inserted'}, expected=403)
                check(denied['code'] == 'COURSE_FORBIDDEN', 'Foreign-course publication was not denied.')
                checks += 1
            else:
                own_course = CATALOGS[member][0]
                denied = call('service-course-student', {'course_catalog_id': own_course}, expected=403)
                check(denied['code'] == 'COURSE_FORBIDDEN', 'Student obtained a teacher-only roster.')
                checks += 1
                denied = call('service-post-add', {
                    'request_id': str(uuid.uuid4()), 'course_catalog_id': own_course,
                    'title': 'Rejected test', 'content': 'Must never be inserted'}, expected=403)
                check(denied['code'] == 'COURSE_FORBIDDEN', 'Student publication was not denied.')
                checks += 1
            foreign = next(c for values in CATALOGS.values() for c in values if c not in expected_courses)
            hidden = hosted.request('/rest/v1/course_catalog?select=course_catalog_id&course_catalog_id=eq.' + foreign,
                                    token=token, method='GET')
            check(hidden == [], 'RLS exposed a foreign course.')
            checks += 1
            denied = call('service-create-account', {'user_type': 'PROFESSOR'}, expected=403)
            check(denied['code'] == 'ACCOUNT_ADMIN_ONLY', 'Client-side role assignment was not denied.')
            checks += 1
            results.append({'member': member, 'role': role, 'email': address,
                            'courses': len(courses), 'checks': checks})
            print(f'PASS: {address}; courses={len(courses)}; checks={checks}', flush=True)
        finally:
            if token:
                hosted.request('/auth/v1/logout?scope=local', {}, token=token, expected=204)
                token = None
    return results


def provision(passwords):
    check(set(passwords) == {address for _, _, address in accounts()}, 'Expected exactly eight fixture passwords.')
    check(all(isinstance(value, str) and len(value) >= 6 for value in passwords.values()),
          'All passwords must contain at least six characters.')
    hosted = Hosted()
    hosted.load_admin_key()
    existing = hosted.find_test_users()
    for address, user in existing.items():
        check(user.get('user_metadata', {}).get('purpose') == 'team_testing_2026B',
              'A target email already belongs to an account outside this fixture.')
    before = hosted.db("select (select count(*) from public.post) as posts, "
                       "(select count(*) from public.comment) as comments")
    hosted.apply_fixture()
    try:
        for role, member, address in accounts():
            payload = {'password': passwords[address], 'email_confirm': True,
                       'user_metadata': {'purpose': 'team_testing_2026B', 'member': member}}
            if address in existing:
                hosted.request('/auth/v1/admin/users/' + existing[address]['id'],
                               payload, admin=True, method='PUT')
                print('Updated fixture account:', address, flush=True)
            else:
                payload['email'] = address
                hosted.request('/auth/v1/admin/users', payload, admin=True)
                print('Created fixture account:', address, flush=True)
        hosted.apply_fixture()
    finally:
        hosted.admin_key = None

    private_dir = ROOT / '.local'
    private_dir.mkdir(exist_ok=True)
    credentials_path = private_dir / 'cuentas_pruebas_2026B.csv'
    with credentials_path.open('w', newline='', encoding='utf-8-sig') as handle:
        writer = csv.writer(handle)
        writer.writerow(['integrante', 'rol', 'correo', 'contrasena'])
        writer.writerows((member, role, address, passwords[address]) for role, member, address in accounts())
    results = verify(hosted, passwords)
    after = hosted.db("select (select count(*) from public.post) as posts, "
                      "(select count(*) from public.comment) as comments")
    check(before == after, 'The rejected probes unexpectedly changed announcement/comment counts.')
    report = {'project_ref': REF, 'semester': '2026-B', 'accounts': results,
              'total_checks': sum(r['checks'] for r in results),
              'announcement_comment_counts_unchanged': True}
    (private_dir / 'team_testing_verification.json').write_text(
        json.dumps(report, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(f'PASS: {len(results)} accounts; {report["total_checks"]} authenticated checks; no announcements/comments inserted.')
    print('Credentials: .local/cuentas_pruebas_2026B.csv (ignored by Git).')
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apply', action='store_true', help='Create/reuse the eight hosted fixture accounts.')
    parser.add_argument('--verify', action='store_true', help='Only test existing fixture accounts.')
    args = parser.parse_args()
    if not (args.apply ^ args.verify):
        parser.error('Choose exactly one of --apply or --verify.')
    passwords = {address: getpass.getpass(f'Password for {address}: ') for _, _, address in accounts()}
    try:
        if args.apply:
            provision(passwords)
        else:
            verify(Hosted(), passwords)
    finally:
        passwords.clear()


if __name__ == '__main__':
    main()
