#!/usr/bin/env python3
"""
tools/migrate_all_pdfs.py — Migrates all PDF documents into the Oracle database
via the running Spring Boot /api/kpi/upload API endpoint.
"""

import os
import sys
import re
import html
import urllib.request
import urllib.error
import mimetypes
import uuid

PERIODS = [
    'KPI 2025', 'Petunjuk Teknis', 'Tri Wulan - I',
    'Tri Wulan - II', 'Tri Wulan - III', 'Tri Wulan - IV'
]

HTML_PATH = r"d:\KOD ING\KPI\portal-kpi\src\main\resources\static\2025\index.html"
BASE_DIR_1 = r"d:\KOD ING\KPI\portal-kpi\kpi\2025"
BASE_DIR_2 = r"d:\KOD ING\KPI\kpi-data\kpi-portallama\2025"
UPLOAD_URL = "http://localhost:8088/kpi/api/kpi/upload"

_ROW_OPEN_RE = re.compile(r'<div\s+class="kpi-row\b[^"]*"[^>]*>')
_ROW_NAME_RE = re.compile(r'<div\s+class="kpi-row-name"[^>]*>(.*?)</div>', re.S)
_LINKS_RE = re.compile(r'<div\s+class="kpi-links"[^>]*>(.*?)</div>', re.S)
_PILL_TAG_RE = re.compile(r'<(a|button)\s+class="kpi-pill\b[^"]*"[^>]*>.*?</\1>', re.S)
_SVG_RE = re.compile(r'<svg\b[^>]*>.*?</svg>', re.S)
_BADGE_RE = re.compile(r'<span\s+class="kpi-badge"[^>]*>.*?</span>', re.S)
_TAG_RE = re.compile(r'<[^>]+>')
_HREF_RE = re.compile(r'href="([^"]*)"')
_DATA_PERIOD_RE = re.compile(r'data-period="([^"]*)"')
_DIV_TOKEN_RE = re.compile(r'<div\b[^>]*>|</div>')


def _matching_div_end(text: str, after_open_pos: int) -> int:
    depth = 1
    for m in _DIV_TOKEN_RE.finditer(text, after_open_pos):
        depth += -1 if m.group(0) == '</div>' else 1
        if depth == 0:
            return m.end()
    raise ValueError('div tag not closed')


def _extract_row_name(name_html: str) -> str:
    s = _SVG_RE.sub('', name_html)
    s = _BADGE_RE.sub('', s)
    s = _TAG_RE.sub('', s)
    s = html.unescape(s)
    return re.sub(r'\s+', ' ', s).strip()


def parse_index_html(path):
    with open(path, 'r', encoding='utf-8') as f:
        text = f.read()

    out = []
    for row_m in _ROW_OPEN_RE.finditer(text):
        content_start = row_m.end()
        try:
            content_end = _matching_div_end(text, content_start)
        except ValueError:
            continue
        row_content = text[content_start:content_end - len('</div>')]

        name_m = _ROW_NAME_RE.search(row_content)
        links_m = _LINKS_RE.search(row_content)
        if not name_m or not links_m:
            continue
        target_name = _extract_row_name(name_m.group(1))
        links_html = links_m.group(1)

        for i, pill_m in enumerate(_PILL_TAG_RE.finditer(links_html)):
            if pill_m.group(1) != 'a':
                continue
            tag_html = pill_m.group(0)
            href_m = _HREF_RE.search(tag_html)
            if not href_m:
                continue
            period_m = _DATA_PERIOD_RE.search(tag_html)
            raw_period = html.unescape(period_m.group(1)) if period_m else ''
            if raw_period in PERIODS:
                period_index = PERIODS.index(raw_period)
            else:
                period_index = i

            rel_path = html.unescape(href_m.group(1))
            out.append({
                'target_name': target_name,
                'period_index': period_index,
                'period_label': PERIODS[period_index] if period_index < len(PERIODS) else f'Period {period_index}',
                'rel_path': rel_path,
            })
    return out


def upload_file(target_name, period_index, file_path):
    boundary = f"----WebKitFormBoundary{uuid.uuid4().hex}"
    filename = os.path.basename(file_path)

    with open(file_path, 'rb') as f:
        file_bytes = f.read()

    body_parts = []
    
    # username field
    body_parts.append(f"--{boundary}\r\n".encode('utf-8'))
    body_parts.append(b'Content-Disposition: form-data; name="username"\r\n\r\n')
    body_parts.append(b'admin\r\n')

    # target_name field
    body_parts.append(f"--{boundary}\r\n".encode('utf-8'))
    body_parts.append(b'Content-Disposition: form-data; name="target_name"\r\n\r\n')
    body_parts.append(target_name.encode('utf-8') + b'\r\n')

    # period_index field
    body_parts.append(f"--{boundary}\r\n".encode('utf-8'))
    body_parts.append(b'Content-Disposition: form-data; name="period_index"\r\n\r\n')
    body_parts.append(str(period_index).encode('utf-8') + b'\r\n')

    # pdf_file field
    body_parts.append(f"--{boundary}\r\n".encode('utf-8'))
    body_parts.append(f'Content-Disposition: form-data; name="pdf_file"; filename="{filename}"\r\n'.encode('utf-8'))
    body_parts.append(b'Content-Type: application/pdf\r\n\r\n')
    body_parts.append(file_bytes)
    body_parts.append(b'\r\n')

    # End boundary
    body_parts.append(f"--{boundary}--\r\n".encode('utf-8'))

    payload = b''.join(body_parts)

    req = urllib.request.Request(
        UPLOAD_URL,
        data=payload,
        headers={
            'Content-Type': f'multipart/form-data; boundary={boundary}',
            'Content-Length': str(len(payload))
        },
        method='POST'
    )

    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            data = resp.read().decode('utf-8')
            return True, data
    except urllib.error.HTTPError as e:
        err_body = e.read().decode('utf-8', errors='ignore')
        return False, f"HTTP {e.code}: {err_body}"
    except Exception as e:
        return False, str(e)


def main():
    print(f"Parsing {HTML_PATH}...")
    items = parse_index_html(HTML_PATH)
    print(f"Found {len(items)} filled document slots in index.html.")

    success_count = 0
    fail_count = 0
    missing_count = 0

    for item in items:
        target = item['target_name']
        pidx = item['period_index']
        rel = item['rel_path']

        # Locate file on disk
        cand1 = os.path.normpath(os.path.join(BASE_DIR_1, rel))
        cand2 = os.path.normpath(os.path.join(BASE_DIR_2, rel))
        file_path = None
        if os.path.exists(cand1) and os.path.isfile(cand1):
            file_path = cand1
        elif os.path.exists(cand2) and os.path.isfile(cand2):
            file_path = cand2
        
        if not file_path:
            print(f"[MISSING] {target} [Slot {pidx}] -> {rel}")
            missing_count += 1
            continue

        size_kb = os.path.getsize(file_path) / 1024.0
        print(f"[UPLOADING] {target} [Slot {pidx}] ({size_kb:.1f} KB): {os.path.basename(file_path)}...", end=" ")
        
        ok, res = upload_file(target, pidx, file_path)
        if ok:
            print(f"OK ({res})")
            success_count += 1
        else:
            print(f"FAILED: {res}")
            fail_count += 1

    print("\n" + "="*50)
    print(f"MIGRATION COMPLETE:")
    print(f"  Success : {success_count}")
    print(f"  Failed  : {fail_count}")
    print(f"  Missing : {missing_count}")
    print(f"  Total   : {len(items)}")
    print("="*50)


if __name__ == '__main__':
    main()
