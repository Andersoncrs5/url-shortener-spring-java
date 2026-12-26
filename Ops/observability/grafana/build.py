#!/usr/bin/env python3
"""Gera os painéis e os alertas do Grafana.

    ./build.py            escreve dashboards/*.json e provisioning/alerting/rules.yml
    ./build.py --check    falha se os arquivos estiverem diferentes do que este script gera

Os rótulos `job` (métricas de cada serviço) e `service` (containers) são os mesmos no compose e no Kubernetes,
então os mesmos painéis servem aos dois.

As consultas usam funções do VictoriaMetrics: topk_avg escolhe as maiores séries do período inteiro (topk escolhe a cada
ponto e passa do limite) e changes_prometheus não conta o surgimento da série como mudança.
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).parent

BLUE, ORANGE, AQUA, YELLOW, MAGENTA, GREEN, VIOLET, RED = SERIES = [
    "#338ced", "#e76624", "#00a888", "#d28e05", "#e24d8b", "#0aac23", "#9887ef", "#eb6263"]
# Reservadas para estado; nunca identificam uma série.
GOOD, WARNING, CRITICAL = "#0aac23", "#fbb315", "#dc3c3d"

# Cada serviço tem a mesma cor em todos os painéis.
ENTITIES = {"write-api": BLUE, "demo": BLUE, "read-api": ORANGE, "api": ORANGE, "notify-api": AQUA, "notify": AQUA, "tikv": YELLOW,
            "tidb-server": MAGENTA, "tiflash": VIOLET, "redpanda": GREEN, "mongodb": RED}

PROMETHEUS = {"type": "prometheus", "uid": "prometheus"}
LOKI = {"type": "loki", "uid": "loki"}
TEMPO = {"type": "tempo", "uid": "tempo"}
TIDB = {"type": "mysql", "uid": "tidb"}

R = "[$__rate_interval]"


# ------------------------------------------------------------------ peças

def prom(expr, legend="", ref="A", instant=False, fmt="time_series"):
    return {"refId": ref, "datasource": PROMETHEUS, "expr": expr, "legendFormat": legend or "__auto",
            "instant": instant, "range": not instant, "format": fmt}


def steps(*limits):
    """steps(5, 10): verde, amarelo a partir de 5, vermelho a partir de 10."""
    colors = [WARNING, CRITICAL] if len(limits) == 2 else [CRITICAL]
    return {"mode": "absolute", "steps": [{"color": GOOD, "value": None}] + [{"color": c, "value": v} for c, v in zip(colors, limits)]}


def at_least(limit):
    return {"mode": "absolute", "steps": [{"color": CRITICAL, "value": None}, {"color": GOOD, "value": limit}]}


PLAIN = {"mode": "absolute", "steps": [{"color": BLUE, "value": None}]}


def row(title):
    return {"type": "row", "title": title, "collapsed": False, "_size": (24, 1)}


def stat(title, expr, unit="short", limits=None, about="", width=4, mappings=None, decimals=None):
    return {
        "type": "stat", "title": title, "description": about, "datasource": PROMETHEUS, "_size": (width, 4),
        "targets": [prom(expr, instant=True)],
        "fieldConfig": {"defaults": {"unit": unit, "decimals": decimals, "thresholds": limits or PLAIN,
                                     "color": {"mode": "thresholds"}, "mappings": mappings or [], "noValue": "sem dados"}, "overrides": []},
        "options": {"reduceOptions": {"calcs": ["lastNotNull"]}, "colorMode": "value" if limits else "none", "graphMode": "none",
                    "justifyMode": "center", "textMode": "value"},
    }


def paint(name, color):
    return {"matcher": {"id": "byName", "options": name}, "properties": [{"id": "color", "value": {"mode": "fixed", "fixedColor": color}}]}


def none_yet(label, text="nenhuma"):
    """Linha em zero com nome, para contador que só existe depois da primeira falha."""
    return f'label_replace(vector(0), "{label}", "{text}", "", "")'


def lines(title, queries, unit="short", about="", width=8, stacked=False, limit=None, top=None, height=8):
    """queries: (expressão, legenda). Legenda fixa ganha a cor da ordem; serviço ganha a cor dele."""
    targets, overrides = [], []
    for index, (expr, legend) in enumerate(queries):
        targets.append(prom(expr, legend, chr(65 + index)))
        if "{{" not in legend:
            overrides.append(paint(legend, SERIES[index % 8]))
        elif legend in ("{{service}}", "{{job}}", "{{group_id}}"):
            overrides += [paint(name, color) for name, color in ENTITIES.items()]
    several = len(queries) > 1 or "{{" in queries[0][1]
    defaults = {
        "unit": unit, "min": 0, "color": {"mode": "palette-classic"},
        "custom": {"axisSoftMax": {"s": 0.1, "ops": 0.1, "reqps": 0.1}.get(unit, 1), "drawStyle": "line", "lineWidth": 2, "fillOpacity": 25 if stacked else 0, "showPoints": "never", "spanNulls": 60000,
                   "stacking": {"mode": "normal" if stacked else "none", "group": "A"}, "thresholdsStyle": {"mode": "off"}},
    }
    if limit is not None:
        defaults["thresholds"] = {"mode": "absolute", "steps": [{"color": "transparent", "value": None}, {"color": CRITICAL, "value": limit}]}
        defaults["custom"]["thresholdsStyle"] = {"mode": "dashed"}
    return {
        "type": "timeseries", "title": title, "description": about, "datasource": PROMETHEUS, "_size": (width, height),
        "targets": targets, "fieldConfig": {"defaults": defaults, "overrides": overrides},
        "options": {"legend": {"showLegend": several, "displayMode": "list", "placement": "bottom"},
                    "tooltip": {"mode": "multi", "sort": "desc"}},
    }


def bars(title, target, unit="short", about="", width=8, height=8, datasource=PROMETHEUS):
    """Comparação entre categorias no período; uma cor só, o nome está no eixo."""
    return {
        "type": "bargauge", "title": title, "description": about, "datasource": datasource, "_size": (width, height), "targets": [target],
        "fieldConfig": {"defaults": {"unit": unit, "min": 0, "thresholds": PLAIN, "color": {"mode": "thresholds"}, "noValue": "sem dados"}, "overrides": []},
        "options": {"orientation": "horizontal", "displayMode": "basic", "showUnfilled": False, "valueMode": "text", "sizing": "manual", "minVizHeight": 14, "maxVizHeight": 20,
                    "text": {"titleSize": 14, "valueSize": 14}, "namePlacement": "left",
                    "reduceOptions": {"calcs": ["lastNotNull"], "values": datasource is TIDB}},
    }


def table(title, columns, about="", width=24, height=10, sort=None):
    """columns: (nome, expressão, unidade, limites). A primeira expressão define as linhas pelo rótulo `service`/`job`."""
    key = columns[0][1]
    targets = [prom(expr, ref=chr(65 + i), instant=True, fmt="table") for i, (_, expr, _, _) in enumerate(columns[1:])]
    rename = {f"Value #{chr(65 + i)}": name for i, (name, *_) in enumerate(columns[1:])}
    overrides = []
    for name, _, unit, limits in columns[1:]:
        properties = [{"id": "unit", "value": unit}, {"id": "decimals", "value": {"short": 0, "none": 2}.get(unit, 1)}]
        if limits:
            properties += [{"id": "thresholds", "value": limits}, {"id": "color", "value": {"mode": "thresholds"}},
                           {"id": "custom.cellOptions", "value": {"type": "color-text"}}]
        overrides.append({"matcher": {"id": "byName", "options": name}, "properties": properties})
    return {
        "type": "table", "title": title, "description": about, "datasource": PROMETHEUS, "_size": (width, height), "targets": targets,
        "transformations": [{"id": "joinByField", "options": {"byField": key, "mode": "outer"}},
                            {"id": "filterFieldsByName", "options": {"include": {"names": [key, *rename]}}},
                            {"id": "organize", "options": {"renameByName": {key: columns[0][0], **rename}}}],
        "fieldConfig": {"defaults": {"custom": {"align": "auto", "filterable": True}}, "overrides": overrides},
        "options": {"showHeader": True, "cellHeight": "sm", "sortBy": [{"displayName": sort or columns[1][0], "desc": True}]},
    }


def sql(title, query, kind, about="", unit="short", width=8, height=8):
    target = {"refId": "A", "datasource": TIDB, "rawSql": query, "rawQuery": True, "editorMode": "code",
              "format": "time_series" if kind == "lines" else "table"}
    if kind == "stat":
        panel = stat(title, "", unit, about=about, width=width)
    elif kind == "bars":
        panel = bars(title, target, unit, about, width, height, TIDB)
    else:
        panel = lines(title, [("", "{{x}}")], unit, about, width, height=height)
        # Contagem por intervalo é barra; linha sugeriria valores entre um intervalo e outro.
        panel["fieldConfig"]["defaults"]["custom"].update(drawStyle="bars", fillOpacity=80, lineWidth=0, stacking={"mode": "normal", "group": "A"})
        panel["fieldConfig"]["defaults"]["color"] = {"mode": "fixed", "fixedColor": BLUE}
        panel["options"]["legend"]["showLegend"] = False
    return {**panel, "datasource": TIDB, "targets": [target]}


def logs(title, query, width=24, height=9):
    return {"type": "logs", "title": title, "datasource": LOKI, "_size": (width, height),
            "description": "Abra uma linha para ver o trace da mesma requisição.",
            "targets": [{"refId": "A", "datasource": LOKI, "expr": query, "maxLines": 200}],
            "options": {"showTime": True, "wrapLogMessage": True, "enableLogDetails": True, "sortOrder": "Descending"}}


def traces(title, query, width=24, height=9):
    return {"type": "table", "title": title, "datasource": TEMPO, "_size": (width, height),
            "description": "Clique no identificador para abrir o trace.",
            "targets": [{"refId": "A", "datasource": TEMPO, "queryType": "traceql", "query": query, "limit": 20, "tableType": "traces"}],
            "fieldConfig": {"defaults": {}, "overrides": []}, "options": {"showHeader": True, "cellHeight": "sm"}}


def variable(name, label, query, multi=True):
    return {"type": "query", "name": name, "label": label, "datasource": PROMETHEUS, "query": {"query": query, "refId": "v"}, "definition": query,
            "refresh": 2, "sort": 1, "multi": multi, "includeAll": multi, "allValue": ".+" if multi else None,
            "current": {"text": "All", "value": "$__all"} if multi else {}}


def dashboard(uid, title, panels, variables=(), tags=(), hours=1):
    x = y = line = 0
    placed = []
    for number, panel in enumerate(panels, 1):
        width, height = panel.pop("_size")
        if x + width > 24:
            x, y, line = 0, y + line, 0
        placed.append({"id": number, "gridPos": {"x": x, "y": y, "w": width, "h": height}, **panel})
        x, line = x + width, max(line, height)
    return {
        "uid": uid, "title": title, "tags": ["url-shortener", *tags], "schemaVersion": 41, "version": 1, "editable": False, "refresh": "30s",
        "time": {"from": f"now-{hours}h", "to": "now"}, "timezone": "browser", "graphTooltip": 1, "templating": {"list": list(variables)},
        "links": [{"type": "dashboards", "title": "Painéis", "tags": ["url-shortener"], "asDropdown": True, "includeVars": False, "keepTime": True}],
        "panels": placed,
    }


UP = [{"type": "value", "options": {"0": {"text": "Fora", "color": CRITICAL}, "1": {"text": "No ar", "color": GOOD}}}]


def up(title, job, about=""):
    return stat(title, f'min(up{{job="{job}"}}) or vector(0)', limits=at_least(1), mappings=UP, about=about)


def container(service):
    """O container de um serviço, igual em todos os painéis dele."""
    return [
        row("Container"),
        lines("CPU", [(f'sum by (service) (rate(container_cpu_usage_seconds_total{{service=~"{service}"}}{R}))', "{{service}}")], "none", "Núcleos em uso.", 6),
        lines("Memória", [(f'sum by (service) (container_memory_working_set_bytes{{service=~"{service}"}})', "{{service}}")], "bytes",
              "O que conta para o limite do container.", 6),
        lines("Rede", [(f'sum(rate(container_network_receive_bytes_total{{service=~"{service}"}}{R}))', "recebido"),
                       (f'sum(rate(container_network_transmit_bytes_total{{service=~"{service}"}}{R}))', "enviado")], "Bps", width=6),
        lines("Reinícios na última hora", [(f'sum by (service) (changes_prometheus(container_start_time_seconds{{service=~"{service}"}}[1h]))', "{{service}}")], width=6),
    ]


# ------------------------------------------------------------------ painéis

APIS = 'job=~"write-api|read-api|notify-api"'
LIMIT = 'max by (service) (container_spec_memory_limit_bytes{service!=""} > 0)'
DLQ = 'sum(increase(kminion_kafka_topic_high_water_mark_sum{topic_name=~".*dlq"}[1h]))'


def overview():
    return dashboard("overview", "Visão geral", [
        up("Escrita", "write-api"), up("Leitura", "read-api"), up("Avisos", "notify-api"),
        stat("Alvos fora do ar", f'count(up{{job!~"write-api|read-api|notify-api|jenkins"}} == 0) or vector(0)', limits=steps(1), about="Bancos, mensageria e observabilidade."),
        stat("DLQ na última hora", f"{DLQ} or vector(0)", limits=steps(1), decimals=0, about="Mudança ou aviso que falhou depois das tentativas."),
        stat("Alertas disparando", 'sum(grafana_alerting_alerts{state="alerting"}) or vector(0)', limits=steps(1)),
        row("Tráfego"),
        lines("Requisições por segundo", [(f"sum by (job) (rate(http_server_requests_seconds_count{{{APIS}}}{R}))", "{{job}}")], "reqps"),
        lines("Respostas com erro do servidor", [
            (f'100 * sum by (job) (rate(http_server_requests_seconds_count{{{APIS},status=~"5.."}}{R})) / sum by (job) (rate(http_server_requests_seconds_count{{{APIS}}}{R})) or 0 * sum by (job) (up{{{APIS}}})', "{{job}}")],
            "percent", "Alerta acima de 5%.", limit=5),
        lines("Tempo de resposta p95", [(f"histogram_quantile(0.95, sum by (job, le) (rate(http_server_requests_seconds_bucket{{{APIS}}}{R})))", "{{job}}")], "s", "95% das requisições terminam em até este tempo."),
        row("Da escrita à leitura"),
        lines("Atraso do TiCDC", [("max(ticdc_owner_checkpoint_ts_lag)", "pior tabela")], "s", "Tempo entre a gravação no TiDB e o envio ao Kafka."),
        lines("Atraso até o MongoDB p95", [("histogram_quantile(0.95, sum by (job, le) (rate(cdc_lag_seconds_bucket[5m])))", "{{job}}")], "s", "Da gravação no TiDB até a mudança valer no outro serviço."),
        lines("Mensagens esperando no Kafka", [("sum by (group_id) (kminion_kafka_consumer_group_topic_lag)", "{{group_id}}")]),
        row("Recursos"),
        table("Containers", [
            ("Serviço", "service"),
            ("CPU (núcleos)", 'sum by (service) (rate(container_cpu_usage_seconds_total{service!=""}[5m]))', "none", None),
            ("Memória", 'sum by (service) (container_memory_working_set_bytes{service!=""})', "bytes", None),
            ("Memória / limite", f'100 * max by (service) (container_memory_working_set_bytes{{service!=""}}) / {LIMIT}', "percent", steps(80, 90)),
            ("Reinícios, 1 h", 'sum by (service) (changes_prometheus(container_start_time_seconds{service!=""}[1h]))', "short", steps(1, 3)),
        ], sort="Memória / limite", width=16, height=12),
        lines("Máquina", [('100 * (1 - avg(rate(node_cpu_seconds_total{mode="idle"}' + R + ')))', "CPU"),
                          ("100 * (1 - sum(node_memory_MemAvailable_bytes) / sum(node_memory_MemTotal_bytes))", "memória"),
                          ('100 * (1 - min(node_filesystem_avail_bytes{fstype=~"ext4|xfs|btrfs"} / node_filesystem_size_bytes{fstype=~"ext4|xfs|btrfs"}))', "disco mais cheio")],
              "percent", height=12),
        row("Erros recentes"),
        logs("Erros dos três serviços", '{service_name=~"write-api|read-api|notify-api"} | severity_text="ERROR"'),
    ])


def business():
    # O TiDB manda as consultas do usuário grafana para o TiFlash: ver Ops/docker/tidb/init/after-migrations.sh.
    total = lambda q: f"SELECT COUNT(*) AS total FROM {q}"
    visits = 'short_url_visits_total'
    return dashboard("business", "Negócio", [
        sql("Usuários", total("url_shortener.users u"), "stat", width=4),
        sql("Links ativos", total("url_shortener.urls u WHERE u.status = 'ACTIVE'"), "stat", width=4),
        sql("Links criados no período", total("url_shortener.urls u WHERE $__timeFilter(u.created_at)"), "stat", width=4),
        stat("Aberturas no período", f'sum(increase({visits}{{outcome="redirected"}}[$__range]))', decimals=0),
        stat("Bloqueadas", f'sum(increase({visits}{{outcome="blocked"}}[$__range]))', decimals=0, about="Por regra, senha, validade ou link desativado."),
        stat("Links não encontrados", f'sum(increase({visits}{{outcome="not_found"}}[$__range]))', decimals=0),
        row("Criação"),
        sql("Links criados", f"SELECT $__timeGroup(u.created_at, $__interval) AS time, COUNT(*) AS links FROM url_shortener.urls u WHERE $__timeFilter(u.created_at) GROUP BY 1 ORDER BY 1", "lines", "Consulta no TiFlash, sem pesar no banco das transações."),
        sql("Usuários novos", f"SELECT $__timeGroup(u.created_at, $__interval) AS time, COUNT(*) AS usuarios FROM url_shortener.users u WHERE $__timeFilter(u.created_at) GROUP BY 1 ORDER BY 1", "lines"),
        sql("Links por situação", f"SELECT u.status, COUNT(*) AS total FROM url_shortener.urls u GROUP BY u.status ORDER BY total DESC", "bars"),
        row("Uso"),
        lines("Aberturas por resultado", [(f'sum(rate({visits}{{outcome="redirected"}}{R})) or vector(0)', "abriu"),
                                          (f'sum(rate({visits}{{outcome="blocked"}}{R})) or vector(0)', "bloqueado"),
                                          (f'sum(rate({visits}{{outcome="not_found"}}{R})) or vector(0)', "não encontrado")], "ops", width=12),
        bars("Motivo do bloqueio no período", prom(f'sort_desc(sum by (reason) (increase({visits}{{outcome="blocked"}}[$__range])))', "{{reason}}", instant=True), width=12),
        bars("Navegador", prom(f'sort_desc(sum by (browser) (increase({visits}{{outcome="redirected"}}[$__range])))', "{{browser}}", instant=True), width=12),
        bars("Sistema operacional", prom(f'sort_desc(sum by (os) (increase({visits}{{outcome="redirected"}}[$__range])))', "{{os}}", instant=True), width=12),
        row("Contas e avisos"),
        lines("Contas", [(f"sum(rate(auth_register_success_total{R}))", "cadastros"), (f"sum(rate(auth_login_success_total{R}))", "entradas")], "ops", width=12),
        lines("E-mails", [(f'sum(rate(notifications_emails_total{{outcome="sent"}}{R})) or vector(0)', "enviados"),
                          (f'sum(rate(notifications_emails_total{{outcome="failed"}}{R})) or vector(0)', "com falha")], "ops", width=12),
    ], hours=6)


def containers():
    chosen = 'service=~"$service",service!=""'
    each = lambda metric, by="service": f"topk_avg(8, sum by ({by}) ({metric}))"
    return dashboard("containers", "Containers", [
        table("Situação", [
            ("Serviço", "service"),
            ("CPU (núcleos)", f"sum by (service) (rate(container_cpu_usage_seconds_total{{{chosen}}}[5m]))", "none", None),
            ("Memória", f"sum by (service) (container_memory_working_set_bytes{{{chosen}}})", "bytes", None),
            ("Limite", LIMIT.replace('service!=""', chosen), "bytes", None),
            ("Memória / limite", f"100 * max by (service) (container_memory_working_set_bytes{{{chosen}}}) / {LIMIT}", "percent", steps(80, 90)),
            ("Rede recebida", f"sum by (service) (rate(container_network_receive_bytes_total{{{chosen}}}[5m]))", "Bps", None),
            ("Rede enviada", f"sum by (service) (rate(container_network_transmit_bytes_total{{{chosen}}}[5m]))", "Bps", None),
            ("Reinícios, 1 h", f"sum by (service) (changes_prometheus(container_start_time_seconds{{{chosen}}}[1h]))", "short", steps(1, 3)),
            ("Sem memória, 1 h", f"sum by (service) (increase(container_oom_events_total{{{chosen}}}[1h]))", "short", steps(1)),
        ], sort="Memória", height=16),
        row("Os oito que mais usam, entre os escolhidos"),
        lines("CPU", [(each(f"rate(container_cpu_usage_seconds_total{{{chosen}}}{R}"  + ")"), "{{service}}")], "none", "Núcleos em uso.", 12),
        lines("Memória", [(each(f"container_memory_working_set_bytes{{{chosen}}}"), "{{service}}")], "bytes", width=12),
        lines("Rede recebida", [(each(f"rate(container_network_receive_bytes_total{{{chosen}}}{R})"), "{{service}}")], "Bps"),
        lines("Rede enviada", [(each(f"rate(container_network_transmit_bytes_total{{{chosen}}}{R})"), "{{service}}")], "Bps"),
        lines("Espera por disco", [(each(f"rate(container_pressure_io_waiting_seconds_total{{{chosen}}}{R})"), "{{service}}")], "s", "Segundos de espera a cada segundo. Precisa de cgroup v2; no v1 fica em zero."),
        lines("Espera por CPU", [(each(f"rate(container_pressure_cpu_waiting_seconds_total{{{chosen}}}{R})"), "{{service}}")], "s", "Segundos de espera a cada segundo. Precisa de cgroup v2; no v1 fica em zero.", 24),
        row("Logs"),
        logs("Logs dos containers escolhidos", '{service_name=~"$service"}'),
    ], [variable("service", "Serviço", 'label_values(container_memory_working_set_bytes{service!=""}, service)')])


def api(uid, title, job, service, specific):
    me = f'job="{job}"'
    http = "http_server_requests_seconds"
    real = f'{me},uri!~"/actuator.*"'
    return dashboard(uid, title, [
        up("Situação", job),
        *([
            stat("Enviados em 24 h", 'sum(increase(notifications_emails_total{outcome="sent"}[24h])) or vector(0)', decimals=0),
            stat("Com falha em 24 h", 'sum(increase(notifications_emails_total{outcome="failed"}[24h])) or vector(0)', limits=steps(1), decimals=0),
            stat("Mensagens esperando", 'sum(kminion_kafka_consumer_group_topic_lag{group_id="notify-api"})', limits=steps(100, 1000), decimals=0),
        ] if job == "notify-api" else [
            stat("Requisições/s", f"sum(rate({http}_count{{{me}}}[5m]))", "reqps", decimals=1),
            stat("Erros do servidor", f'100 * (sum(rate({http}_count{{{me},status=~"5.."}}[5m])) or vector(0)) / (sum(rate({http}_count{{{me}}}[5m])) > 0) or vector(0)', "percent", steps(1, 5), decimals=2),
            stat("Tempo de resposta p95", f"histogram_quantile(0.95, sum by (le) (rate({http}_bucket{{{me}}}[5m])))", "s", steps(0.5, 1)),
        ]),
        stat("Memória do heap", f'100 * sum(jvm_memory_used_bytes{{{me},area="heap"}}) / sum(jvm_memory_max_bytes{{{me},area="heap"}} > 0)', "percent", steps(80, 90), decimals=0),
        stat("No ar há", f"time() - max(process_start_time_seconds{{{me}}})", "s"),
        *([] if job == "notify-api" else [
            row("Requisições"),
            lines("Por resposta", [(f'sum by (status) (rate({http}_count{{{real}}}{R}))', "{{status}}")], "reqps"),
            lines("Tempo de resposta", [(f"histogram_quantile({q}, sum by (le) (rate({http}_bucket{{{real}}}{R})))", f"p{int(q * 100)}") for q in (0.5, 0.95, 0.99)], "s"),
            lines("Rotas mais lentas p95", [(f"topk_avg(5, histogram_quantile(0.95, sum by (uri, le) (rate({http}_bucket{{{real}}}{R}))))", "{{uri}}")], "s"),
        ]),
        *specific,
        row("JVM"),
        lines("Heap", [(f'sum(jvm_memory_used_bytes{{{me},area="heap"}})', "em uso"), (f'sum(jvm_memory_committed_bytes{{{me},area="heap"}})', "reservado"),
                       (f'sum(jvm_memory_max_bytes{{{me},area="heap"}} > 0)', "máximo")], "bytes", width=6),
        lines("Pausa do coletor de lixo", [(f"max(jvm_gc_pause_seconds_max{{{me}}})", "maior pausa")], "s", width=6),
        lines("Threads", [(f"sum(jvm_threads_live_threads{{{me}}})", "vivas")], width=6),
        lines("CPU do processo", [(f"100 * max(process_cpu_usage{{{me}}})", "CPU")], "percent", width=6),
        *container(service),
        row("Logs e traces"),
        logs("Logs", f'{{service_name="{job}"}}', 12),
        traces("Traces mais recentes", f'{{ resource.service.name = "{job}" && kind = server }}' if job != "notify-api" else f'{{ resource.service.name = "{job}" && kind = consumer }}', 12),
    ], tags=["api"])


def usecases(job, exclude="resilience4j.*|job_.*"):
    """Todo caso de uso medido tem contagem, sucesso e duração com o mesmo prefixo."""
    names = f'__name__=~".+_calls_total",__name__!~"{exclude}",job="{job}"'
    return [
        row("Casos de uso"),
        bars("Execuções no período", prom(f'sort_desc(topk(12, label_replace(sum by (__name__) (increase({{{names}}}[$__range]) keep_metric_names), "caso", "$1", "__name__", "(.+)_calls_total")))', "{{caso}}", instant=True), width=8, height=10),
        lines("Tempo médio dos mais lentos", [(
            f'topk_avg(6, label_replace(sum by (__name__) (rate({{__name__=~".+_duration_seconds_sum",job="{job}"}}{R}) keep_metric_names), "caso", "$1", "__name__", "(.+)_duration_seconds_sum")'
            f' / on (caso) label_replace(sum by (__name__) (rate({{__name__=~".+_duration_seconds_count",job="{job}"}}{R}) keep_metric_names) > 0, "caso", "$1", "__name__", "(.+)_duration_seconds_count"))', "{{caso}}")],
            "s", width=8, height=10),
        lines("Recusas por segundo", [(
            f'topk_avg(6, label_replace(sum by (__name__) (rate({{__name__=~".+_duration_seconds_count",job="{job}",outcome="rejected"}}{R}) keep_metric_names), "caso", "$1", "__name__", "(.+)_duration_seconds_count"))', "{{caso}}")],
            "ops", "Pedido que a regra de negócio negou: sem permissão, dado repetido, limite atingido.", 8, height=10),
    ]


def pool(job):
    me = f'job="{job}"'
    return [
        lines("Conexões com o banco", [(f"sum(hikaricp_connections_active{{{me}}})", "em uso"), (f"sum(hikaricp_connections_idle{{{me}}})", "livres"),
                                       (f"sum(hikaricp_connections_pending{{{me}}})", "esperando")], about="Alguém esperando quer dizer que o conjunto está pequeno ou há consulta lenta."),
    ]


def write_api():
    return api("write-api", "Serviço de escrita", "write-api", "demo", [
        *usecases("write-api"),
        row("Banco e envio de eventos"),
        *pool("write-api"),
        lines("Eventos na outbox", [('sum by (status) (outbox_events{status!~"SENT|PUBLISHED"})', "{{status}}")], about="Gravados junto com a mudança e enviados depois ao Kafka. Devem voltar a zero."),
        lines("Disjuntores abertos", [('sum by (name) (resilience4j_circuitbreaker_state{job="write-api",state="open"})', "{{name}}")]),
    ])


def read_api():
    return api("read-api", "Serviço de leitura", "read-api", "api", [
        row("Links"),
        lines("Aberturas por resultado", [(f'sum(rate(short_url_visits_total{{outcome="redirected"}}{R})) or vector(0)', "abriu"),
                                          (f'sum(rate(short_url_visits_total{{outcome="blocked"}}{R})) or vector(0)', "bloqueado"),
                                          (f'sum(rate(short_url_visits_total{{outcome="not_found"}}{R})) or vector(0)', "não encontrado")], "ops"),
        lines("Tempo para resolver um link", [(f"sum(rate(url_resolve_duration_seconds_sum{R})) / sum(rate(url_resolve_duration_seconds_count{R}))", "média")], "s"),
        lines("Consultas ao MongoDB", [(f'sum by (command) (rate(mongodb_driver_commands_seconds_count{{job="read-api"}}{R}))', "{{command}}")], "ops"),
        row("Mudanças vindas da escrita"),
        lines("Aplicadas por tabela", [(f'sum by (table) (rate(cdc_lag_seconds_count{{job="read-api"}}{R}))', "{{table}}")], "ops"),
        lines("Atraso p95 por tabela", [('histogram_quantile(0.95, sum by (table, le) (rate(cdc_lag_seconds_bucket{job="read-api"}[5m])))', "{{table}}")], "s", "Da gravação no TiDB até valer na leitura."),
        lines("Mudanças que falharam na última hora", [('sum by (table) (increase(cdc_dead_letters_total{job="read-api"}[1h])) or ' + none_yet("table"), "{{table}}")], about="Ficam em /v1/dead-letter-event, de onde o administrador pode repetir."),
    ])


def notify_api():
    return api("notify-api", "Serviço de avisos", "notify-api", "notify|mailpit", [
        row("E-mails"),
        lines("Enviados por modelo", [(f'sum by (template) (rate(notifications_emails_total{{outcome="sent"}}{R}))', "{{template}}")], "ops"),
        lines("Falhas de envio", [(f'sum(rate(notifications_emails_total{{outcome="failed"}}{R})) or vector(0)', "falhas")], "ops"),
        lines("Guardados no Mailpit", [("sum(mailpit_messages)", "mensagens")], about="Caixa de teste. Em produção os e-mails vão para um servidor de verdade."),
        row("Filas e banco"),
        lines("Mensagens esperando", [('sum by (topic_name) (kminion_kafka_consumer_group_topic_lag{group_id="notify-api"})', "{{topic_name}}")]),
        lines("Mensagens que falharam na última hora", [('sum by (topic) (increase(notifications_dead_letters_total[1h])) or ' + none_yet("topic"), "{{topic}}")]),
        *pool("notify-api"),
    ])


def jvm():
    me = 'job=~"$job"'
    by = lambda metric: f"sum by (job) ({metric})"
    return dashboard("jvm", "JVM", [
        lines("Heap usado do máximo", [(f'100 * sum by (job) (jvm_memory_used_bytes{{{me},area="heap"}}) / sum by (job) (jvm_memory_max_bytes{{{me},area="heap"}} > 0)', "{{job}}")], "percent", limit=90),
        lines("Memória fora do heap", [(by(f'jvm_memory_used_bytes{{{me},area="nonheap"}}'), "{{job}}")], "bytes"),
        lines("CPU do processo", [(f"100 * max by (job) (process_cpu_usage{{{me}}})", "{{job}}")], "percent"),
        row("Coletor de lixo"),
        lines("Tempo gasto", [(f"100 * sum by (job) (rate(jvm_gc_pause_seconds_sum{{{me}}}{R}))", "{{job}}")], "percent", "Parte do tempo em que o serviço esteve parado para limpar memória."),
        lines("Maior pausa", [(f"max by (job) (jvm_gc_pause_seconds_max{{{me}}})", "{{job}}")], "s"),
        lines("Memória alocada", [(by(f"rate(jvm_gc_memory_allocated_bytes_total{{{me}}}{R})"), "{{job}}")], "Bps"),
        row("Threads e classes"),
        lines("Threads vivas", [(by(f"jvm_threads_live_threads{{{me}}}"), "{{job}}")]),
        lines("Threads por estado", [(f"sum by (state) (jvm_threads_states_threads{{{me}}})", "{{state}}")], stacked=True),
        lines("Classes carregadas", [(by(f"jvm_classes_loaded_classes{{{me}}}"), "{{job}}")]),
    ], [variable("job", "Serviço", "label_values(jvm_info, job)")], ["api"])


def tidb():
    return dashboard("tidb", "TiDB, TiKV e PD", [
        up("TiDB", "tidb"), up("TiKV", "tikv"), up("PD", "pd"),
        stat("Consultas por segundo", "sum(rate(tidb_server_query_total[5m]))", "ops", decimals=1),
        stat("Consulta p95", "histogram_quantile(0.95, sum by (le) (rate(tidb_server_handle_query_duration_seconds_bucket[5m])))", "s", steps(0.5, 1)),
        stat("Regiões com problema", 'sum(pd_regions_status{type=~"down-peer-region-count|pending-peer-region-count|offline-peer-region-count"}) or vector(0)', limits=steps(1), about="Pedaços de tabela sem uma cópia saudável."),
        row("TiDB: consultas"),
        lines("Consultas por tipo", [(f'sum by (type) (rate(tidb_server_query_total{{result="OK"}}{R})) > 0', "{{type}}")], "ops"),
        lines("Tempo de consulta", [(f"histogram_quantile({q}, sum by (le) (rate(tidb_server_handle_query_duration_seconds_bucket{R})))", f"p{int(q * 100)}") for q in (0.5, 0.95, 0.99)], "s"),
        lines("Consultas com erro", [(f'sum by (type) (rate(tidb_server_execute_error_total{R}))', "{{type}}")], "ops"),
        lines("Conexões", [("sum(tidb_server_connections)", "conexões")]),
        lines("Transações", [(f'sum by (type) (rate(tidb_session_transaction_duration_seconds_count{R})) > 0', "{{type}}")], "ops"),
        lines("Esperas do TiKV", [(f"sum by (type) (rate(tidb_tikvclient_backoff_seconds_count{R})) > 0", "{{type}}")], "ops", "Tentativas repetidas porque o TiKV estava ocupado ou mudando de líder."),
        row("TiKV: armazenamento"),
        lines("Espaço", [('sum(tikv_store_size_bytes{type="used"})', "usado"), ('sum(tikv_store_size_bytes{type="available"})', "livre")], "bytes"),
        lines("Operações por segundo", [(f'topk_avg(6, sum by (type) (rate(tikv_grpc_msg_duration_seconds_count{R})) > 0)', "{{type}}")], "ops"),
        lines("Tempo das operações p99", [(f'histogram_quantile(0.99, sum by (type, le) (rate(tikv_grpc_msg_duration_seconds_bucket{{type=~"kv_get|kv_prewrite|kv_commit|coprocessor"}}{R})))', "{{type}}")], "s"),
        lines("Memória do TiKV", [('sum(process_resident_memory_bytes{job="tikv"})', "em uso")], "bytes"),
        lines("Escrita travada", [("max by (db) (tikv_engine_stall_micro_seconds{type=~\"write_stall_max|\"}) / 1e6", "{{db}}")], "s", "Acima de zero, o disco não acompanha as gravações."),
        lines("Atraso do que o TiCDC lê", [("max(tikv_cdc_min_resolved_ts_lag) / 1000", "atraso")], "s"),
        row("PD: distribuição"),
        lines("Nós", [('sum(pd_cluster_status{type="store_up_count"})', "no ar"), ('sum(pd_cluster_status{type=~"store_down_count|store_disconnected_count|store_offline_count"})', "fora")]),
        lines("Regiões", [('sum(pd_cluster_status{type="region_count"})', "todas"), ('sum(pd_cluster_status{type="leader_count"})', "líderes"), ('sum(pd_cluster_status{type="learner_count"})', "cópias no TiFlash")]),
        lines("Gravação do etcd p99", [(f"histogram_quantile(0.99, sum by (le) (rate(etcd_disk_wal_fsync_duration_seconds_bucket{R})))", "fsync")], "s"),
        *container("tidb-server|tikv|pd"),
    ], tags=["dados"])


def tiflash():
    current, event = "tiflash_system_current_metric_", "tiflash_system_profile_event_"
    return dashboard("tiflash", "TiFlash", [
        up("Situação", "tiflash"),
        stat("No ar há", 'time() - max(container_start_time_seconds{service="tiflash"})', "s"),
        stat("Regiões copiadas", 'sum(pd_cluster_status{type="learner_count"})', about="Pedaços de tabela com cópia em colunas."),
        stat("Espaço usado", f"max({current}StoreSizeUsed)", "bytes"),
        stat("Memória em uso", f"max({current}MemoryTracking)", "bytes"),
        stat("Erros em 1 h", "sum(increase(tiflash_coprocessor_request_error[1h])) or vector(0)", limits=steps(1), decimals=0),
        row("Consultas"),
        lines("Pedidos por tipo", [(f"sum by (type) (rate(tiflash_coprocessor_request_count{R})) > 0", "{{type}}")], "ops"),
        lines("Tempo dos pedidos p95", [(f"histogram_quantile(0.95, sum by (type, le) (rate(tiflash_coprocessor_request_duration_seconds_bucket{R})))", "{{type}}")], "s"),
        lines("Operadores executados", [(f"topk_avg(6, sum by (type) (rate(tiflash_coprocessor_executor_count{R})) > 0)", "{{type}}")], "ops"),
        row("Cópia das tabelas"),
        lines("Atraso dos dados p95", [(f"histogram_quantile(0.95, sum by (le) (rate(tiflash_syncing_data_freshness_bucket[5m])))", "atraso")], "s", "Quanto o TiFlash está atrás do TiKV."),
        lines("Cópias esperando", [(f"sum({current}RaftNumSnapshotsPendingApply)", "a aplicar")]),
        lines("Segmentos", [(f"sum({current}DT_NumSegment)", "segmentos")]),
        row("Recursos"),
        lines("Memória", [(f"sum({current}MemoryTracking)", "consultas"), (f"sum({current}MemoryTrackingKVStore)", "cópia")], "bytes", width=12),
        lines("Disco", [(f"max({current}StoreSizeUsed)", "usado"), (f"max({current}StoreSizeAvailable)", "livre")], "bytes", width=12),
        *container("tiflash"),
    ], tags=["dados"])


def ticdc():
    name = lambda expr: f'label_replace({expr}, "tabela", "$1", "changefeed", "sync-url-shortener-(.*)")'
    return dashboard("ticdc", "TiCDC", [
        up("Situação", "ticdc"),
        stat("Cópias ativas", "count(ticdc_owner_status == 0) or vector(0)", limits=at_least(11), about="Uma por tabela: onze."),
        stat("Cópias com problema", "count(ticdc_owner_status > 0) or vector(0)", limits=steps(1)),
        stat("Pior atraso", "max(ticdc_owner_checkpoint_ts_lag)", "s", steps(10, 60)),
        stat("Linhas por segundo", "sum(rate(ticdc_mounter_total_rows_count[5m]))", "ops", decimals=1),
        stat("Paradas em 1 h", "sum(increase(ticdc_processor_exit_with_error_count[1h])) or vector(0)", limits=steps(1), decimals=0),
        row("Atraso por tabela"),
        lines("Entregue ao Kafka", [(name("topk_avg(8, max by (changefeed) (ticdc_owner_checkpoint_ts_lag))"), "{{tabela}}")], "s", width=12, limit=60),
        lines("Lido do TiKV", [(name("topk_avg(8, max by (changefeed) (ticdc_owner_resolved_ts_lag))"), "{{tabela}}")], "s", width=12),
        row("Volume"),
        lines("Linhas por tabela", [(name(f"topk_avg(8, sum by (changefeed) (rate(ticdc_mounter_total_rows_count{R})))"), "{{tabela}}")], "ops"),
        lines("Eventos lidos do TiKV", [(f"sum by (type) (rate(ticdc_kvclient_pull_event_count{R}))", "{{type}}")], "ops"),
        lines("Memória por tabela", [(name("topk_avg(8, sum by (changefeed) (ticdc_processor_memory_consumption))"), "{{tabela}}")], "bytes"),
        *container("ticdc"),
        row("Logs"),
        logs("Avisos e erros", '{service_name="ticdc"} |~ "WARN|ERROR|FATAL"'),
    ], tags=["dados"])


def kafka():
    topic = 'topic_name=~"$topic",topic_name!~"__.*"'
    return dashboard("kafka", "Kafka", [
        up("Situação", "kafka"),
        stat("Mensagens por segundo", "sum(rate(kafka_broker_messagesin_total[5m]))", "ops", decimals=1),
        stat("Esperando consumo", "sum(kminion_kafka_consumer_group_topic_lag)", limits=steps(100, 1000), decimals=0),
        stat("Sem cópia em dia", "sum(kafka_replica_manager_underreplicatedpartitions)", limits=steps(1)),
        stat("Partições fora", "sum(kafka_controller_offlinepartitionscount)", limits=steps(1)),
        stat("DLQ em 1 h", f"{DLQ} or vector(0)", limits=steps(1), decimals=0),
        row("Consumo"),
        lines("Mensagens esperando por grupo", [("sum by (group_id) (kminion_kafka_consumer_group_topic_lag)", "{{group_id}}")], limit=1000),
        lines("Tópicos mais atrasados", [(f"topk_avg(8, sum by (group_id, topic_name) (kminion_kafka_consumer_group_topic_lag{{{topic}}}))", "{{group_id}} · {{topic_name}}")]),
        lines("Membros por grupo", [("max by (group_id) (kminion_kafka_consumer_group_members)", "{{group_id}}")]),
        row("Volume"),
        lines("Mensagens por tópico", [(f"topk_avg(8, sum by (topic_name) (rate(kminion_kafka_topic_high_water_mark_sum{{{topic}}}{R})))", "{{topic_name}}")], "ops"),
        lines("Bytes", [(f"sum(rate(kafka_broker_bytesin_total{R}))", "recebidos"), (f"sum(rate(kafka_broker_bytesout_total{R}))", "enviados")], "Bps"),
        lines("Tamanho por tópico", [(f"topk_avg(8, sum by (topic_name) (kminion_kafka_topic_log_dir_size_total_bytes{{{topic}}}))", "{{topic_name}}")], "bytes"),
        row("Filas de falha"),
        lines("Mensagens acumuladas nas DLQs", [('sum by (topic_name) (kminion_kafka_topic_high_water_mark_sum{topic_name=~".*dlq"} - kminion_kafka_topic_low_water_mark_sum{topic_name=~".*dlq"}) > 0 or ' + none_yet("topic_name"), "{{topic_name}}")], width=24, height=6),
        row("Servidor"),
        lines("Tempo de resposta p99", [('max by (request) (kafka_request_p99_milliseconds)', "{{request}}")], "ms", "Uma leitura espera por mensagem nova, por isso é alta quando há pouco tráfego."),
        lines("Capacidade livre para pedidos", [("100 * min(kafka_request_handler_idle_ratio)", "livre")], "percent"),
        lines("Heap", [('sum(jvm_memory_used_bytes{job="kafka",area="heap"})', "em uso"), ('sum(jvm_memory_max_bytes{job="kafka",area="heap"})', "máximo")], "bytes"),
        *container("redpanda|kafka-exporter|akhq"),
    ], [variable("topic", "Tópico", 'label_values(kminion_kafka_topic_info{topic_name!~"__.*"}, topic_name)')], ["dados"])


def mongodb():
    member = lambda expr: f'label_replace(label_replace({expr}, "membro", "principal", "rs_state", "1"), "membro", "cópia", "rs_state", "2")'
    by = lambda metric: member(f"sum by (rs_state) ({metric})")
    return dashboard("mongodb", "MongoDB", [
        stat("Membros no ar", 'sum(mongodb_up)', limits=at_least(2)),
        stat("Principal eleito", 'count(mongodb_ss_uptime{rs_state="1"}) or vector(0)', limits=at_least(1), mappings=[{"type": "value", "options": {"0": {"text": "Não", "color": CRITICAL}, "1": {"text": "Sim", "color": GOOD}}}]),
        stat("Atraso da cópia", "(max(max by (member_idx) (mongodb_rs_members_optimeDate)) - min(max by (member_idx) (mongodb_rs_members_optimeDate))) / 1000", "s", steps(10, 60)),
        stat("Operações por segundo", 'sum(rate(mongodb_ss_opcounters{rs_state="1"}[5m]))', "ops", decimals=1),
        stat("Conexões", 'sum(mongodb_ss_connections{conn_type="current"})'),
        stat("Dados", 'max(sum by (instance) (mongodb_dbstats_dataSize{database="url_shortener"}))', "bytes"),
        row("Operações no principal"),
        lines("Por tipo", [(f'sum by (legacy_op_type) (rate(mongodb_ss_opcounters{{rs_state="1"}}{R}))', "{{legacy_op_type}}")], "ops"),
        lines("Tempo médio nos dois membros", [(f'sum by (op_type) (rate(mongodb_ss_opLatencies_latency{R})) / sum by (op_type) (rate(mongodb_ss_opLatencies_ops{R})) / 1e6', "{{op_type}}")], "s"),
        lines("Documentos", [(f'sum by (doc_op_type) (rate(mongodb_ss_metrics_document{{rs_state="1"}}{R}))', "{{doc_op_type}}")], "ops"),
        lines("Buscas sem índice", [(f'sum(rate(mongodb_ss_metrics_queryExecutor_collectionScans_total{{rs_state="1"}}{R}))', "coleção inteira")], "ops", "Buscas que leram a coleção inteira."),
        lines("Lido para cada documento devolvido", [(f'sum(rate(mongodb_ss_metrics_queryExecutor_scannedObjects{{rs_state="1"}}[5m])) / (sum(rate(mongodb_ss_metrics_document{{rs_state="1",doc_op_type="returned"}}[5m])) > 0)', "documentos")], about="Perto de 1 é bom; alto quer dizer índice faltando."),
        lines("Operações na fila", [("sum by (count_type) (mongodb_ss_globalLock_currentQueue)", "{{count_type}}")]),
        row("Por membro"),
        lines("Cache", [(by("mongodb_ss_wt_cache_bytes_currently_in_the_cache"), "{{membro}}")], "bytes"),
        lines("Conexões", [(by('mongodb_ss_connections{conn_type="current"}'), "{{membro}}")]),
        lines("Rede enviada", [(by(f"rate(mongodb_ss_network_bytesOut{R}"+")"), "{{membro}}")], "Bps"),
        *container("mongodb|mongodb2|mongodb-exporter|mongodb2-exporter"),
    ], tags=["dados"])


def dragonfly():
    return dashboard("dragonfly", "Dragonfly", [
        up("Situação", "dragonfly"),
        stat("Memória usada", "100 * sum(dragonfly_memory_used_bytes) / sum(dragonfly_memory_max_bytes)", "percent", steps(80, 90), decimals=1),
        stat("Chaves", "sum(dragonfly_db_keys)"),
        stat("Clientes", "sum(dragonfly_connected_clients)"),
        stat("Comandos por segundo", "sum(rate(dragonfly_commands_processed_total[5m]))", "ops", decimals=1),
        stat("Acertos no cache", "100 * sum(rate(dragonfly_keyspace_hits_total[5m])) / (sum(rate(dragonfly_keyspace_hits_total[5m])) + sum(rate(dragonfly_keyspace_misses_total[5m])))", "percent", decimals=0, about="Parte das buscas que encontrou a chave."),
        row("Uso"),
        lines("Comandos por tipo", [(f"topk_avg(8, sum by (cmd) (rate(dragonfly_commands_total{R})) > 0)", "{{cmd}}")], "ops"),
        lines("Tempo médio por comando", [(f"topk_avg(8, sum by (cmd) (rate(dragonfly_commands_duration_seconds{R})) / (sum by (cmd) (rate(dragonfly_commands_total{R})) > 0))", "{{cmd}}")], "s"),
        lines("Buscas", [(f"sum(rate(dragonfly_keyspace_hits_total{R}))", "encontrou"), (f"sum(rate(dragonfly_keyspace_misses_total{R}))", "não encontrou")], "ops"),
        row("Memória e chaves"),
        lines("Memória", [("sum(dragonfly_memory_used_bytes)", "em uso"), ("sum(dragonfly_memory_used_peak_bytes)", "pico")], "bytes"),
        lines("Chaves", [("sum(dragonfly_db_keys)", "todas"), ("sum(dragonfly_db_keys_expiring)", "com validade")]),
        lines("Chaves removidas", [(f"sum(rate(dragonfly_expired_keys_total{R}))", "venceram"), (f"sum(rate(dragonfly_evicted_keys_total{R}))", "faltou memória")], "ops"),
        *container("dragonfly|redis-exporter"),
    ], tags=["dados"])


def jenkins():
    return dashboard("jenkins", "Jenkins", [
        up("Situação", "jenkins", "Só existe com o perfil ci."),
        stat("Fila", 'sum(jenkins_queue_size_value)', limits=steps(3, 10)),
        stat("Agentes no ar", 'sum(jenkins_node_online_value)', about="Os agentes nascem para um build e somem depois."),
        stat("Executores ocupados", "sum(jenkins_executor_in_use_value)"),
        stat("Plugins com problema", 'sum(jenkins_plugins_failed) or vector(0)', limits=steps(1)),
        stat("No ar há", "max(vm_uptime_milliseconds) / 1000", "s"),
        row("Builds"),
        lines("Resultado do último build", [('max by (jenkins_job) (default_jenkins_builds_last_build_result_ordinal)', "{{jenkins_job}}")], about="0 é sucesso, 1 é instável, 2 é falha."),
        lines("Duração do último build", [('max by (jenkins_job) (default_jenkins_builds_last_build_duration_milliseconds)', "{{jenkins_job}}")], "ms"),
        lines("Builds no período", [('sum by (jenkins_job) (increase(default_jenkins_builds_duration_milliseconds_summary_count[$__range]))', "{{jenkins_job}}")]),
        row("Controlador"),
        lines("Heap", [("sum(vm_memory_heap_used)", "em uso"), ("sum(vm_memory_heap_max)", "máximo")], "bytes"),
        lines("Threads", [("sum(vm_count)", "threads")]),
        lines("Requisições", [(f"sum(rate(http_requests_count{{job=\"jenkins\"}}{R}))", "requisições")], "reqps"),
        *container("jenkins|jenkins-docker"),
    ], tags=["ci"])


def stack():
    return dashboard("observability", "Pilha de observabilidade", [
        up("Prometheus", "prometheus", "VictoriaMetrics."), up("Loki", "loki"), up("Tempo", "tempo"), up("Alloy", "alloy"), up("Grafana", "grafana"),
        stat("Alvos fora do ar", 'count(up{job!="jenkins"} == 0) or vector(0)', limits=steps(1)),
        row("Métricas"),
        lines("Amostras gravadas", [(f"sum(rate(vm_rows_added_to_storage_total{R}))", "amostras")], "cps"),
        lines("Séries ativas", [('sum(vm_cache_entries{type="storage/hour_metric_ids"})', "séries")]),
        lines("Coletas com falha", [(f"sum(rate(vm_promscrape_scrapes_failed_total{R}))", "falhas")], "ops"),
        row("Logs e traces"),
        lines("Linhas de log", [(f"sum(rate(loki_distributor_lines_received_total{R}))", "linhas")], "cps"),
        lines("Spans", [(f"sum(rate(tempo_distributor_spans_received_total{R}))", "recebidos")], "cps"),
        lines("Alloy: envio", [(f"sum(rate(otelcol_exporter_sent_spans_total{R}))", "spans"), (f"sum(rate(otelcol_exporter_sent_log_records_total{R}))", "logs dos serviços"),
                               (f"sum(rate(loki_write_sent_entries_total{R}))", "logs dos containers")], "cps"),
        lines("Alloy: recusados ou perdidos", [(f"sum(rate(otelcol_receiver_refused_spans_total{R}))", "spans"), (f"sum(rate(otelcol_receiver_refused_log_records_total{R}))", "logs dos serviços"),
                                               (f"sum(rate(loki_write_dropped_entries_total{R}))", "logs dos containers")], "cps", width=12),
        lines("Espaço em disco", [("sum(vm_data_size_bytes)", "métricas")], "bytes", width=12),
        row("Grafana"),
        lines("Requisições", [(f"sum by (status_code) (rate(grafana_http_request_duration_seconds_count{R}))", "{{status_code}}")], "reqps", width=12),
        lines("Alertas por estado", [("sum by (state) (grafana_alerting_alerts)", "{{state}}")], width=12),
        *container("prometheus|loki|tempo|alloy|grafana|docker-proxy|cadvisor|node-exporter"),
    ], tags=["observabilidade"])


def service_map():
    graph = {"type": "nodeGraph", "title": "Quem chama quem", "datasource": TEMPO, "_size": (24, 16), "description": "Montado a partir dos traces.",
             "targets": [{"refId": "A", "datasource": TEMPO, "queryType": "serviceMap"}]}
    edge = 'client=~".+",server=~".+"'
    return dashboard("traces", "Mapa de serviços e traces", [
        graph,
        lines("Chamadas", [(f"topk_avg(8, sum by (client, server) (rate(traces_service_graph_request_total{{{edge}}}{R})))", "{{client}} → {{server}}")], "ops"),
        lines("Tempo p95", [(f"topk_avg(8, histogram_quantile(0.95, sum by (client, server, le) (rate(traces_service_graph_request_server_seconds_bucket{{{edge}}}{R}))))", "{{client}} → {{server}}")], "s"),
        lines("Falhas", [(f"sum by (client, server) (rate(traces_service_graph_request_failed_total{{{edge}}}{R}))", "{{client}} → {{server}}")], "ops"),
        traces("Traces com erro", "{ status = error }", 12, 10),
        traces("Traces com mais de 500 ms", "{ duration > 500ms && kind = server }", 12, 10),
    ], tags=["observabilidade"])


def host():
    disk = 'fstype=~"ext4|xfs|btrfs"'
    return dashboard("host", "Máquina", [
        stat("CPU", '100 * (1 - avg(rate(node_cpu_seconds_total{mode="idle"}[5m])))', "percent", steps(80, 90), decimals=0, width=6),
        stat("Memória", "100 * (1 - sum(node_memory_MemAvailable_bytes) / sum(node_memory_MemTotal_bytes))", "percent", steps(80, 90), decimals=0, width=6),
        stat("Disco mais cheio", f"100 * (1 - min(node_filesystem_avail_bytes{{{disk}}} / node_filesystem_size_bytes{{{disk}}}))", "percent", steps(80, 90), decimals=0, width=6),
        stat("Ligada há", "time() - min(node_boot_time_seconds)", "s", width=6),
        lines("CPU por uso", [(f'100 * avg by (mode) (rate(node_cpu_seconds_total{{mode!="idle"}}{R}))', "{{mode}}")], "percent", stacked=True),
        lines("Memória", [("sum(node_memory_MemTotal_bytes - node_memory_MemAvailable_bytes)", "em uso"), ("sum(node_memory_MemTotal_bytes)", "total")], "bytes"),
        lines("Carga", [("sum(node_load1)", "1 min"), ("sum(node_load5)", "5 min"), ("sum(node_load15)", "15 min")], about="Processos querendo CPU. Compare com o número de núcleos."),
        lines("Espera por recurso", [(f"100 * max(rate(node_pressure_{kind}_waiting_seconds_total{R}))", name) for kind, name in (("cpu", "CPU"), ("memory", "memória"), ("io", "disco"))], "percent", "Parte do tempo com algum processo parado esperando."),
        lines("Disco", [(f"sum(rate(node_disk_read_bytes_total{R}))", "leitura"), (f"sum(rate(node_disk_written_bytes_total{R}))", "escrita")], "Bps"),
        lines("Rede", [(f'sum(rate(node_network_receive_bytes_total{{device!~"lo|veth.*|br-.*|docker.*|cali.*"}}{R}))', "recebida"),
                       (f'sum(rate(node_network_transmit_bytes_total{{device!~"lo|veth.*|br-.*|docker.*|cali.*"}}{R}))', "enviada")], "Bps"),
    ], tags=["observabilidade"])


DASHBOARDS = [overview, business, containers, host, write_api, read_api, notify_api, jvm, tidb, tiflash, ticdc, kafka, mongodb, dragonfly, jenkins, stack, service_map]


# ------------------------------------------------------------------ alertas

def missing(job):
    return f'label_replace(vector(0), "job", "{job}", "", "")'


OTHERS = "write-api|read-api|notify-api|jenkins"


def alert(uid, title, expr, above, wait, severity, summary, board, below=False):
    # Sem dados é normal na maioria das regras (nenhuma falha contada ainda); as de queda tratam a ausência na própria consulta.
    compare = {"type": "lt" if below else "gt", "params": [above]}
    return {
        "uid": uid, "title": title, "condition": "B", "for": wait, "noDataState": "OK", "execErrState": "Error",
        "labels": {"severity": severity}, "annotations": {"summary": summary, "painel": f"/d/{board}"},
        "data": [
            {"refId": "A", "relativeTimeRange": {"from": 600, "to": 0}, "datasourceUid": "prometheus",
             "model": {"refId": "A", "expr": expr, "instant": True, "range": False}},
            {"refId": "B", "relativeTimeRange": {"from": 0, "to": 0}, "datasourceUid": "__expr__",
             "model": {"refId": "B", "type": "threshold", "expression": "A", "conditions": [{"evaluator": compare}]}},
        ],
    }


ALERTS = {
    "Serviços": [
        alert("api-down", "Serviço fora do ar",
              f'sum by (job) (up{{{APIS}}}) or on (job) ({missing("write-api")} or {missing("read-api")} or {missing("notify-api")})',
              1, "2m", "critical", "{{ $labels.job }} não responde há 2 minutos.", "overview", below=True),
        alert("api-errors", "Muitos erros do servidor",
              f'100 * sum by (job) (rate(http_server_requests_seconds_count{{{APIS},status=~"5.."}}[5m])) / sum by (job) (rate(http_server_requests_seconds_count{{{APIS}}}[5m]))',
              5, "5m", "critical", "{{ $labels.job }}: {{ printf \"%.1f\" $values.A.Value }}% das respostas são erro.", "overview"),
        alert("api-slow", "Respostas lentas",
              f"histogram_quantile(0.95, sum by (job, le) (rate(http_server_requests_seconds_bucket{{{APIS}}}[5m])))",
              1, "10m", "warning", "{{ $labels.job }}: p95 de {{ printf \"%.2f\" $values.A.Value }} s.", "overview"),
        alert("outbox-stuck", "Eventos parados na outbox", 'sum(outbox_events{status!~"SENT|PUBLISHED"})',
              0, "10m", "warning", "{{ $values.A.Value }} eventos sem envio há 10 minutos.", "write-api"),
        alert("email-failing", "E-mails falhando", 'sum(increase(notifications_emails_total{outcome="failed"}[10m]))',
              0, "0s", "warning", "Falha no envio de e-mail nos últimos 10 minutos.", "notify-api"),
    ],
    "Dados": [
        alert("cdc-lag", "Cópia para a leitura atrasada", "max by (changefeed) (ticdc_owner_checkpoint_ts_lag)",
              60, "5m", "critical", "{{ $labels.changefeed }} está {{ printf \"%.0f\" $values.A.Value }} s atrás.", "ticdc"),
        alert("cdc-stopped", "Cópia para a leitura parada", "max by (changefeed) (ticdc_owner_status)",
              0, "2m", "critical", "{{ $labels.changefeed }} saiu do estado normal.", "ticdc"),
        alert("kafka-lag", "Consumidor atrasado", "sum by (group_id) (kminion_kafka_consumer_group_topic_lag)",
              1000, "5m", "warning", "{{ $labels.group_id }} tem {{ $values.A.Value }} mensagens esperando.", "kafka"),
        alert("dead-letters", "Mensagem na DLQ", 'sum by (topic_name) (increase(kminion_kafka_topic_high_water_mark_sum{topic_name=~".*dlq"}[10m]))',
              0, "0s", "warning", "Chegou mensagem em {{ $labels.topic_name }}.", "kafka"),
        alert("mongo-primary", "MongoDB sem principal", 'count(mongodb_ss_uptime{rs_state="1"}) or vector(0)',
              1, "2m", "critical", "Nenhum membro aceita gravação.", "mongodb", below=True),
        # Visto na última hora e agora ausente também conta: no Kubernetes o alvo some junto com o pod.
        alert("infra-down", "Componente fora do ar", f'min by (job) (up{{job!~"{OTHERS}"}}) or 0 * max by (job) (max_over_time(up{{job!~"{OTHERS}"}}[1h]))',
              1, "3m", "critical", "{{ $labels.job }} não responde às coletas.", "observability", below=True),
    ],
    "Recursos": [
        alert("memory-limit", "Container perto do limite de memória", f'100 * max by (service) (container_memory_working_set_bytes{{service!=""}}) / {LIMIT}',
              90, "10m", "warning", "{{ $labels.service }} usa {{ printf \"%.0f\" $values.A.Value }}% do limite.", "containers"),
        alert("restarts", "Container reiniciando", 'sum by (service) (changes_prometheus(container_start_time_seconds{service!=""}[15m]))',
              2, "0s", "critical", "{{ $labels.service }} reiniciou {{ $values.A.Value }} vezes em 15 minutos.", "containers"),
        alert("disk-full", "Disco enchendo", '100 * (1 - min(node_filesystem_avail_bytes{fstype=~"ext4|xfs|btrfs"} / node_filesystem_size_bytes{fstype=~"ext4|xfs|btrfs"}))',
              90, "5m", "critical", "Um disco passou de {{ printf \"%.0f\" $values.A.Value }}% de uso.", "host"),
    ],
}


def files():
    for build in DASHBOARDS:
        board = build()
        yield HERE / "dashboards" / f"{board['uid']}.json", json.dumps(board, ensure_ascii=False, indent=1) + "\n"
    groups = [{"orgId": 1, "name": name, "folder": "Alertas", "interval": "1m", "rules": rules} for name, rules in ALERTS.items()]
    # JSON é YAML válido, e o Grafana só lê .yml nesta pasta.
    text = json.dumps({"apiVersion": 1, "groups": groups}, ensure_ascii=False, indent=1)
    yield HERE / "provisioning/alerting/rules.yml", text + "\n"


def main():
    changed = [path for path, text in files() if not path.exists() or path.read_text() != text]
    if "--check" in sys.argv:
        if changed:
            sys.exit("Rode Ops/observability/grafana/build.py. Diferentes: " + ", ".join(p.name for p in changed))
        return
    for path, text in files():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)
    print(f"{len(DASHBOARDS)} painéis e {sum(map(len, ALERTS.values()))} alertas.")


if __name__ == "__main__":
    main()
