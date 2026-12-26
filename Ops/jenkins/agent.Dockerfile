# Onde os builds rodam: Java 25, Maven, Docker e Trivy.
FROM aquasec/trivy:0.77.0 AS trivy
FROM docker:29.10.2-cli AS docker
FROM jenkins/inbound-agent:3398.v6017b_7079644-1-jdk25 AS inbound

FROM maven:3.9.16-eclipse-temurin-25
RUN groupadd --gid 2375 docker && useradd --uid 10000 --create-home --groups docker jenkins
COPY --from=trivy /usr/local/bin/trivy /usr/local/bin/
COPY --from=docker /usr/local/bin/docker /usr/local/bin/
COPY --from=docker /usr/local/libexec/docker/cli-plugins/docker-buildx /usr/local/libexec/docker/cli-plugins/
# Usados no Kubernetes, onde é o agente que procura o Jenkins.
COPY --from=inbound /usr/share/jenkins/agent.jar /usr/share/jenkins/agent.jar
COPY --from=inbound /usr/local/bin/jenkins-agent /usr/local/bin/jenkins-agent
USER jenkins
# O volume do cache nasce com o dono desta pasta.
RUN mkdir /home/jenkins/.m2
WORKDIR /home/jenkins
ENTRYPOINT []
CMD ["sleep", "infinity"]
