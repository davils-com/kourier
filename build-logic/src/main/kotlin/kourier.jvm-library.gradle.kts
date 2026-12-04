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
    id("org.jetbrains.kotlin.jvm")
    id("kourier.base")
    id("kourier.dependency-locking")
    id("kourier.git-hooks")
    id("kourier.trivy")
    id("kourier.assurance")
    id("kourier.platform")
    id("kourier.testing")
    id("kourier.integration-testing")
    id("kourier.detekt")
    id("kourier.coverage")
    id("kourier.api-validation")
    id("kourier.docs")
    id("kourier.publish")
    id("kourier.archives")
    id("kourier.tool-classpaths")
}

kreate {
    assurance {
        advisories {
            configurations = setOf(
                "compileClasspath",
                "runtimeClasspath",
                "unitTestCompileClasspath",
                "unitTestRuntimeClasspath",
                "integrationTestCompileClasspath",
                "integrationTestRuntimeClasspath",
            )
        }
    }
}
