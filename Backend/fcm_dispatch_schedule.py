"""Prepare an inactive FCM cron job or activate the deployed dispatcher."""
from pathlib import Path
import argparse
import json
import os
import subprocess
import tempfile
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--activate', action='store_true')
    args = parser.parse_args()
    config = dict(line.split('=', 1) for line in (ROOT / 'AlertaUNI/config/backend.properties').read_text().splitlines()
                  if '=' in line and not line.startswith('#'))
    base = config['SUPABASE_URL'].replace(r'\:', ':').rstrip('/')
    ref = urlparse(base).hostname.split('.')[0]
    cli = ROOT / '.local/supabase-cli/node_modules/.bin/supabase.cmd'
    env = {**os.environ, 'DO_NOT_TRACK': '1'}

    def invoke(*values):
        result = subprocess.run([str(cli), *values], cwd=ROOT / 'Backend', env=env,
            capture_output=True, text=True, creationflags=subprocess.CREATE_NO_WINDOW if os.name == 'nt' else 0)
        if result.returncode:
            raise RuntimeError('Supabase scheduler setup command failed')
        return result.stdout

    if args.activate:
        listing = json.loads(invoke('functions', 'list', '--remote=' + ref, '--output-format', 'json'))
        if not any(f.get('name') == 'service-fcm-dispatcher' and f.get('status') == 'ACTIVE'
                   and f.get('verify_jwt') is False for f in listing.get('functions', [])):
            raise SystemExit('Deploy and verify the protected dispatcher before activating its schedule.')
        statement = """do $activate$
        declare dispatch_job bigint;
        begin
          select jobid into strict dispatch_job from cron.job
            where jobname='alertauni-fcm-dispatch' and username=current_user;
          if not exists (select 1 from vault.decrypted_secrets
            where name='alertauni_fcm_dispatch_secret' and length(trim(decrypted_secret)) > 0) then
            raise exception 'Missing FCM dispatch secret';
          end if;
          perform cron.alter_job(dispatch_job, active := true);
          if not exists (select 1 from cron.job where jobid=dispatch_job and active) then
            raise exception 'FCM schedule is inactive';
          end if;
        end $activate$;"""
    else:
        def quote(value):
            return "'" + value.replace("'", "''") + "'"
        command = """select net.http_post(
          url := %s,
          headers := jsonb_build_object('Content-Type','application/json','apikey',%s,
            'Authorization','Bearer '||(select decrypted_secret from vault.decrypted_secrets where name='alertauni_fcm_dispatch_secret')),
          body := '{}'::jsonb,timeout_milliseconds := 60000);""" % (
            quote(base + '/functions/v1/service-fcm-dispatcher'), quote(config['SUPABASE_PUBLIC_KEY']))
        statement = """begin;
        create extension if not exists pg_cron;
        create extension if not exists pg_net with schema extensions;
        select cron.unschedule(jobid) from cron.job where jobname='alertauni-fcm-dispatch';
        select cron.schedule('alertauni-fcm-dispatch','* * * * *',%s);
        select cron.alter_job(jobid,active := false) from cron.job where jobname='alertauni-fcm-dispatch';
        commit;""" % quote(command)
    scratch = ROOT / '.local'
    scratch.mkdir(exist_ok=True)
    handle, name = tempfile.mkstemp(prefix='fcm-schedule-', suffix='.sql', dir=scratch)
    path = Path(name).resolve()
    try:
        with os.fdopen(handle, 'w', encoding='utf-8') as f:
            f.write(statement)
        invoke('db', 'query', '--remote=' + ref, '--file', str(path), '--yes')
        print('FCM schedule activated.' if args.activate else 'FCM schedule prepared INACTIVE; no requests are sent until the dispatcher is integrated.')
    finally:
        if path.is_relative_to(scratch.resolve()) and path.name.startswith('fcm-schedule-'):
            path.unlink(missing_ok=True)


if __name__ == '__main__':
    main()
