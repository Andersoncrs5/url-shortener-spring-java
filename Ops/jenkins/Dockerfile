# Jenkins pronto: plugins, usuários, papéis, agentes e pipelines vêm da imagem. Nada é configurado pela tela.
FROM jenkins/jenkins:2.580.3-lts-jdk25
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false -XX:MaxRAMPercentage=60" \
    CASC_JENKINS_CONFIG=/casc/jenkins.yaml,/casc/cloud-docker.yaml
COPY plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt
COPY casc /casc
COPY jobs /jobs
