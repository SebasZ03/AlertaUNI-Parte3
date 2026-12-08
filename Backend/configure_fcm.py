"""Integrator-only setup: validate service account and store server secrets.

Never prints credential values. Temporary input files are removed on completion.
The original service-account file stays in the user's chosen protected location.
"""
import argparse
import json
import os
from pathlib import Path
import secrets
import subprocess
import tempfile
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--credentials', required=True, type=Path)
    args = parser.parse_args()
    credentials = json.loads(args.credentials.read_text(encoding='utf-8-sig'))
    client = json.loads((ROOT / 'AlertaUNI/app/google-services.json').read_text(encoding='utf-8-sig'))
    project = client['project_info']['project_id']
    if credentials.get('type') != 'service_account' or credentials.get('project_id') != project:
        raise SystemExit('Expected a service account for the configured Firebase project.')
    if not credentials.get('private_key', '').startswith('-----BEGIN PRIVATE KEY-----'):
        raise SystemExit('The service account does not contain a valid PEM key.')
    props = dict(line.split('=', 1) for line in (ROOT / 'AlertaUNI/config/backend.properties').read_text().splitlines()
                 if '=' in line and not line.startswith('#'))
    ref = urlparse(props['SUPABASE_URL']).hostname.split('.')[0]
    if len(ref) != 20 or not ref.isalnum():
        raise SystemExit('Invalid hosted Supabase project ref.')
    cli = ROOT / '.local/supabase-cli/node_modules/.bin/supabase.cmd'
    if not cli.exists():
        raise SystemExit('Prepare the CLI with Backend/Supabase.ps1 first.')
    compact = json.dumps(credentials, separators=(',', ':'))
    if "'" in compact:
        raise SystemExit('Credential JSON contains an unsupported quote for dotenv transport.')
    dispatch_secret = secrets.token_urlsafe(48)
    scratch = ROOT / '.local'
    scratch.mkdir(exist_ok=True)
    env_path = sql_path = None

    def invoke(*cli_args):
        result = subprocess.run([str(cli), *cli_args], cwd=ROOT / 'Backend',
            env={**os.environ, 'DO_NOT_TRACK': '1'}, capture_output=True, text=True,
            creationflags=subprocess.CREATE_NO_WINDOW if os.name == 'nt' else 0)
        if result.returncode:
            # The CLI's error text can include source lines: never print it here.
            raise RuntimeError('Supabase setup command failed; credential values were not printed.')

    try:
        handle, name = tempfile.mkstemp(prefix='fcm-config-', suffix='.env', dir=scratch)
        env_path = Path(name).resolve()
        with os.fdopen(handle, 'w', encoding='utf-8') as f:
            f.write(f"FCM_PROJECT_ID={project}\nFCM_SERVICE_ACCOUNT_JSON='{compact}'\nFCM_DISPATCH_SECRET={dispatch_secret}\n")
        invoke('secrets', 'set', '--remote=' + ref, '--env-file', str(env_path), '--yes')
        handle, name = tempfile.mkstemp(prefix='fcm-config-', suffix='.sql', dir=scratch)
        sql_path = Path(name).resolve()
        with os.fdopen(handle, 'w', encoding='utf-8') as f:
            f.write("""do $setup$
declare secret_id uuid;
begin
  select id into secret_id from vault.secrets where name='alertauni_fcm_dispatch_secret';
  if secret_id is null then
    perform vault.create_secret('%s','alertauni_fcm_dispatch_secret','FCM dispatcher schedule credential');
  else
    perform vault.update_secret(secret_id,'%s','alertauni_fcm_dispatch_secret','FCM dispatcher schedule credential');
  end if;
end;
$setup$;""" % (dispatch_secret, dispatch_secret))
        invoke('db', 'query', '--remote=' + ref, '--file', str(sql_path), '--yes')
        print('Configured Firebase server project:', project)
        print('Stored three FCM secrets in Edge Functions and dispatcher credential in Vault.')
        print('No credential values were printed or added to the repository.')
    finally:
        for path in (env_path, sql_path):
            if path and path.is_relative_to(scratch.resolve()) and path.name.startswith('fcm-config-'):
                path.unlink(missing_ok=True)


if __name__ == '__main__':
    main()
