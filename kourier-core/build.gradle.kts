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
        description = "Core building blocks of Kourier: addresses, credentials, a suspending mail transport with TLS, " +
            "logging, failure reporting and graceful shutdown of mail clients."
    }
}

dependencies {
    api(libs.kore.core)
    api(libs.kheck.api)
    api(libs.knot.shutdown)
    api(libs.knot.failure)
    api(libs.kollect.core)
    api(libs.konfetti.core)
    api(libs.kontinuity.policy)
    api(libs.krypt.core)
    api(libs.krypt.tls)
    api(libs.konnect.core)
    api(libs.konnect.internet.protocol)
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.io.core)
    api(libs.kotlinx.io.bytestring)
}

val testConfigurations = setOf("unitTestImplementation", "integrationTestImplementation")

configurations.matching { it.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.create(libs.kotlinx.coroutines.test.get()))
    dependencies.add(project.dependencies.create(libs.kheck.testing.get()))
    dependencies.add(project.dependencies.create(libs.knot.testing.get()))
    dependencies.add(project.dependencies.create(libs.konfetti.testing.get()))
}

configurations.matching { it.name == "unitTestImplementation" }.configureEach {
    dependencies.add(project.dependencies.project(mapOf("path" to ":kourier-testing")))
}
