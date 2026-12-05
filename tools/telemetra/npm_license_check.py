#!/usr/bin/env python3
#
# SPDX-FileCopyrightText: Copyright Telemetra
# SPDX-License-Identifier: Apache-2.0
#

"""Fail if an installed npm package declares a denied license (BSL, SSPL, AGPL).

Usage: npm_license_check.py <dir-with-node_modules> [...]
Reads the license field of every package.json under each node_modules folder, the
same deny-list the Maven SBOM check uses. Run after the build has installed packages.
"""
import json, os, re, sys

DENY = re.compile(r'BUSL|SSPL|AGPL|Business Source|Server Side Public|Affero', re.I)


def licenses(meta):
    value = meta.get('license') or meta.get('licenses') or ''
    if isinstance(value, dict):
        value = value.get('type', '')
    if isinstance(value, list):
        value = ' '.join(v.get('type', '') if isinstance(v, dict) else str(v) for v in value)
    return str(value)


def scan(root):
    found, bad = 0, []
    for dirpath, dirnames, filenames in os.walk(os.path.join(root, 'node_modules')):
        if 'package.json' in filenames and os.path.basename(os.path.dirname(dirpath)) in ('node_modules',) or \
                ('package.json' in filenames and os.path.basename(os.path.dirname(os.path.dirname(dirpath))) == 'node_modules'
                 and os.path.basename(os.path.dirname(dirpath)).startswith('@')):
            try:
                meta = json.load(open(os.path.join(dirpath, 'package.json'), encoding='utf-8'))
            except (OSError, ValueError):
                continue
            if not meta.get('name'):
                continue
            found += 1
            text = licenses(meta)
            if DENY.search(text):
                bad.append(f"{meta['name']}@{meta.get('version', '?')} ({text}) in {root}")
    return found, bad


def main(roots):
    total, bad = 0, []
    for root in roots:
        if not os.path.isdir(os.path.join(root, 'node_modules')):
            print(f'::warning::{root}: no node_modules to check')
            continue
        n, b = scan(root)
        total += n
        bad += b
        print(f'{root}: {n} npm packages checked')
    for b in bad:
        print(f'::error::Denied npm license: {b}')
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:] or ['ui-ngx', 'msa/web-ui', 'msa/js-executor']))
