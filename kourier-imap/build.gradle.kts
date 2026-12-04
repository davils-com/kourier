/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
plugins {
    id("kourier.jvm-library")
}

kreate {
    project {
        description = "Reading mail with Kourier: a pooled, resilient IMAP client with mailboxes, search, MIME parsing and IDLE watches."
    }
}

dependencies {
    api(project(":kourier-core"))
    api(libs.kotlinx.datetime)
}

val testConfigurations = setOf("unitTestImplementation", "integrationTestImplementation")

configurations.matching { it.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.create(libs.kotlinx.coroutines.test.get()))
    dependencies.add(project.dependencies.create(libs.kheck.testing.get()))
    dependencies.add(project.dependencies.create(libs.knot.testing.get()))
    dependencies.add(project.dependencies.create(libs.konfetti.testing.get()))
    dependencies.add(project.dependencies.project(mapOf("path" to ":kourier-testing")))
}

configurations.matching { it.name == "integrationTestImplementation" }.configureEach {
    dependencies.add(project.dependencies.create(libs.testcontainers.get()))
    dependencies.add(project.dependencies.create(libs.kotest.extensions.testcontainers.get()))
    dependencies.add(project.dependencies.create(libs.kotlinx.serialization.json.get()))
}

configurations.matching { configuration -> configuration.name.startsWith("integrationTest") }.configureEach {
    exclude(group = "org.apache.kafka")
}
