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

import org.gradle.accessors.dm.LibrariesForLibs

plugins {
    id("kourier.base")
}

val libs: LibrariesForLibs = the<LibrariesForLibs>()
val jacksonFloor: String = libs.versions.tooling.jackson.get()
val bouncyCastleFloor: String = libs.versions.tooling.bouncycastle.get()
val openTelemetryFloor: String = libs.versions.tooling.opentelemetry.get()
val guavaFloor: String = libs.versions.tooling.guava.get()
val lz4Version: String = libs.versions.tooling.lz4.get()
val detektClasspaths: Set<String> = setOf("detekt", "detektPlugins")

kreate {
    project {
        toolClasspaths {
            floor("com.fasterxml.jackson", jacksonFloor) {
                exclude("jackson-annotations")
            }
            floor("org.bouncycastle", bouncyCastleFloor)
            floor("io.opentelemetry", openTelemetryFloor)
            floor("com.google.guava", guavaFloor) {
                exclude("failureaccess")
                exclude("listenablefuture")
            }
        }
    }
}

configurations.matching { configuration -> configuration.name in detektClasspaths }.configureEach {
    resolutionStrategy.dependencySubstitution {
        substitute(module("org.lz4:lz4-java"))
            .using(module("at.yawk.lz4:lz4-java:$lz4Version"))
            .because("lz4-java moved to at.yawk.lz4, where its vulnerabilities are fixed")
    }
}
