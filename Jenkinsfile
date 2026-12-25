pipeline {
    agent any
    tools {
        jdk 'jdk-11'
        maven 'maven-3.9.12'
    }
    options {
        buildDiscarder(logRotator(daysToKeepStr: '10', numToKeepStr: '10'))
    }
    parameters {
        string(name: 'JAIN_SIP_VERSION', defaultValue: '1.4.0', description: 'The major version for Naikeri JAIN SIP')
    }
    environment {
        JAIN_SIP_BUILD_VERSION = "${params.JAIN_SIP_VERSION}-${BUILD_NUMBER}"
    }
    stages {
        stage('Set Version') {
            steps {
                script {
                    currentBuild.displayName = "#${env.JAIN_SIP_BUILD_VERSION}"
                    currentBuild.description = "Naikeri JAIN SIP (${env.BRANCH_NAME})"
                }
                // The parent pom is in m2, not at the root of the repository
                sh "mvn -f m2/pom.xml versions:set -DgenerateBackupPoms=false -DnewVersion=${JAIN_SIP_BUILD_VERSION}"
            }
        }
        stage('Build') {
            steps {
                sh "mvn -f m2/pom.xml clean install -DskipTests"
            }
        }
        stage('Test') {
            steps {
                // Uses ephemeral ports only, so it cannot clash with other services on the CI host
                sh "mvn -f m2/pom.xml -pl jain-sip-testsuite test -Dtest=NIOHandlerConnectionCacheTest,NioTlsPendingConnectionTest"
            }
        }
        stage('Save Artifacts') {
            steps {
                sh "rm -rf ${JAIN_SIP_BUILD_VERSION} && mkdir ${JAIN_SIP_BUILD_VERSION}"
                sh "cp m2/jain-sip-api/target/*.jar m2/jain-sip-ri/target/*.jar ${JAIN_SIP_BUILD_VERSION}/"
                archiveArtifacts artifacts: "${JAIN_SIP_BUILD_VERSION}/", followSymlinks: false, onlyIfSuccessful: true
            }
        }
        stage('Push to jFrog') {
            when { anyOf { branch 'master'; branch 'release' } }
            steps {
                // The testsuite is not published, its jar is empty
                sh "mvn -f m2/pom.xml -pl .,jain-sip-api,jain-sip-ri deploy -DskipTests -s /var/lib/jenkins/.m2/settings.xml"
            }
        }
        stage('Push to Repo') {
            when { anyOf { branch 'master'; branch 'release' } }
            steps {
                sh "mkdir -p /var/www/html/NAIKERI/jain-sip/"
                sh "cp -r ${JAIN_SIP_BUILD_VERSION} /var/www/html/NAIKERI/jain-sip/"
            }
        }
    }
    post {
        success { echo "Naikeri JAIN SIP ${JAIN_SIP_BUILD_VERSION} successfully built" }
        failure { echo "Building Naikeri JAIN SIP ${JAIN_SIP_BUILD_VERSION} failed" }
        always { sh "rm -rf ${JAIN_SIP_BUILD_VERSION}" }
    }
}
