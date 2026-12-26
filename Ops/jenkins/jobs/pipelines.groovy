// Um pipeline por serviço, todos com o mesmo Jenkinsfile.
def repository = System.getenv('PIPELINE_REPOSITORY') ?: 'https://github.com/andersoncrs5/url-shortener-spring-java.git'
def branchName = System.getenv('PIPELINE_BRANCH') ?: 'master'

def services = [
    'write-api' : [folder: 'demo', about: 'Serviço de escrita'],
    'read-api'  : [folder: 'api', about: 'Serviço de leitura'],
    'notify-api': [folder: 'notify', about: 'Serviço de avisos'],
]

services.each { name, service ->
    pipelineJob(name) {
        description("${service.about}: testes, vulnerabilidades e imagem de APIs/${service.folder}.")
        environmentVariables {
            env('SERVICE', service.folder)
            env('IMAGE', name)
        }
        properties {
            disableConcurrentBuilds()
            pipelineTriggers {
                triggers {
                    pollSCM { scmpoll_spec('H/10 * * * *') }
                }
            }
        }
        logRotator { numToKeep(20) }
        definition {
            cpsScm {
                lightweight(false)
                scriptPath('Ops/jenkins/Jenkinsfile')
                scm {
                    git {
                        remote { url(repository) }
                        branch("*/${branchName}")
                        extensions {
                            pathRestriction {
                                includedRegions("APIs/${service.folder}/.*\nOps/docker/app\\.Dockerfile\nOps/jenkins/Jenkinsfile")
                                excludedRegions('')
                            }
                        }
                    }
                }
            }
        }
    }
}
