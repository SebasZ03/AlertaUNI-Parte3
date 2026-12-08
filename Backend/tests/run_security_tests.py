"""Execute migrations and adversarial RLS tests in an isolated PostgreSQL cluster.

Requires PostgreSQL 15+ binaries already installed. No Supabase credentials,
network downloads or changes to an existing database. Auth is a test-only shim.
"""
from pathlib import Path
import os
import shutil
import socket
import subprocess
import tempfile
import concurrent.futures
import time

ROOT = Path(__file__).resolve().parents[2]
BIN = Path(os.environ.get('PG_BIN', r'C:\Program Files\PostgreSQL\18\bin'))
FLAGS = subprocess.CREATE_NO_WINDOW if os.name == 'nt' else 0


def run(name, *args, input=None):
    exe = BIN / (name + ('.exe' if os.name == 'nt' else ''))
    p = subprocess.run([str(exe), *map(str, args)], input=input, capture_output=True,
                       text=True, encoding='utf-8', creationflags=FLAGS)
    if p.returncode:
        raise RuntimeError(f'{name} failed:\n{p.stdout}\n{p.stderr}')
    return p.stdout + p.stderr


def main():
    scratch = ROOT / '.local'
    scratch.mkdir(exist_ok=True)
    cluster = Path(tempfile.mkdtemp(prefix='security-pg-', dir=scratch)).resolve()
    assert cluster.is_relative_to(scratch.resolve())
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    server = None
    logfile = None
    try:
        run('initdb', '-D', cluster, '-A', 'trust', '-U', 'postgres', '--encoding=UTF8', '--no-locale')
        # Direct launch also works in Windows environments where pg_ctl's
        # restricted-token launcher is unavailable. No visible helper window.
        logfile = (cluster / 'server.log').open('w', encoding='utf-8')
        server = subprocess.Popen([str(BIN / ('postgres.exe' if os.name == 'nt' else 'postgres')),
            '-D', str(cluster), '-h', '127.0.0.1', '-p', str(port),
            '-c', 'fsync=off', '-c', 'wal_level=logical'],
            stdout=logfile, stderr=logfile, creationflags=FLAGS)
        for _ in range(100):
            if server.poll() is not None:
                raise RuntimeError((cluster / 'server.log').read_text(encoding='utf-8'))
            try:
                run('pg_isready', '-h', '127.0.0.1', '-p', port)
                break
            except RuntimeError:
                time.sleep(0.1)
        else:
            raise RuntimeError('Temporary PostgreSQL did not become ready')
        args = ['-X', '-h', '127.0.0.1', '-p', port, '-U', 'postgres', '-d', 'postgres',
                '-v', 'ON_ERROR_STOP=1']
        run('psql', *args, '-f', ROOT / 'Backend/tests/bootstrap.sql')
        for migration in sorted((ROOT / 'Backend/supabase/migrations').glob('*.sql')):
            run('psql', *args, '-f', migration)
        run('psql', *args, '-f', ROOT / 'Backend/supabase/seed.sql')
        output = run('psql', *args, '-f', ROOT / 'Backend/tests/security.sql')
        output += run('psql', *args, '-f', ROOT / 'Backend/tests/module_contracts.sql')
        checks = [line for line in output.splitlines() if 'PASS:' in line]
        print('\n'.join(checks))
        print(f'PASS: {len(checks)} SQL authorization assertions')
        run('psql', *args, '-c', """
          insert into auth.users values
          ('00000000-0000-0000-0000-000000000011','esuarezlo@unsa.edu.pe',now()),
          ('00000000-0000-0000-0000-000000000012','esuarezlo@gmail.com',now());
        """)
        for _ in range(2):
            run('psql', *args, '-f', ROOT / 'Backend/supabase/seed.sql')
        seed_count = run('psql', *args, '-At', '-c', "select count(*) from public.student_enrollment where course_catalog_id='IDNP-2026B-A';")
        assert seed_count.strip() == '1', seed_count
        print('PASS: seed prepares approved accounts and one enrollment; rerun is safe')
        # Two independent connections attempt exactly the same publication.
        query = """
        set role authenticated;
        set request.jwt.claim.sub='00000000-0000-0000-0000-000000000001';
        select (public.publish_post('90000000-0000-0000-0000-000000000001',
          'IDNP-A','Concurrente','Mismo intento')).post_id;
        """
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            results = list(pool.map(lambda _: run('psql', *args, '-At', '-c', query), range(2)))
        ids = [r.strip().splitlines()[-1] for r in results]
        assert ids[0] == ids[1], results
        count = run('psql', *args, '-At', '-c', """
          select count(*) from public.notification_outbox o join public.post p using(post_id)
          where p.request_id='90000000-0000-0000-0000-000000000001';
        """)
        assert count.strip() == '1', count
        print('PASS: concurrent publication returns one identity and one outbox event')
        fixture_output = run('psql', *args, '-f', ROOT / 'Backend/tests/team_fixture.sql')
        print('\n'.join(line for line in fixture_output.splitlines() if 'PASS:' in line))
        print('PASS: isolated PostgreSQL migration and security suite completed')
    finally:
        if server is not None and server.poll() is None:
            run('pg_ctl', '-D', cluster, '-m', 'immediate', '-w', 'stop')
            server.wait(timeout=10)
        if logfile is not None:
            logfile.close()
        # Delete only the unique test directory created under this checkout.
        if cluster.is_relative_to(scratch.resolve()) and cluster.name.startswith('security-pg-'):
            shutil.rmtree(cluster)


if __name__ == '__main__':
    main()
