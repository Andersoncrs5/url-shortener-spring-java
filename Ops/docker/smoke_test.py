#!/usr/bin/env python3
"""Percorre o caminho completo com a pilha no ar: escrita -> TiCDC -> Kafka -> leitura, e o e-mail de boas-vindas.

    docker compose up -d --build && ./smoke_test.py
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

WRITE = os.environ.get("WRITE_URL", "http://localhost:8080")
READ = os.environ.get("READ_URL", "http://localhost:8888")
MAIL = os.environ.get("MAIL_URL", "http://localhost:8025")
WAIT = 60

checks = 0


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


http = urllib.request.build_opener(NoRedirect)


def call(method, url, body=None, token=None, **headers):
    request = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body is not None else None)
    request.add_header("Content-Type", "application/json")
    request.add_header("X-Idempotency-Key", str(uuid.uuid4()))
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    for name, value in headers.items():
        request.add_header(name.replace("_", "-"), value)
    try:
        response = http.open(request, timeout=20)
    except urllib.error.HTTPError as error:
        response = error
    text = response.read().decode()
    try:
        content = json.loads(text) if text else None
    except ValueError:
        content = text
    return response.status, content, response.headers


def check(name, condition, detail=""):
    global checks
    if not condition:
        sys.exit(f"FALHOU  {name}  {detail}")
    checks += 1
    print(f"ok  {name}")


def eventually(name, probe):
    deadline = time.time() + WAIT
    while True:
        result = probe()
        if result or time.time() > deadline:
            check(name, result, f"não aconteceu em {WAIT}s")
            return result
        time.sleep(0.5)


def created(result, name):
    status, body, _ = result
    check(name, status == 201, f"{status} {body}")
    return body["data"]


def env():
    file = Path(__file__).with_name(".env")
    return dict(line.split("=", 1) for line in file.read_text().splitlines() if "=" in line and not line.startswith("#"))


def new_user(label):
    suffix = uuid.uuid4().hex[:10]
    user = {"name": f"{label}-{suffix}", "email": f"{label}-{suffix}@example.com", "password": "Senha-forte-123"}
    data = created(call("POST", f"{WRITE}/v1/auth/register", user), f"cadastro de {label}")
    return {**user, "token": data["token"]}


def status_of(short_code, **headers):
    return call("GET", f"{READ}/{short_code}", **headers)[0]


def main():
    ana, bia = new_user("ana"), new_user("bia")

    eventually("e-mail de boas-vindas entregue",
               lambda: call("GET", f"{MAIL}/api/v1/search?query=to:{ana['email']}")[1]["messages_count"] == 1)

    url = created(call("POST", f"{WRITE}/v1/url", {"originalUrl": "https://example.com/ana", "title": "Página da Ana", "accessType": "PUBLIC"}, ana["token"]), "URL criada")
    code, url_id = url["shortCode"], url["id"]
    eventually("URL chegou ao lado de leitura", lambda: status_of(code) == 302)
    location = call("GET", f"{READ}/{code}")[2]["Location"]
    check("302 aponta para o destino", location == "https://example.com/ana", location)

    # Papéis e dono
    mine = f"{READ}/v1/url/{url_id}"
    check("dona lê a própria URL", call("GET", mine, token=ana["token"])[0] == 200)
    check("outra pessoa não lê", call("GET", mine, token=bia["token"])[0] == 403)
    check("sem login não lê", call("GET", mine)[0] == 401)
    check("lista só o que é seu", call("GET", f"{READ}/v1/url", token=bia["token"])[1]["totalElements"] == 0)
    check("usuário comum não lista usuários", call("GET", f"{READ}/v1/user", token=ana["token"])[0] == 403)
    check("outra pessoa não apaga", call("DELETE", f"{WRITE}/v1/url/{url_id}", token=bia["token"])[0] == 403)

    secrets = env()
    admin = {"email": secrets["SUPER_ADMIN_EMAIL"], "password": secrets["SUPER_ADMIN_PASSWORD"]}
    status, body, _ = call("POST", f"{WRITE}/v1/auth/login", admin)
    check("administrador entra", status == 200, body)
    admin_token = body["data"]["token"]
    eventually("papel do administrador chegou ao lado de leitura",
               lambda: call("GET", f"{READ}/v1/user", token=admin_token)[0] == 200)

    # Regras
    rules = f"{WRITE}/v1/url-access-rule"
    rule = created(call("POST", rules, {"urlId": url_id, "type": "USER_AGENT_BLOCK", "ruleValue": "curl"}, ana["token"]), "regra de navegador")
    eventually("regra de navegador bloqueia", lambda: status_of(code, User_Agent="curl/8.0") == 403)
    check("outro navegador passa", status_of(code, User_Agent="Mozilla/5.0 Firefox/120") == 302)
    check("regra removida", call("DELETE", f"{rules}/{rule['id']}", token=ana["token"])[0] == 200)
    eventually("sem a regra, volta a abrir", lambda: status_of(code, User_Agent="curl/8.0") == 302)

    created(call("POST", f"{WRITE}/v1/url-redirect-rule", {
        "urlId": url_id, "os": "ANDROID", "matchType": "EXACT", "redirectUrl": "https://example.com/android", "priority": 5, "active": True,
    }, ana["token"]), "regra de destino por sistema")
    eventually("Android vai para outro destino",
               lambda: call("GET", f"{READ}/{code}", User_Agent="Mozilla/5.0 (Linux; Android 15)")[2]["Location"] == "https://example.com/android")

    created(call("POST", rules, {"urlId": url_id, "type": "PASSWORD", "ruleValue": "abre-te"}, ana["token"]), "regra de senha")
    eventually("senha é exigida", lambda: status_of(code) == 401)
    check("senha certa abre", status_of(code, X_Url_Password="abre-te") == 302)

    # Etiqueta
    tag = created(call("POST", f"{WRITE}/v1/url-tag", {"name": "campanha", "slug": f"c-{uuid.uuid4().hex[:8]}", "color": "#112233", "active": True}, ana["token"]), "etiqueta criada")
    created(call("POST", f"{WRITE}/v1/url-tag-link", {"urlId": url_id, "tagId": tag["id"], "sortOrder": 1, "primaryTag": True}, ana["token"]), "etiqueta ligada à URL")
    eventually("filtro por etiqueta encontra a URL",
               lambda: call("GET", f"{READ}/v1/url?tags=campanha&search=ana", token=ana["token"])[1]["totalElements"] == 1)

    check("URL apagada", call("DELETE", f"{WRITE}/v1/url/{url_id}", token=ana["token"])[0] == 200)
    eventually("link apagado deixa de abrir", lambda: status_of(code) in (404, 410))

    status, body, _ = call("GET", f"{READ}/v1/dead-letter-event", token=admin_token)
    check("nenhuma mudança foi para a DLQ", body["totalElements"] == 0, body)
    print(f"\n{checks} verificações passaram.")


if __name__ == "__main__":
    main()
