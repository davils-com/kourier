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

package com.davils.kourier.smtp.fixture

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

internal class MailpitApi(private val base: String) {
    private val client: HttpClient = HttpClient.newHttpClient()

    fun messages(): List<MailpitMessage> {
        val page = Json.parseToJsonElement(get("/api/v1/messages")).jsonObject
        val messages = page["messages"]?.jsonArray.orEmpty()
        return messages.map { element -> messageOf(element.jsonObject) }
    }

    fun raw(id: String): String = get("/api/v1/message/$id/raw")

    fun clear() {
        val builder = HttpRequest.newBuilder(URI.create("$base/api/v1/messages"))
        client.send(builder.DELETE().build(), HttpResponse.BodyHandlers.discarding())
    }

    private fun messageOf(message: JsonObject): MailpitMessage = MailpitMessage(
        id = message.text("ID"),
        messageId = message.text("MessageID"),
        subject = message.text("Subject"),
        to = addressesOf(message["To"]),
        bcc = addressesOf(message["Bcc"]),
        attachments = message["Attachments"]?.run { jsonPrimitive.int } ?: 0,
    )

    private fun addressesOf(element: JsonElement?): List<String> {
        val addresses = element as? JsonArray ?: return emptyList()
        return addresses.map { address -> address.jsonObject.text("Address") }
    }

    private fun JsonObject.text(name: String): String = getValue(name).jsonPrimitive.content

    private fun get(path: String): String {
        val builder = HttpRequest.newBuilder(URI.create(base + path))
        val response = client.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString())
        return response.body()
    }
}
