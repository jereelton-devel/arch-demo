#!/usr/bin/env python3
"""Gera a collection Postman a partir da collection Bruno (fonte da verdade).

Origem : resources/support/bruno/arch-demo  (pastas NN Nome/, folder.bru, *.bru, environments/local.bru)
Destino: resources/support/postman/arch-demo.postman_collection.json

Fluxo: edite/crie os .bru (no Bruno ou no editor) e rode
    python3 resources/support/scripts/generate-collections.py

Os scripts Bruno sao traduzidos para Postman por padroes conhecidos (test/expect/res/bru.setVar). Um padrao
nao suportado interrompe a geracao com erro, para nao produzir uma collection Postman incorreta.
"""
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
BRUNO_DIR = os.path.join(ROOT, "resources", "support", "bruno", "arch-demo")
POSTMAN_FILE = os.path.join(ROOT, "resources", "support", "postman", "arch-demo.postman_collection.json")

DESCRIPTION = (
    "Gerada por resources/support/scripts/generate-collections.py a partir da collection Bruno. "
    "Execute as pastas em ordem (Run collection): o Get Token salva o accessToken e cada pasta usa as variaveis "
    "salvas pelas anteriores. Fluxo de vendas (spec 003): 07 a 14 (reserva, tipos de ingresso, confirmacao, compra "
    "com cartao, pagamento recusado, acesso do parceiro, PIX e eventos do parceiro); 15 limpa os dados."
)

# id fixo: reimportar no Postman atualiza a mesma collection
POSTMAN_ID = "1dc2e286-2531-5322-857f-95f13deab93d"

BLOCK_RE = re.compile(r"^([a-z][a-z:-]*) \{\n(.*?)^\}", re.S | re.M)
METHODS = ("get", "post", "put", "patch", "delete")


def parse_bru(path):
    with open(path, encoding="utf-8") as fh:
        text = fh.read().replace("\r\n", "\n")
    return {name: body for name, body in BLOCK_RE.findall(text)}


def dedent(body):
    return [line[2:] if line.startswith("  ") else line for line in body.rstrip("\n").split("\n")]


def key_values(body):
    pairs = []
    for line in dedent(body):
        if not line.strip() or line.lstrip().startswith("~"):
            continue  # vazio ou desabilitado no Bruno
        key, _, value = line.partition(":")
        pairs.append((key.strip(), value.strip()))
    return pairs


SET_VAR_RE = re.compile(r'bru\.setVar\("([^"]+)"')


def translate_tests(lines, path):
    out = []
    for line in lines:
        indent = line[: len(line) - len(line.lstrip())]
        code = line.strip()
        m_status = re.fullmatch(r"expect\(res\.status\)\.to\.equal\((\d+)\);", code)
        m_body = re.fullmatch(r"expect\(res\.body(.*)\)\.to\.equal\((.+)\);", code)
        if code.startswith("test("):
            out.append(indent + "pm." + code)
        elif m_status:
            out.append(indent + "pm.response.to.have.status(%s);" % m_status.group(1))
        elif m_body:
            out.append(indent + "pm.expect(pm.response.json()%s).to.eql(%s);"
                       % (m_body.group(1), translate_expression(m_body.group(2))))
        elif code in ("});", "}"):
            out.append(line)
        elif code.startswith("expect(") and code.endswith(");") and not re.search(r"\bbru\.(?!getVar\()", code):
            # assert generico: res.body/res.status, bru.getVar e .to.equal/.to.not.equal
            out.append(indent + "pm." + translate_expression(code)
                       .replace(".to.not.equal(", ".to.not.eql(").replace(".to.equal(", ".to.eql("))
        else:
            sys.exit("padrao de teste nao suportado em %s: %s" % (path, code))
    return out


def translate_expression(code):
    return (code.replace("res.body", "pm.response.json()").replace("res.status", "pm.response.code")
            .replace("bru.getVar(", "pm.collectionVariables.get("))


SLEEP_RE = re.compile(r"^(\s*)await bru\.sleep\((\d+)\);$")


def translate_post_response(lines, path):
    out = []
    guarded = any(l.strip() == "if (res.status >= 200 && res.status < 300) {" for l in lines)
    if not guarded and any("res.body" in l for l in lines):
        out.append("const body = pm.response.json();")
    for line in lines:
        indent = line[: len(line) - len(line.lstrip())]
        code = line.strip()
        if code == "if (res.status >= 200 && res.status < 300) {":
            out.append(indent + "if (pm.response.code >= 200 && pm.response.code < 300) {")
            out.append(indent + "  const body = pm.response.json();")
            continue
        if "res." in code.replace("res.body", "") or re.search(r"\bbru\.(?!setVar|getVar)", code):
            sys.exit("padrao de script nao suportado em %s: %s" % (path, code))
        out.append(line.replace("res.body", "body").replace("bru.setVar(", "pm.collectionVariables.set(")
                   .replace("bru.getVar(", "pm.collectionVariables.get("))
    return out


def translate_pre_request(lines, path):
    out = []
    for line in lines:
        sleep = SLEEP_RE.match(line)
        if sleep:
            # espera eventos assincronos (webhooks, liquidacao do PIX); o Postman aguarda o timer antes de enviar
            out.append("%ssetTimeout(function () {}, %s);" % sleep.groups())
            continue
        if re.search(r"\bres\.|\bbru\.(?!setVar)", line):
            sys.exit("padrao de pre-request nao suportado em %s: %s" % (path, line.strip()))
        out.append(line.replace("bru.setVar(", "pm.collectionVariables.set("))
    return out


def build_url(raw, query):
    base, _, _ = raw.partition("?")
    host, _, rest = base.partition("/")
    url = {"raw": raw, "host": [host], "path": [p for p in rest.split("/") if p]}
    if query:
        url["raw"] = base + "?" + "&".join("%s=%s" % kv for kv in query)
        url["query"] = [{"key": k, "value": v} for k, v in query]
    return url


def build_request(path, collected_vars):
    blocks = parse_bru(path)
    method = next((m for m in METHODS if m in blocks), None)
    if method is None:
        sys.exit("metodo HTTP nao encontrado em %s" % path)
    http = dict(key_values(blocks[method]))
    meta = dict(key_values(blocks["meta"]))

    events = []
    if "script:pre-request" in blocks:
        exec_lines = translate_pre_request(dedent(blocks["script:pre-request"]), path)
        events.append({"listen": "prerequest", "script": {"type": "text/javascript", "exec": exec_lines}})
    test_lines = []
    if "tests" in blocks:
        test_lines += translate_tests(dedent(blocks["tests"]), path)
    if "script:post-response" in blocks:
        test_lines += translate_post_response(dedent(blocks["script:post-response"]), path)
    if test_lines:
        events.append({"listen": "test", "script": {"type": "text/javascript", "exec": test_lines}})
    for name, body in blocks.items():
        if name.startswith("script:"):
            collected_vars.extend(SET_VAR_RE.findall(body))

    headers = [{"key": k, "value": v, "type": "text"} for k, v in key_values(blocks.get("headers", ""))]
    body_mode = http.get("body", "none")
    if body_mode == "json":
        headers.append({"key": "Content-Type", "value": "application/json", "type": "text"})

    query = key_values(blocks.get("params:query", ""))
    request = {"method": method.upper(), "header": headers, "url": build_url(http["url"], query)}
    if "docs" in blocks:
        request["description"] = "\n".join(dedent(blocks["docs"])).strip()

    auth = http.get("auth", "none")
    if auth == "bearer":
        token = dict(key_values(blocks["auth:bearer"]))["token"]
        request["auth"] = {"type": "bearer", "bearer": [{"key": "token", "value": token, "type": "string"}]}
    elif auth == "basic":
        creds = dict(key_values(blocks["auth:basic"]))
        request["auth"] = {"type": "basic", "basic": [
            {"key": "username", "value": creds["username"], "type": "string"},
            {"key": "password", "value": creds["password"], "type": "string"},
        ]}
    elif auth not in ("none", "inherit"):
        sys.exit("auth nao suportado em %s: %s" % (path, auth))

    if body_mode == "json":
        request["body"] = {"mode": "raw", "raw": "\n".join(dedent(blocks["body:json"])).strip(),
                           "options": {"raw": {"language": "json"}}}
    elif body_mode == "formUrlEncoded":
        request["body"] = {"mode": "urlencoded", "urlencoded": [
            {"key": k, "value": v, "type": "text"} for k, v in key_values(blocks["body:form-urlencoded"])]}
    elif body_mode != "none":
        sys.exit("body nao suportado em %s: %s" % (path, body_mode))

    item = {"name": meta["name"]}
    if events:
        item["event"] = events
    item["request"] = request
    item["response"] = []
    return int(meta.get("seq", 0)), item


def main():
    env_vars = key_values(parse_bru(os.path.join(BRUNO_DIR, "environments", "local.bru"))["vars"])
    collected = []
    folders = []
    for entry in sorted(os.listdir(BRUNO_DIR)):
        folder_path = os.path.join(BRUNO_DIR, entry)
        if not os.path.isdir(folder_path) or entry == "environments":
            continue
        folder_meta_path = os.path.join(folder_path, "folder.bru")
        folder_meta = dict(key_values(parse_bru(folder_meta_path)["meta"])) if os.path.exists(folder_meta_path) else {}
        requests = [build_request(os.path.join(folder_path, f), collected)
                    for f in os.listdir(folder_path) if f.endswith(".bru") and f != "folder.bru"]
        requests.sort(key=lambda r: (r[0], r[1]["name"]))
        folders.append((int(folder_meta.get("seq", 0)), entry,
                        {"name": folder_meta.get("name", entry), "item": [r[1] for r in requests]}))
    folders.sort(key=lambda f: (f[0], f[1]))

    variables = [{"key": k, "value": v} for k, v in env_vars]
    known = {k for k, _ in env_vars}
    for name in collected:
        if name not in known:
            variables.append({"key": name, "value": ""})
            known.add(name)

    collection = {
        "info": {
            "_postman_id": POSTMAN_ID,
            "name": "ARCH DEMO",
            "description": DESCRIPTION,
            "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json",
        },
        "item": [f[2] for f in folders],
        "variable": variables,
    }
    with open(POSTMAN_FILE, "w", encoding="utf-8") as fh:
        json.dump(collection, fh, indent=1, ensure_ascii=False)
        fh.write("\n")
    total = sum(len(f[2]["item"]) for f in folders)
    print("Postman: %s (%d pastas, %d requisicoes)" % (os.path.relpath(POSTMAN_FILE, ROOT), len(folders), total))


if __name__ == "__main__":
    main()
