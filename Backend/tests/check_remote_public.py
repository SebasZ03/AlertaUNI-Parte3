"""Read-only smoke check using the configured public key, never a user password."""
from pathlib import Path
import json
import urllib.request
import urllib.error


def main():
    config_file = Path(__file__).resolve().parents[2] / 'AlertaUNI/local.properties'
    config = dict(line.split('=', 1) for line in config_file.read_text(encoding='utf-8').splitlines()
                  if '=' in line and not line.lstrip().startswith('#'))
    base = config['SUPABASE_URL'].replace(r'\:', ':').rstrip('/')
    headers = {'apikey': config['SUPABASE_PUBLIC_KEY'], 'Content-Type': 'application/json'}
    checks = [
        ('Auth', '/auth/v1/settings', 'GET', None),
        ('Anonymous posts', '/rest/v1/post?select=post_id&limit=1', 'GET', None),
        ('Profile function', '/functions/v1/service-check-profile', 'POST', b'{}'),
    ]
    for name, path, method, data in checks:
        request = urllib.request.Request(base + path, headers=headers, method=method, data=data)
        try:
            with urllib.request.urlopen(request, timeout=20) as response:
                value = json.load(response)
                print(f'{name}: HTTP {response.status}')
                if name == 'Auth':
                    print('Email provider:', value.get('external', {}).get('email'))
                    print('Public signup disabled:', value.get('disable_signup'))
                elif name == 'Anonymous posts':
                    raise RuntimeError('Unexpected anonymous access to posts')
        except urllib.error.HTTPError as error:
            value = json.loads(error.read())
            print(f'{name}: HTTP {error.code}; code={value.get("code", "unknown")}')
            if name == 'Auth':
                raise RuntimeError('Public connection configuration rejected') from None
            if name == 'Anonymous posts' and error.code not in (401, 403):
                raise RuntimeError('Unexpected table access response') from None
            if name == 'Profile function' and error.code == 404:
                print('Deployment pending: profile endpoint not found')
            elif name == 'Profile function' and error.code == 401 and value.get('code') == 'UNAUTHENTICATED':
                print('Deployed endpoint rejects missing user session as expected')
            elif name == 'Profile function':
                raise RuntimeError('Unexpected function response') from None


if __name__ == '__main__':
    main()
