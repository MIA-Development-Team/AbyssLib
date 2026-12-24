#!/usr/bin/env groovy

pipeline {
    agent any

    tools {
        jdk "jdk-21"
    }

    stages {
        stage('Setup') {
            steps {
                echo 'Setup Project'
                sh 'chmod +x gradlew'
                sh './gradlew clean'
            }
        }

        stage('Preview mod releases') {
            when {
                expression {
                    def remote = sh(script: 'git remote get-url origin', returnStdout: true).trim()
                    return remote ==~ /(?i)(https:\/\/github\.com\/|git@github\.com:|ssh:\/\/git@github\.com\/)MIA-Development-Team\/AbyssLib(\.git)?/
                }
            }
            steps {
                sh 'RELEASE=true ./gradlew publishMods'
            }
        }

        stage('Build') {
            steps {
                withCredentials([
                    usernamePassword(credentialsId: 'JENKINS_MAVEN', usernameVariable: 'MAVEN_USERNAME', passwordVariable: 'MAVEN_PASSWORD')
                ]) {
                    echo 'Building project'
                    // Ordinary Maven builds keep BUILD_NUMBER; stable releases use the separate release path.
                    sh './gradlew build publish'
                }
            }
        }
    }

    post {
        always {
            archiveArtifacts artifacts: '**/build/libs/*.jar', fingerprint: true
        }
    }
}
