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

package com.davils.kourier.imap.fetch

import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapDisposition
import com.davils.kourier.imap.mime.codec.EncodedWords
import com.davils.kourier.imap.mime.header.ContentField
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.items
import com.davils.kourier.imap.protocol.value.number
import com.davils.kourier.imap.protocol.value.textOrNull
import com.davils.kourier.imap.protocol.value.valueAt

internal class BodyStructures(private val maxDepth: Int) {
    fun of(value: ImapValue): ImapBodyStructure = structureOf(value = value, path = "", depth = 0, isRoot = true)

    private fun structureOf(value: ImapValue, path: String, depth: Int, isRoot: Boolean): ImapBodyStructure {
        if (depth > maxDepth) throw ImapProtocolException("The server nested body parts deeper than $maxDepth")
        val items = value.items()
        if (items.firstOrNull() is ImapValue.Items) return multipartOf(items, path, depth)
        val section = joined(path, ROOT_PART).takeIf { isRoot } ?: path
        return partOf(items, section, depth)
    }

    private fun multipartOf(items: List<ImapValue>, path: String, depth: Int): ImapBodyStructure.Multipart {
        val children = items.takeWhile { item -> item is ImapValue.Items }
        val subtype = lowerAt(items, children.size) ?: MIXED
        return ImapBodyStructure.Multipart(
            section = path,
            type = ContentType("$MULTIPART/$subtype"),
            parameters = parametersOf(items.getOrNull(children.size + 1)),
            children = children.mapIndexed { index, child ->
                structureOf(value = child, path = joined(path, "${index + 1}"), depth = depth + 1, isRoot = false)
            },
        )
    }

    private fun partOf(items: List<ImapValue>, section: String, depth: Int): ImapBodyStructure.Part {
        val type = lowerAt(items, TYPE) ?: TEXT
        val subtype = lowerAt(items, SUBTYPE) ?: PLAIN
        val isMessage = type == MESSAGE && subtype == RFC822
        val extension =
            MESSAGE_EXTENSION.takeIf { isMessage } ?: TEXT_EXTENSION.takeIf { type == TEXT } ?: BASIC_EXTENSION
        val nested = items.getOrNull(NESTED_BODY).takeIf { isMessage }
        return ImapBodyStructure.Part(
            section = section,
            type = ContentType("$type/$subtype"),
            parameters = parametersOf(items.valueAt(PARAMETERS)),
            id = textAt(items, ID)?.let(::identifier),
            description = textAt(items, DESCRIPTION)?.let(EncodedWords::decode),
            encoding = lowerAt(items, ENCODING) ?: SEVEN_BIT,
            size = items.valueAt(SIZE).number(),
            disposition = items.getOrNull(extension + 1)?.let(::dispositionOf),
            nested = nested?.let { body ->
                structureOf(
                    value = body,
                    path = section,
                    depth = depth + 1,
                    isRoot = true,
                )
            },
        )
    }

    private fun dispositionOf(value: ImapValue): ImapDisposition? {
        val items = (value as? ImapValue.Items)?.values.orEmpty()
        val type = lowerAt(items, 0) ?: return null
        return ImapDisposition(type, parametersOf(items.getOrNull(1)))
    }

    private fun parametersOf(value: ImapValue?): Map<String, String> {
        val items = value?.items().orEmpty()
        val pairs = items.chunked(2).filter { pair -> pair.size == 2 }
        val texts = pairs.mapNotNull { (key, text) -> pairOf(key, text) }
        return ContentField.combined(texts)
    }

    private fun pairOf(key: ImapValue, text: ImapValue): Pair<String, String>? {
        val name = key.textOrNull() ?: return null
        return name.lowercase() to text.textOrNull().orEmpty()
    }

    private fun textAt(items: List<ImapValue>, index: Int): String? = items.getOrNull(index)?.textOrNull()

    private fun lowerAt(items: List<ImapValue>, index: Int): String? = textAt(items, index)?.lowercase()

    private fun identifier(text: String): String = text.trim().removeSurrounding(prefix = "<", suffix = ">")

    private fun joined(path: String, part: String): String {
        val segments = listOf(path, part).filter(String::isNotEmpty)
        return segments.joinToString(".")
    }

    private companion object {
        private const val TYPE: Int = 0
        private const val SUBTYPE: Int = 1
        private const val PARAMETERS: Int = 2
        private const val ID: Int = 3
        private const val DESCRIPTION: Int = 4
        private const val ENCODING: Int = 5
        private const val SIZE: Int = 6
        private const val NESTED_BODY: Int = 8
        private const val BASIC_EXTENSION: Int = 7
        private const val TEXT_EXTENSION: Int = 8
        private const val MESSAGE_EXTENSION: Int = 10
        private const val ROOT_PART: String = "1"
        private const val MULTIPART: String = "multipart"
        private const val MIXED: String = "mixed"
        private const val TEXT: String = "text"
        private const val PLAIN: String = "plain"
        private const val MESSAGE: String = "message"
        private const val RFC822: String = "rfc822"
        private const val SEVEN_BIT: String = "7bit"
    }
}
