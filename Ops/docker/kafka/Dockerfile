# Kafka com as métricas JMX expostas em HTTP (7071), sem abrir a porta JMX.
FROM apache/kafka:4.3.2
# Vem antes do ADD, que criaria a pasta sem permissão de entrada.
COPY jmx.yml /opt/jmx/jmx.yml
ADD --chmod=644 --checksum=sha256:7d61f737fd661610ccc14aea79764faa1ea94a340cbc8f0029b3d2edea3d80c1 \
    https://repo1.maven.org/maven2/io/prometheus/jmx/jmx_prometheus_javaagent/1.0.1/jmx_prometheus_javaagent-1.0.1.jar \
    /opt/jmx/agent.jar
