#!/usr/bin/env python3
"""Roda a consulta de cada painel pelo Grafana e mostra os que voltam com erro ou sem dados.

    GRAFANA_USER=admin GRAFANA_PASSWORD=... ./verify.py [uid ...]

Sai com erro só quando uma consulta falha. Painel vazio pode ser normal: nenhum e-mail falhou, por exemplo.
"""
import base64
import json
import os
import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

URL = os.environ.get("GRAFANA_URL", "http://localhost:3000")
AUTH = base64.b64encode(f"{os.environ.get('GRAFANA_USER', 'admin')}:{os.environ['GRAFANA_PASSWORD']}".encode()).decode()


def call(path, body=None):
    request = urllib.request.Request(URL + path, data=json.dumps(body).encode() if body else None,
                                     headers={"Authorization": f"Basic {AUTH}", "Content-Type": "application/json"})
    try:
        return json.load(urllib.request.urlopen(request, timeout=60))
    except urllib.error.HTTPError as error:
        return json.loads(error.read() or b"{}")


def fill(text):
    # As variáveis com "todos" escolhido.
    for name, value in {"$__rate_interval": "1m", "$__range": "30m", "$__interval": "1m", "$service": ".+", "$job": ".+", "$topic": ".+"}.items():
        text = text.replace(name, value)
    return text


def check(board, panel):
    now = int(time.time() * 1000)
    queries = []
    for target in panel.get("targets", []):
        target = {**target, "intervalMs": 15000, "maxDataPoints": 200}
        for field in ("expr", "query"):
            if field in target:
                target[field] = fill(target[field])
        if target.get("queryType") == "serviceMap":
            return None
        queries.append(target)
    if not queries:
        return None
    answer = call("/api/ds/query", {"queries": queries, "from": str(now - 1800_000), "to": str(now)})
    results = answer.get("results", {})
    errors = [r["error"] for r in results.values() if r.get("error")] or ([] if results else [str(answer)])
    empty = [ref for ref, r in results.items() if not any(f["data"]["values"] and f["data"]["values"][0] for f in r.get("frames", []))]
    where = f"{board['uid']}: {panel['title']}"
    if errors:
        return "ERRO", where, errors[0][:200]
    return ("vazio", where, " ".join(empty)) if empty else ("ok", where, "")


def main():
    boards = [json.loads(p.read_text()) for p in sorted((Path(__file__).parent / "dashboards").glob("*.json"))]
    boards = [b for b in boards if len(sys.argv) == 1 or b["uid"] in sys.argv[1:]]
    missing = [b["uid"] for b in boards if "dashboard" not in call(f"/api/dashboards/uid/{b['uid']}")]
    if missing:
        sys.exit(f"Painéis que o Grafana não carregou: {missing}")
    with ThreadPoolExecutor(8) as pool:
        results = [r for r in pool.map(lambda pair: check(*pair), [(b, p) for b in boards for p in b["panels"]]) if r]
    for state, where, detail in results:
        if state != "ok":
            print(f"{state:5}  {where}  {detail}")
    count = lambda state: sum(r[0] == state for r in results)
    print(f"\n{len(boards)} painéis carregados; consultas: {count('ok')} com dados, {count('vazio')} vazias, {count('ERRO')} com erro.")
    sys.exit(1 if count("ERRO") else 0)


if __name__ == "__main__":
    main()
